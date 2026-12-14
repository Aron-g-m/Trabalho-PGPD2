import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ConcurrentSquareSum {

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

    public static BigInteger sumSquaresConcurrent(long n, int threadCount)
            throws InterruptedException, ExecutionException {
        if (n <= 0) {
            return BigInteger.ZERO;
        }
        int workers = Math.max(1, (int) Math.min(threadCount, n));
        ExecutorService executor = Executors.newFixedThreadPool(workers);

        try {
            List<Future<BigInteger>> futures = new ArrayList<>(workers);
            long chunkSize = (n + workers - 1) / workers;

            for (int t = 0; t < workers; t++) {
                long start = t * chunkSize + 1;
                long end = Math.min(n, (t + 1) * chunkSize);
                if (start > end) {
                    break;
                }

                Callable<BigInteger> task = () -> sumRange(start, end);
                futures.add(executor.submit(task));
            }

            BigInteger totalSum = BigInteger.ZERO;
            for (Future<BigInteger> future : futures) {
                totalSum = totalSum.add(future.get());
            }
            return totalSum;
        } finally {
            executor.shutdown();
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: java ConcurrentSquareSum <n> [threads]");
            System.exit(1);
        }
        long n = Long.parseLong(args[0]);
        int threads = args.length >= 2 ? Integer.parseInt(args[1]) : Runtime.getRuntime().availableProcessors();
        System.out.println(sumSquaresConcurrent(n, threads));
    }
}