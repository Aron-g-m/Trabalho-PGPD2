import java.math.BigInteger;
import java.util.*;
import java.util.concurrent.*;

/** Continuidade de ConcurrentSquareSum: pool fixo e Future. */
public class ConcurrentSquareSum {
    public static BigInteger sumRange(long start, long end, int threads) throws Exception {
        if (threads < 1) throw new IllegalArgumentException("threads deve ser positivo");
        if (start > end) return BigInteger.ZERO;
        int workers = (int) Math.min(threads, end - start + 1);
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            List<Future<BigInteger>> results = new ArrayList<>();
            long length = end - start + 1, base = length / workers, extra = length % workers;
            long next = start;
            for (int t = 0; t < workers; t++) {
                long a = next, b = a + base - 1 + (t < extra ? 1 : 0);
                results.add(pool.submit(() -> SquareUtils.sumRange(a, b)));
                if (t + 1 < workers) next = b + 1;
            }
            BigInteger total = BigInteger.ZERO;
            for (Future<BigInteger> result : results) total = total.add(result.get());
            return total;
        } finally { pool.shutdownNow(); }
    }
    public static BigInteger sumSquaresConcurrent(long n, int threads) throws Exception {
        return sumRange(1, n, threads);
    }
    public static void main(String[] args) throws Exception {
        System.out.println(sumSquaresConcurrent(Long.parseLong(args[0]), (args.length > 1 ? Integer.parseInt(args[1]) : Runtime.getRuntime().availableProcessors())));
    }
}
