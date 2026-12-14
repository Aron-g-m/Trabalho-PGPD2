import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ConcurrentPrimeCount {

    public static boolean isPrime(long n) {
        if (n < 2) {
            return false;
        }
        if (n == 2 || n == 3) {
            return true;
        }
        if (n % 2 == 0 || n % 3 == 0) {
            return false;
        }
        long limit = (long) Math.sqrt(n);
        for (long i = 5; i <= limit; i += 6) {
            if (n % i == 0 || n % (i + 2) == 0) {
                return false;
            }
        }
        return true;
    }

    public static long countPrimesInRange(long start, long end) {
        if (end < 2 || start > end) {
            return 0L;
        }
        long count = 0L;
        long current = Math.max(2L, start);
        if (current == 2L) {
            count++;
            current = 3L;
        } else if (current % 2 == 0) {
            current++;
        }

        for (long i = current; i <= end; i += 2) {
            if (isPrime(i)) {
                count++;
            }
        }
        return count;
    }

    public static long countPrimesConcurrent(long n, int threadCount)
            throws InterruptedException, ExecutionException {
        if (n < 2) {
            return 0L;
        }
        int workers = Math.max(1, (int) Math.min(threadCount, n));
        ExecutorService executor = Executors.newFixedThreadPool(workers);

        try {
            List<Future<Long>> futures = new ArrayList<>(workers);
            long chunkSize = (n + workers - 1) / workers;

            for (int t = 0; t < workers; t++) {
                long start = t * chunkSize + 1;
                long end = Math.min(n, (t + 1) * chunkSize);
                if (start > end) {
                    break;
                }

                Callable<Long> task = () -> countPrimesInRange(start, end);
                futures.add(executor.submit(task));
            }

            long totalPrimes = 0L;
            for (Future<Long> future : futures) {
                totalPrimes += future.get();
            }
            return totalPrimes;
        } finally {
            executor.shutdown();
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: java ConcurrentPrimeCount <n> [threads]");
            System.exit(1);
        }
        long n = Long.parseLong(args[0]);
        int threads = args.length >= 2 ? Integer.parseInt(args[1]) : Runtime.getRuntime().availableProcessors();
        System.out.println(countPrimesConcurrent(n, threads));
    }
}