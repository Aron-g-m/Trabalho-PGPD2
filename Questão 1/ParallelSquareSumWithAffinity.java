import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class ParallelSquareSumWithAffinity {

    private static final long THRESHOLD = 10_000L;

    private static final class WindowsAffinity {

        private static final int THREAD_SET_INFORMATION = 0x0020;
        private static final int THREAD_QUERY_INFORMATION = 0x0040;

        private static final int THREAD_ACCESS =
                THREAD_SET_INFORMATION | THREAD_QUERY_INFORMATION;

        private static final long GROUP_AFFINITY_SIZE = 16L;

        private static final Linker LINKER = Linker.nativeLinker();

        private static final SymbolLookup KERNEL32 =
                SymbolLookup.libraryLookup("kernel32", Arena.global());

        private static MethodHandle downcall(
                String name,
                FunctionDescriptor descriptor
        ) {
            MemorySegment symbol = KERNEL32.find(name)
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "Windows API not found: " + name
                            )
                    );

            return LINKER.downcallHandle(symbol, descriptor);
        }

        private static final MethodHandle GET_CURRENT_PROCESS =
                downcall(
                        "GetCurrentProcess",
                        FunctionDescriptor.of(ValueLayout.ADDRESS)
                );

        private static final MethodHandle GET_CURRENT_THREAD_ID =
                downcall(
                        "GetCurrentThreadId",
                        FunctionDescriptor.of(ValueLayout.JAVA_INT)
                );

        private static final MethodHandle OPEN_THREAD =
                downcall(
                        "OpenThread",
                        FunctionDescriptor.of(
                                ValueLayout.ADDRESS,
                                ValueLayout.JAVA_INT,
                                ValueLayout.JAVA_INT,
                                ValueLayout.JAVA_INT
                        )
                );

        private static final MethodHandle CLOSE_HANDLE =
                downcall(
                        "CloseHandle",
                        FunctionDescriptor.of(
                                ValueLayout.JAVA_INT,
                                ValueLayout.ADDRESS
                        )
                );

        private static final MethodHandle GET_ACTIVE_PROCESSOR_GROUP_COUNT =
                downcall(
                        "GetActiveProcessorGroupCount",
                        FunctionDescriptor.of(ValueLayout.JAVA_SHORT)
                );

        private static final MethodHandle GET_ACTIVE_PROCESSOR_COUNT =
                downcall(
                        "GetActiveProcessorCount",
                        FunctionDescriptor.of(
                                ValueLayout.JAVA_INT,
                                ValueLayout.JAVA_SHORT
                        )
                );

        private static final MethodHandle GET_PROCESS_GROUP_AFFINITY =
                downcall(
                        "GetProcessGroupAffinity",
                        FunctionDescriptor.of(
                                ValueLayout.JAVA_INT,
                                ValueLayout.ADDRESS,
                                ValueLayout.ADDRESS,
                                ValueLayout.ADDRESS
                        )
                );

        private static final MethodHandle SET_THREAD_GROUP_AFFINITY =
                downcall(
                        "SetThreadGroupAffinity",
                        FunctionDescriptor.of(
                                ValueLayout.JAVA_INT,
                                ValueLayout.ADDRESS,
                                ValueLayout.ADDRESS,
                                ValueLayout.ADDRESS
                        )
                );

        private static final MethodHandle GET_THREAD_GROUP_AFFINITY =
                downcall(
                        "GetThreadGroupAffinity",
                        FunctionDescriptor.of(
                                ValueLayout.JAVA_INT,
                                ValueLayout.ADDRESS,
                                ValueLayout.ADDRESS
                        )
                );

        record Cpu(int group, int processor) {

            @Override
            public String toString() {
                return "Group " + group + ", CPU " + processor;
            }
        }

        static List<Cpu> getAvailableCpus() {

            try {
                MemorySegment process =
                        (MemorySegment) GET_CURRENT_PROCESS.invoke();

                int maxGroups = Short.toUnsignedInt(
                        (short) GET_ACTIVE_PROCESSOR_GROUP_COUNT.invoke()
                );

                if (maxGroups <= 0) {
                    throw new IllegalStateException(
                            "No active Windows processor groups"
                    );
                }

                try (Arena arena = Arena.ofConfined()) {

                    MemorySegment groupCount =
                            arena.allocate(ValueLayout.JAVA_SHORT);

                    MemorySegment groupArray =
                            arena.allocate(
                                    (long) maxGroups
                                            * ValueLayout.JAVA_SHORT.byteSize(),
                                    ValueLayout.JAVA_SHORT.byteAlignment()
                            );

                    groupCount.set(
                            ValueLayout.JAVA_SHORT,
                            0,
                            (short) maxGroups
                    );

                    int ok = (int) GET_PROCESS_GROUP_AFFINITY.invoke(
                            process,
                            groupCount,
                            groupArray
                    );

                    if (ok == 0) {
                        throw new IllegalStateException(
                                "GetProcessGroupAffinity failed"
                        );
                    }

                    int actualGroups = Short.toUnsignedInt(
                            groupCount.get(ValueLayout.JAVA_SHORT, 0)
                    );

                    List<Cpu> cpus = new ArrayList<>();

                    for (int i = 0; i < actualGroups; i++) {

                        int group = Short.toUnsignedInt(
                                groupArray.get(
                                        ValueLayout.JAVA_SHORT,
                                        (long) i * 2
                                )
                        );

                        int processorCount =
                                (int) GET_ACTIVE_PROCESSOR_COUNT.invoke(
                                        (short) group
                                );

                        for (int processor = 0;
                             processor < processorCount;
                             processor++) {

                            cpus.add(new Cpu(group, processor));
                        }
                    }

                    if (cpus.isEmpty()) {
                        throw new IllegalStateException(
                                "No available logical processors"
                        );
                    }

                    return List.copyOf(cpus);
                }

            } catch (RuntimeException e) {
                throw e;
            } catch (Throwable e) {
                throw new RuntimeException(
                        "Failed to enumerate Windows processors",
                        e
                );
            }
        }

        static void pinCurrentThread(Cpu cpu) {

            if (cpu.group() < 0 || cpu.group() > 0xFFFF) {
                throw new IllegalArgumentException(
                        "Invalid processor group: " + cpu.group()
                );
            }

            if (cpu.processor() < 0 || cpu.processor() >= 64) {
                throw new IllegalArgumentException(
                        "Invalid processor number: " + cpu.processor()
                );
            }

            long mask = 1L << cpu.processor();

            MemorySegment threadHandle = MemorySegment.NULL;

            try (Arena arena = Arena.ofConfined()) {

                int tid = (int) GET_CURRENT_THREAD_ID.invoke();

                threadHandle = (MemorySegment) OPEN_THREAD.invoke(
                        THREAD_ACCESS,
                        0,
                        tid
                );

                if (threadHandle.equals(MemorySegment.NULL)) {
                    throw new IllegalStateException(
                            "OpenThread failed for thread " + tid
                    );
                }

                MemorySegment requestedAffinity =
                        arena.allocate(GROUP_AFFINITY_SIZE, 8);

                MemorySegment previousAffinity =
                        arena.allocate(GROUP_AFFINITY_SIZE, 8);

                requestedAffinity.set(
                        ValueLayout.JAVA_LONG,
                        0,
                        mask
                );

                requestedAffinity.set(
                        ValueLayout.JAVA_SHORT,
                        8,
                        (short) cpu.group()
                );

                int ok = (int) SET_THREAD_GROUP_AFFINITY.invoke(
                        threadHandle,
                        requestedAffinity,
                        previousAffinity
                );

                if (ok == 0) {
                    throw new IllegalStateException(
                            "SetThreadGroupAffinity failed for " + cpu
                    );
                }

                MemorySegment actualAffinity =
                        arena.allocate(GROUP_AFFINITY_SIZE, 8);

                ok = (int) GET_THREAD_GROUP_AFFINITY.invoke(
                        threadHandle,
                        actualAffinity
                );

                if (ok == 0) {
                    throw new IllegalStateException(
                            "GetThreadGroupAffinity failed"
                    );
                }

                long actualMask = actualAffinity.get(
                        ValueLayout.JAVA_LONG,
                        0
                );

                int actualGroup = Short.toUnsignedInt(
                        actualAffinity.get(
                                ValueLayout.JAVA_SHORT,
                                8
                        )
                );

                if (actualMask != mask || actualGroup != cpu.group()) {
                    throw new IllegalStateException(
                            "Affinity verification failed. Expected "
                                    + cpu + ", actual group=" + actualGroup
                                    + ", mask=0x"
                                    + Long.toHexString(actualMask)
                    );
                }

            } catch (RuntimeException e) {
                throw e;
            } catch (Throwable e) {
                throw new RuntimeException(
                        "Failed to pin thread to " + cpu,
                        e
                );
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

    static final class AffinityWorkerThread
            extends ForkJoinWorkerThread {

        private final WindowsAffinity.Cpu cpu;

        AffinityWorkerThread(
                ForkJoinPool pool,
                WindowsAffinity.Cpu cpu
        ) {
            super(pool);
            this.cpu = cpu;

            setName(
                    "affinity-g" + cpu.group()
                            + "-cpu" + cpu.processor()
            );
        }

        @Override
        protected void onStart() {
            super.onStart();
            WindowsAffinity.pinCurrentThread(cpu);
        }
    }

    private static ForkJoinPool createAffinityPool(
            int threadCount,
            List<WindowsAffinity.Cpu> availableCpus
    ) {

        if (threadCount <= 0) {
            throw new IllegalArgumentException(
                    "threadCount must be positive"
            );
        }

        if (threadCount > availableCpus.size()) {
            throw new IllegalArgumentException(
                    "Requested " + threadCount
                            + " workers, but only "
                            + availableCpus.size()
                            + " logical processors are available"
            );
        }

        AtomicInteger nextCpu = new AtomicInteger();

        ForkJoinPool.ForkJoinWorkerThreadFactory factory = pool -> {

            int index = Math.floorMod(
                    nextCpu.getAndIncrement(),
                    availableCpus.size()
            );

            WindowsAffinity.Cpu cpu = availableCpus.get(index);

            return new AffinityWorkerThread(pool, cpu);
        };

        return new ForkJoinPool(
                threadCount,
                factory,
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

        BigInteger hiPart = BigInteger.valueOf(high).shiftLeft(64);
        BigInteger loPart = new BigInteger(Long.toUnsignedString(low));
        return hiPart.add(loPart);
    }

    static final class SquareSumTask
            extends RecursiveTask<BigInteger> {

        private final long start;
        private final long end;

        SquareSumTask(long start, long end) {
            this.start = start;
            this.end = end;
        }

        @Override
        protected BigInteger compute() {

            long length = end - start + 1;

            if (length <= THRESHOLD) {
                return sumRange(start, end);
            }

            long mid = start + (end - start) / 2;

            SquareSumTask left =
                    new SquareSumTask(start, mid);

            SquareSumTask right =
                    new SquareSumTask(mid + 1, end);

            left.fork();

            BigInteger rightResult = right.compute();

            BigInteger leftResult = left.join();

            return leftResult.add(rightResult);
        }
    }

    public static BigInteger sumSquaresParallelWithAffinity(
            long n,
            int threadCount
    ) {

        if (n <= 0) {
            return BigInteger.ZERO;
        }

        if (threadCount <= 0) {
            throw new IllegalArgumentException(
                    "threadCount must be positive"
            );
        }

        if (!System.getProperty("os.name")
                .toLowerCase()
                .contains("windows")) {

            throw new UnsupportedOperationException(
                    "This implementation requires Windows"
            );
        }

        if (Long.SIZE != 64) {
            throw new UnsupportedOperationException(
                    "This implementation requires a 64-bit JVM"
            );
        }

        List<WindowsAffinity.Cpu> availableCpus =
                WindowsAffinity.getAvailableCpus();

        ForkJoinPool pool = createAffinityPool(
                threadCount,
                availableCpus
        );

        try {
            return pool.invoke(
                    new SquareSumTask(1L, n)
            );
        } finally {

            pool.shutdown();

            try {
                if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
                    pool.shutdownNow();

                    if (!pool.awaitTermination(
                            30,
                            TimeUnit.SECONDS
                    )) {
                        throw new IllegalStateException(
                                "ForkJoinPool did not terminate"
                        );
                    }
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();

                throw new RuntimeException(
                        "Interrupted while shutting down ForkJoinPool",
                        e
                );
            }
        }
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: java ParallelSquareSumWithAffinity <n> [threads]");
            System.exit(1);
        }
        long n = Long.parseLong(args[0]);
        int threads = args.length >= 2
                ? Integer.parseInt(args[1])
                : ForkJoinPool.getCommonPoolParallelism();
        System.out.println(sumSquaresParallelWithAffinity(n, threads));
    }
}