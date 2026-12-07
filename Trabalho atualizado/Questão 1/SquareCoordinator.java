import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Um bloco por conexão em voo; devoluções são aceitas uma única vez. */
public class SquareCoordinator {
    private final long n, blockSize;
    private CountDownLatch ready;
    private long next = 1;
    private BigInteger total = BigInteger.ZERO;
    private boolean exhausted;
    private int active;
    private final Deque<long[]> retry = new ArrayDeque<>();
    private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    private final CountDownLatch done = new CountDownLatch(1);
    private SquareCoordinator(long n, long blockSize) { this.n = n; this.blockSize = blockSize; }
    private synchronized long[] take() throws InterruptedException {
        while (retry.isEmpty() && exhausted && active > 0) wait();
        long[] block;
        if (!retry.isEmpty()) block = retry.removeFirst();
        else if (!exhausted) {
            long end = next + Math.min(blockSize - 1, n - next);
            block = new long[]{next, end};
            if (end == n) exhausted = true; else next = end + 1;
        } else return null;
        active++;
        return block;
    }
    private synchronized void finish(long[] block, BigInteger value) {
        active--;
        if (value == null) retry.addFirst(block); else total = total.add(value);
        if (exhausted && retry.isEmpty() && active == 0) done.countDown();
        notifyAll();
    }
    private void serve(Socket socket) {
        long[] block = null;
        try (socket;
             DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
             DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()))) {
            ready.await();
            while ((block = take()) != null) {
                out.writeLong(block[0]); out.writeLong(block[1]); out.flush();
                BigInteger value;
                try { value = new BigInteger(in.readUTF()); }
                catch (NumberFormatException e) { throw new IOException("Resultado inválido", e); }
                if (value.signum() < 0 || value.compareTo(BigInteger.valueOf(block[1]).pow(2).multiply(BigInteger.valueOf(block[1]-block[0]+1))) > 0) throw new IOException("Soma inválida");
                finish(block, value); block = null;
            }
            out.writeLong(0); out.writeLong(0); out.flush();
        } catch (IOException | InterruptedException e) {
            if (block != null) {
                System.err.printf("Reenviando [%d, %d]: %s%n", block[0], block[1], e.toString());
                finish(block, null);
            }
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
        } finally { sockets.remove(socket); }
    }
    public static void main(String[] args) throws Exception {
        if (args.length < 3) throw new IllegalArgumentException("Uso: SquareCoordinator N bloco porta [timeoutMs] [clientesIniciais]");
        long n = Long.parseLong(args[0]), size = Long.parseLong(args[1]);
        int port = Integer.parseInt(args[2]), timeout = args.length > 3 ? Integer.parseInt(args[3]) : 300000;
        if (n < 1 || size < 1 || timeout < 1) throw new IllegalArgumentException("N, bloco e timeout devem ser positivos");
        SquareCoordinator c = new SquareCoordinator(n, size);
        int initial = args.length > 4 ? Integer.parseInt(args[4]) : 1;
        if (initial < 1) throw new IllegalArgumentException("clientesIniciais deve ser positivo");
        c.ready = new CountDownLatch(initial);
        ExecutorService handlers = Executors.newCachedThreadPool();
        long begin = System.nanoTime();
        try (ServerSocket server = new ServerSocket(port)) {
            server.setSoTimeout(200);
            System.out.println("READY " + server.getLocalPort()); System.out.flush();
            while (c.done.getCount() != 0) {
                try {
                    Socket s = server.accept(); s.setSoTimeout(timeout); s.setTcpNoDelay(true);
                    c.sockets.add(s); c.ready.countDown(); handlers.submit(() -> c.serve(s));
                } catch (SocketTimeoutException ignored) { }
            }
            System.out.printf(Locale.ROOT, "RESULT %s TIME_MS %.3f%n", c.total, (System.nanoTime()-begin)/1e6);
        } finally {
            handlers.shutdown();
            if (!handlers.awaitTermination(2, TimeUnit.SECONDS)) {
                for (Socket s : c.sockets) try { s.close(); } catch (IOException ignored) { }
                handlers.shutdownNow();
            }
        }
    }
}
