import java.util.*;
import java.util.concurrent.*;

/** Continuidade de ConcurrentSquareSum: pool fixo e Future. */
public class ConcurrentPrimeCount {
    public static long countRange(long start, long end, int threads) throws Exception {
        if (threads < 1) throw new IllegalArgumentException("threads deve ser positivo");
        if (start > end) return 0;
        int workers = (int) Math.min(threads, end - start + 1);
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            List<Future<Long>> results = new ArrayList<>();
            long length = end - start + 1, base = length / workers, extra = length % workers;
            long next = start;
            for (int t = 0; t < workers; t++) {
                long a = next, b = a + base - 1 + (t < extra ? 1 : 0);
                results.add(pool.submit(() -> PrimeUtils.countRange(a, b)));
                if (t + 1 < workers) next = b + 1;
            }
            long total = 0;
            for (Future<Long> result : results) total += result.get();
            return total;
        } finally { pool.shutdownNow(); }
    }
    public static long countPrimesConcurrent(long n, int threads) throws Exception {
        return countRange(1, n, threads);
    }
    public static void main(String[] args) throws Exception {
        System.out.println(countPrimesConcurrent(Long.parseLong(args[0]), Integer.parseInt(args[1])));
    }
}
