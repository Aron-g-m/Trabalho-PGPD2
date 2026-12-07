import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class Test {

    private record ModeRun(
            String mode,
            long n,
            int threads,
            double timeMs,
            BigInteger value,
            boolean valid
    ) {}

    public static BigInteger expectedSum(long n) {
        if (n <= 0) {
            return BigInteger.ZERO;
        }
        BigInteger b = BigInteger.valueOf(n);
        return b.multiply(b.add(BigInteger.ONE))
                .multiply(b.multiply(BigInteger.TWO).add(BigInteger.ONE))
                .divide(BigInteger.valueOf(6));
    }

    public static void main(String[] args) throws Exception {
        long[] nValues = {1_000_000_000L, 5_000_000_000L, 10_000_000_000L};
        int[] threadCounts = {1, 2, 3, 4};
        int basePort = 5050;
        int portOffset = 0;

        printHeader();

        for (long n : nValues) {
            BigInteger expected = expectedSum(n);

            int distWorkers = threadCounts[threadCounts.length - 1];
            long blockSize = Math.max(1L, n / Math.max(1, distWorkers * 2L));
            ModeRun distributedRun = runDistributedOnce(n, blockSize, basePort + (portOffset++), distWorkers, false, expected);

            for (int threads : threadCounts) {
                long startConc = System.nanoTime();
                BigInteger concVal = ConcurrentSquareSum.sumSquaresConcurrent(n, threads);
                double concMs = (System.nanoTime() - startConc) / 1_000_000.0;
                ModeRun concRun = new ModeRun("Concurrent", n, threads, concMs, concVal, concVal.equals(expected));

                long startPar = System.nanoTime();
                BigInteger parVal = ParallelSquareSum.sumSquaresParallel(n, threads);
                double parMs = (System.nanoTime() - startPar) / 1_000_000.0;
                ModeRun parRun = new ModeRun("Parallel", n, threads, parMs, parVal, parVal.equals(expected));

                long startAff = System.nanoTime();
                BigInteger affVal = ParallelSquareSumWithAffinity.sumSquaresParallelWithAffinity(n, threads);
                double affMs = (System.nanoTime() - startAff) / 1_000_000.0;
                ModeRun affRun = new ModeRun("ParallelAffinity", n, threads, affMs, affVal, affVal.equals(expected));

                double baselineMs = Math.max(0.001, concRun.timeMs());

                printRow(concRun, baselineMs, threads);
                printRow(parRun, baselineMs, threads);
                printRow(affRun, baselineMs, threads);

                if (threads == distWorkers) {
                    printRow(distributedRun, baselineMs, distWorkers);
                }
            }
        }
    }

    private static void drainStream(InputStream in, AtomicReference<BigInteger> lastNumber) {
        Thread t = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    try {
                        lastNumber.set(new BigInteger(trimmed));
                    } catch (NumberFormatException ignored) {
                    }
                }
            } catch (Exception ignored) {
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static ModeRun runDistributedOnce(
            long n,
            long blockSize,
            int port,
            int workerCount,
            boolean affinity,
            BigInteger expected
    ) throws Exception {
        long start = System.nanoTime();

        ProcessBuilder coordPb = new ProcessBuilder(
                "java",
                "DistributedSquareSum",
                "coordinator",
                String.valueOf(port),
                String.valueOf(n),
                String.valueOf(blockSize)
        );
        coordPb.directory(new File("."));
        coordPb.redirectErrorStream(true);
        Process coord = coordPb.start();

        AtomicReference<BigInteger> totalRef = new AtomicReference<>(BigInteger.ZERO);
        drainStream(coord.getInputStream(), totalRef);

        Thread.sleep(300);

        List<Process> workers = new ArrayList<>();
        for (int i = 0; i < workerCount; i++) {
            List<String> cmd = new ArrayList<>();
            cmd.add("java");
            if (affinity) {
                cmd.add("--enable-native-access=ALL-UNNAMED");
            }
            cmd.add("DistributedSquareSum");
            cmd.add("worker");
            cmd.add("localhost");
            cmd.add(String.valueOf(port));
            cmd.add("1");
            cmd.add(String.valueOf(affinity));

            ProcessBuilder workerPb = new ProcessBuilder(cmd);
            workerPb.directory(new File("."));
            workerPb.redirectErrorStream(true);
            Process w = workerPb.start();
            drainStream(w.getInputStream(), new AtomicReference<>());
            workers.add(w);
        }

        for (Process w : workers) {
            w.waitFor(10, TimeUnit.SECONDS);
            if (w.isAlive()) {
                w.destroyForcibly();
            }
        }

        coord.waitFor(10, TimeUnit.SECONDS);
        if (coord.isAlive()) {
            coord.destroyForcibly();
        }

        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        BigInteger total = totalRef.get();
        return new ModeRun("Distributed", n, workerCount, elapsedMs, total, total.equals(expected));
    }

    private static void printHeader() {
        System.out.println();
        System.out.printf(
                Locale.US,
                "%-15s | %-7s | %-16s | %-19s | %-5s | %-8s | %-10s | %-17s%n",
                "N",
                "Threads",
                "Mode",
                "Execution Time (ms)",
                "Valid",
                "Speedup",
                "Efficiency",
                "Parallelizability"
        );
        System.out.println("-----------------------------------------------------------------------------------------------------------------");
        System.out.flush();
    }

    private static void printRow(ModeRun run, double baselineMs, int workers) {
        double safeTime = Math.max(0.001, run.timeMs());
        double speedup = baselineMs / safeTime;
        double efficiency = speedup / Math.max(1, workers);
        double parallelizability = (workers > 1)
                ? ((1.0 / speedup) - (1.0 / workers)) / (1.0 - (1.0 / workers))
                : 1.0;
        parallelizability = Math.max(0.0, Math.min(1.0, parallelizability));

        System.out.printf(
                Locale.US,
                "%-15d | %-7d | %-16s | %-19.2f | %-5s | %-8.2f | %-10.2f | %-17.2f%n",
                run.n(),
                run.threads(),
                run.mode(),
                run.timeMs(),
                run.valid() ? "YES" : "NO",
                speedup,
                efficiency,
                parallelizability
        );
        System.out.flush();
    }
}