import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class TestPrimes {

    private record ModeRun(
            String mode,
            long n,
            int workersOrThreads,
            double timeMs,
            long value,
            boolean valid
    ) {}

    private static final Map<Long, Long> EXPECTED_PRIME_COUNTS = Map.of(
            1_000_000L, 78_498L,
            5_000_000L, 348_513L,
            10_000_000L, 664_579L
    );

    public static long expectedPrimes(long n) {
        Long exact = EXPECTED_PRIME_COUNTS.get(n);
        if (exact != null) {
            return exact;
        }
        return ConcurrentPrimeCount.countPrimesInRange(1L, n);
    }

    public static void main(String[] args) throws Exception {
        long[] nValues = {1_000_000L, 5_000_000L, 10_000_000L};
        int[] counts = {1, 2, 3, 4};
        int basePort = 6050;
        int portOffset = 0;

        printHeader();

        for (long n : nValues) {
            long expected = expectedPrimes(n);
            double singleThreadBaselineMs = -1.0;

            for (int count : counts) {
                long startConc = System.nanoTime();
                long concVal = ConcurrentPrimeCount.countPrimesConcurrent(n, count);
                double concMs = (System.nanoTime() - startConc) / 1_000_000.0;
                ModeRun concRun = new ModeRun("Concurrent", n, count, concMs, concVal, concVal == expected);

                if (count == 1) {
                    singleThreadBaselineMs = Math.max(0.001, concRun.timeMs());
                }

                long startPar = System.nanoTime();
                long parVal = ParallelPrimeCount.countPrimesParallel(n, count);
                double parMs = (System.nanoTime() - startPar) / 1_000_000.0;
                ModeRun parRun = new ModeRun("Parallel", n, count, parMs, parVal, parVal == expected);

                long startAff = System.nanoTime();
                long affVal = ParallelPrimeCountWithAffinity.countPrimesParallelWithAffinity(n, count);
                double affMs = (System.nanoTime() - startAff) / 1_000_000.0;
                ModeRun affRun = new ModeRun("ParallelAffinity", n, count, affMs, affVal, affVal == expected);

                long blockSize = Math.max(1_000L, n / (count * 4L));

                ModeRun distNoAffRun = runDistributed(
                        n, blockSize, basePort + (portOffset++), count, 1, false, expected
                );

                ModeRun distAffRun = runDistributed(
                        n, blockSize, basePort + (portOffset++), count, 1, true, expected
                );

                printRow(concRun, singleThreadBaselineMs, count);
                printRow(parRun, singleThreadBaselineMs, count);
                printRow(affRun, singleThreadBaselineMs, count);
                printRow(distNoAffRun, singleThreadBaselineMs, count);
                printRow(distAffRun, singleThreadBaselineMs, count);
            }
        }
    }

    private static void drainStream(InputStream in, AtomicLong lastNumber) {
        Thread t = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    try {
                        lastNumber.set(Long.parseLong(trimmed));
                    } catch (NumberFormatException ignored) {
                    }
                }
            } catch (Exception ignored) {
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static ModeRun runDistributed(
            long n,
            long blockSize,
            int port,
            int clientCount,
            int threadsPerClient,
            boolean affinity,
            long expected
    ) throws Exception {
        long start = System.nanoTime();

        ProcessBuilder coordPb = new ProcessBuilder(
                "java",
                "DistributedPrimeCount",
                "coordinator",
                String.valueOf(port),
                String.valueOf(n),
                String.valueOf(blockSize)
        );
        coordPb.directory(new File("."));
        coordPb.redirectErrorStream(true);
        Process coord = coordPb.start();

        AtomicLong totalRef = new AtomicLong(-1L);
        drainStream(coord.getInputStream(), totalRef);

        Thread.sleep(250);

        List<Process> workers = new ArrayList<>();
        for (int i = 0; i < clientCount; i++) {
            List<String> cmd = new ArrayList<>();
            cmd.add("java");
            if (affinity) {
                cmd.add("--enable-native-access=ALL-UNNAMED");
            }
            cmd.add("DistributedPrimeCount");
            cmd.add("worker");
            cmd.add("localhost");
            cmd.add(String.valueOf(port));
            cmd.add(String.valueOf(threadsPerClient));
            cmd.add(String.valueOf(affinity));

            ProcessBuilder workerPb = new ProcessBuilder(cmd);
            workerPb.directory(new File("."));
            workerPb.redirectErrorStream(true);
            Process w = workerPb.start();
            drainStream(w.getInputStream(), new AtomicLong());
            workers.add(w);
        }

        for (Process w : workers) {
            w.waitFor(30, TimeUnit.SECONDS);
            if (w.isAlive()) {
                w.destroyForcibly();
            }
        }

        coord.waitFor(30, TimeUnit.SECONDS);
        if (coord.isAlive()) {
            coord.destroyForcibly();
        }

        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        long total = totalRef.get();
        String modeLabel = affinity ? "DistClientAff" : "DistClientNoAff";
        return new ModeRun(modeLabel, n, clientCount, elapsedMs, total, total == expected);
    }

    private static void printHeader() {
        System.out.println();
        System.out.printf(
                Locale.US,
                "%-12s | %-15s | %-16s | %-19s | %-10s | %-5s | %-8s | %-10s%n",
                "N",
                "Threads/Clients",
                "Mode",
                "Execution Time (ms)",
                "Primes",
                "Valid",
                "Speedup",
                "Efficiency"
        );
        System.out.println("-----------------------------------------------------------------------------------------------------------------");
        System.out.flush();
    }

    private static void printRow(ModeRun run, double baselineMs, int workers) {
        double safeTime = Math.max(0.001, run.timeMs());
        double speedup = baselineMs / safeTime;
        double efficiency = speedup / Math.max(1, workers);

        System.out.printf(
                Locale.US,
                "%-12d | %-15d | %-16s | %-19.2f | %-10d | %-5s | %-8.2f | %-10.2f%n",
                run.n(),
                run.workersOrThreads(),
                run.mode(),
                run.timeMs(),
                run.value(),
                run.valid() ? "YES" : "NO",
                speedup,
                efficiency
        );
        System.out.flush();
    }
}