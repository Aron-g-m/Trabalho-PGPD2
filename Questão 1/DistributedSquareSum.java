import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.math.BigInteger;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class DistributedSquareSum {

    private static final long THRESHOLD = 10_000L;
    private static final long DEFAULT_BLOCK_SIZE = 10_000_000_000L;
    private static final int MAX_HANDLER_THREADS = 64;

    private static final class WindowsAffinity {

        private static final int THREAD_SET_INFORMATION = 0x0020;
        private static final int THREAD_QUERY_INFORMATION = 0x0040;
        private static final int THREAD_ACCESS = THREAD_SET_INFORMATION | THREAD_QUERY_INFORMATION;
        private static final long GROUP_AFFINITY_SIZE = 16L;

        private static final Linker LINKER = Linker.nativeLinker();
        private static final SymbolLookup KERNEL32 = SymbolLookup.libraryLookup("kernel32", Arena.global());

        private static MethodHandle downcall(String name, FunctionDescriptor descriptor) {
            MemorySegment symbol = KERNEL32.find(name)
                    .orElseThrow(() -> new IllegalStateException("Windows API not found: " + name));
            return LINKER.downcallHandle(symbol, descriptor);
        }

        private static final MethodHandle GET_CURRENT_PROCESS =
                downcall("GetCurrentProcess", FunctionDescriptor.of(ValueLayout.ADDRESS));

        private static final MethodHandle GET_CURRENT_THREAD_ID =
                downcall("GetCurrentThreadId", FunctionDescriptor.of(ValueLayout.JAVA_INT));

        private static final MethodHandle OPEN_THREAD =
                downcall("OpenThread", FunctionDescriptor.of(
                        ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));

        private static final MethodHandle CLOSE_HANDLE =
                downcall("CloseHandle", FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));

        private static final MethodHandle GET_ACTIVE_PROCESSOR_GROUP_COUNT =
                downcall("GetActiveProcessorGroupCount", FunctionDescriptor.of(ValueLayout.JAVA_SHORT));

        private static final MethodHandle GET_ACTIVE_PROCESSOR_COUNT =
                downcall("GetActiveProcessorCount", FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_SHORT));

        private static final MethodHandle GET_PROCESS_GROUP_AFFINITY =
                downcall("GetProcessGroupAffinity", FunctionDescriptor.of(
                        ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));

        private static final MethodHandle SET_THREAD_GROUP_AFFINITY =
                downcall("SetThreadGroupAffinity", FunctionDescriptor.of(
                        ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));

        private static final MethodHandle GET_THREAD_GROUP_AFFINITY =
                downcall("GetThreadGroupAffinity", FunctionDescriptor.of(
                        ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));

        record Cpu(int group, int processor) {}

        static List<Cpu> getAvailableCpus() {
            try {
                MemorySegment process = (MemorySegment) GET_CURRENT_PROCESS.invoke();
                int maxGroups = Short.toUnsignedInt((short) GET_ACTIVE_PROCESSOR_GROUP_COUNT.invoke());
                if (maxGroups <= 0) {
                    throw new IllegalStateException("No active Windows processor groups");
                }

                try (Arena arena = Arena.ofConfined()) {
                    MemorySegment groupCount = arena.allocate(ValueLayout.JAVA_SHORT);
                    MemorySegment groupArray = arena.allocate(
                            (long) maxGroups * ValueLayout.JAVA_SHORT.byteSize(),
                            ValueLayout.JAVA_SHORT.byteAlignment()
                    );
                    groupCount.set(ValueLayout.JAVA_SHORT, 0, (short) maxGroups);

                    if ((int) GET_PROCESS_GROUP_AFFINITY.invoke(process, groupCount, groupArray) == 0) {
                        throw new IllegalStateException("GetProcessGroupAffinity failed");
                    }

                    int actualGroups = Short.toUnsignedInt(groupCount.get(ValueLayout.JAVA_SHORT, 0));
                    List<Cpu> cpus = new ArrayList<>();
                    for (int i = 0; i < actualGroups; i++) {
                        int group = Short.toUnsignedInt(groupArray.get(ValueLayout.JAVA_SHORT, (long) i * 2));
                        int processorCount = (int) GET_ACTIVE_PROCESSOR_COUNT.invoke((short) group);
                        for (int processor = 0; processor < processorCount; processor++) {
                            cpus.add(new Cpu(group, processor));
                        }
                    }

                    if (cpus.isEmpty()) {
                        throw new IllegalStateException("No available logical processors");
                    }
                    return List.copyOf(cpus);
                }
            } catch (RuntimeException e) {
                throw e;
            } catch (Throwable e) {
                throw new RuntimeException("Failed to enumerate Windows processors", e);
            }
        }

        static void pinCurrentThread(Cpu cpu) {
            long mask = 1L << cpu.processor();
            MemorySegment threadHandle = MemorySegment.NULL;

            try (Arena arena = Arena.ofConfined()) {
                int tid = (int) GET_CURRENT_THREAD_ID.invoke();
                threadHandle = (MemorySegment) OPEN_THREAD.invoke(THREAD_ACCESS, 0, tid);
                if (threadHandle.equals(MemorySegment.NULL)) {
                    throw new IllegalStateException("OpenThread failed for thread " + tid);
                }

                MemorySegment requestedAffinity = arena.allocate(GROUP_AFFINITY_SIZE, 8);
                MemorySegment previousAffinity = arena.allocate(GROUP_AFFINITY_SIZE, 8);
                requestedAffinity.set(ValueLayout.JAVA_LONG, 0, mask);
                requestedAffinity.set(ValueLayout.JAVA_SHORT, 8, (short) cpu.group());

                if ((int) SET_THREAD_GROUP_AFFINITY.invoke(threadHandle, requestedAffinity, previousAffinity) == 0) {
                    throw new IllegalStateException("SetThreadGroupAffinity failed for " + cpu);
                }

                MemorySegment actualAffinity = arena.allocate(GROUP_AFFINITY_SIZE, 8);
                if ((int) GET_THREAD_GROUP_AFFINITY.invoke(threadHandle, actualAffinity) == 0) {
                    throw new IllegalStateException("GetThreadGroupAffinity failed");
                }

                long actualMask = actualAffinity.get(ValueLayout.JAVA_LONG, 0);
                int actualGroup = Short.toUnsignedInt(actualAffinity.get(ValueLayout.JAVA_SHORT, 8));
                if (actualMask != mask || actualGroup != cpu.group()) {
                    throw new IllegalStateException("Affinity verification failed");
                }
            } catch (RuntimeException e) {
                throw e;
            } catch (Throwable e) {
                throw new RuntimeException("Failed to pin thread to " + cpu, e);
            } finally {
                if (!threadHandle.equals(MemorySegment.NULL)) {
                    try {
                        CLOSE_HANDLE.invoke(threadHandle);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }

    static final class AffinityWorkerThread extends ForkJoinWorkerThread {
        private final WindowsAffinity.Cpu cpu;

        AffinityWorkerThread(ForkJoinPool pool, WindowsAffinity.Cpu cpu) {
            super(pool);
            this.cpu = cpu;
        }

        @Override
        protected void onStart() {
            super.onStart();
            WindowsAffinity.pinCurrentThread(cpu);
        }
    }

    private static ForkJoinPool createAffinityPool(int threadCount, List<WindowsAffinity.Cpu> availableCpus) {
        if (threadCount <= 0 || threadCount > availableCpus.size()) {
            throw new IllegalArgumentException("Invalid threadCount: " + threadCount);
        }
        AtomicInteger nextCpu = new AtomicInteger();
        return new ForkJoinPool(
                threadCount,
                pool -> new AffinityWorkerThread(
                        pool,
                        availableCpus.get(Math.floorMod(nextCpu.getAndIncrement(), availableCpus.size()))
                ),
                (thread, exception) -> exception.printStackTrace(),
                false
        );
    }

    private static BigInteger sumRange(long start, long end) {
        long low = 0L;
        long high = 0L;

        for (long i = start; i <= end; i++) {
            long sqLow = i * i;
            long sqHigh = Math.multiplyHigh(i, i);
            long newLow = low + sqLow;
            long carry = Long.compareUnsigned(newLow, low) < 0 ? 1L : 0L;
            low = newLow;
            high += sqHigh + carry;
        }

        return new BigInteger(Long.toUnsignedString(high)).shiftLeft(64)
                .add(new BigInteger(Long.toUnsignedString(low)));
    }

    static final class SquareSumTask extends RecursiveTask<BigInteger> {
        private final long start;
        private final long end;

        SquareSumTask(long start, long end) {
            this.start = start;
            this.end = end;
        }

        @Override
        protected BigInteger compute() {
            if (end - start + 1 <= THRESHOLD) {
                return sumRange(start, end);
            }
            long mid = start + (end - start) / 2;
            SquareSumTask left = new SquareSumTask(start, mid);
            SquareSumTask right = new SquareSumTask(mid + 1, end);
            left.fork();
            BigInteger rightResult = right.compute();
            return left.join().add(rightResult);
        }
    }

    private static String blockKey(long[] block) {
        return block[0] + ":" + block[1];
    }

    public static void runCoordinator(int port, long n, long blockSize) throws IOException {
        if (n <= 0) {
            System.out.println(BigInteger.ZERO);
            System.out.flush();
            return;
        }

        BlockingQueue<long[]> queue = new LinkedBlockingQueue<>();
        for (long start = 1L; start <= n; start += blockSize) {
            queue.add(new long[]{start, Math.min(n, start + blockSize - 1)});
        }

        Set<String> completedBlocks = ConcurrentHashMap.newKeySet();
        AtomicReference<BigInteger> total = new AtomicReference<>(BigInteger.ZERO);
        AtomicInteger remainingBlocks = new AtomicInteger(queue.size());
        ExecutorService handlers = Executors.newFixedThreadPool(MAX_HANDLER_THREADS);

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            serverSocket.setSoTimeout(200);
            while (remainingBlocks.get() > 0) {
                try {
                    Socket client = serverSocket.accept();
                    handlers.submit(() -> handleClient(client, queue, completedBlocks, total, remainingBlocks));
                } catch (SocketTimeoutException ignored) {
                }
            }
        } finally {
            handlers.shutdown();
            try {
                if (!handlers.awaitTermination(2, TimeUnit.SECONDS)) {
                    handlers.shutdownNow();
                }
            } catch (InterruptedException e) {
                handlers.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        System.out.println(total.get());
        System.out.flush();
    }

    private static void handleClient(
            Socket client,
            BlockingQueue<long[]> queue,
            Set<String> completedBlocks,
            AtomicReference<BigInteger> total,
            AtomicInteger remainingBlocks
    ) {
        try (
                Socket socket = client;
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()))
        ) {
            while (remainingBlocks.get() > 0) {
                long[] block = queue.poll(100, TimeUnit.MILLISECONDS);
                if (block == null) {
                    continue;
                }
                String key = blockKey(block);
                if (completedBlocks.contains(key)) {
                    continue;
                }
                try {
                    out.write(block[0] + " " + block[1]);
                    out.newLine();
                    out.flush();

                    String response = in.readLine();
                    if (response == null) {
                        if (!completedBlocks.contains(key)) {
                            queue.put(block);
                        }
                        return;
                    }
                    BigInteger partial = new BigInteger(response.trim());
                    if (completedBlocks.add(key)) {
                        total.updateAndGet(cur -> cur.add(partial));
                        remainingBlocks.decrementAndGet();
                    }
                } catch (IOException | NumberFormatException e) {
                    if (!completedBlocks.contains(key)) {
                        queue.put(block);
                    }
                    return;
                }
            }
            try {
                out.write("-1 -1");
                out.newLine();
                out.flush();
            } catch (IOException ignored) {
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException ignored) {
        }
    }

    public static void runWorker(String host, int port, int threadCount, boolean affinity) throws IOException {
        ForkJoinPool pool;
        if (affinity) {
            pool = createAffinityPool(threadCount, WindowsAffinity.getAvailableCpus());
        } else {
            pool = new ForkJoinPool(threadCount);
        }

        try (
                Socket socket = new Socket(host, port);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()))
        ) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                long start = Long.parseLong(parts[0]);
                long end = Long.parseLong(parts[1]);
                if (start < 0 || end < 0) {
                    break;
                }
                BigInteger partial = pool.invoke(new SquareSumTask(start, end));
                out.write(partial.toString());
                out.newLine();
                out.flush();
            }
        } finally {
            pool.shutdown();
            try {
                if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
                    pool.shutdownNow();
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: java DistributedSquareSum <coordinator|worker> ...");
            System.exit(1);
        }
        if ("coordinator".equalsIgnoreCase(args[0])) {
            if (args.length < 3) {
                System.err.println("Usage: java DistributedSquareSum coordinator <port> <n> [blockSize]");
                System.exit(1);
            }
            int port = Integer.parseInt(args[1]);
            long n = Long.parseLong(args[2]);
            long blockSize = args.length >= 4 ? Long.parseLong(args[3]) : DEFAULT_BLOCK_SIZE;
            runCoordinator(port, n, blockSize);
        } else if ("worker".equalsIgnoreCase(args[0])) {
            if (args.length < 3) {
                System.err.println("Usage: java DistributedSquareSum worker <host> <port> [threads] [affinity]");
                System.exit(1);
            }
            String host = args[1];
            int port = Integer.parseInt(args[2]);
            int threads = args.length >= 4 ? Integer.parseInt(args[3]) : ForkJoinPool.getCommonPoolParallelism();
            boolean affinity = args.length >= 5 && Boolean.parseBoolean(args[4]);
            runWorker(host, port, threads, affinity);
        } else {
            System.err.println("Unknown mode: " + args[0]);
            System.exit(1);
        }
    }
}