import java.io.*;
import java.net.*;

public class PrimeWorker {
    public static void main(String[] args) throws Exception {
        if (args.length != 4) throw new IllegalArgumentException("Uso: PrimeWorker host porta concurrent|parallel threads");
        String mode = args[2]; int threads = Integer.parseInt(args[3]);
        if ((!mode.equals("concurrent") && !mode.equals("parallel")) || threads < 1)
            throw new IllegalArgumentException("Modo ou threads inválidos");
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(args[0], Integer.parseInt(args[1])), 10000);
            socket.setTcpNoDelay(true);
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            while (true) {
                long start = in.readLong(), end = in.readLong();
                if (start == 0 && end == 0) break;
                if (start < 1 || end < start) throw new IOException("Intervalo inválido");
                long count = mode.equals("concurrent")
                    ? ConcurrentPrimeCount.countRange(start, end, threads)
                    : ParallelPrimeCount.countRange(start, end, threads);
                out.writeLong(count); out.flush();
            }
        }
    }
}
