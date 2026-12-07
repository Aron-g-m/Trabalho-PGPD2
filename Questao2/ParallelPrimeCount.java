import java.util.concurrent.*;

/** Continuidade de ParallelSquareSum: divisão recursiva com ForkJoinPool. */
public class ParallelPrimeCount {
    private static final long THRESHOLD = 10_000;
    static class PrimeCountTask extends RecursiveTask<Long> {
        private final long start, end;
        PrimeCountTask(long start, long end) { this.start = start; this.end = end; }
        protected Long compute() {
            if (end - start < THRESHOLD) return PrimeUtils.countRange(start, end);
            long mid = start + (end - start) / 2;
            PrimeCountTask left = new PrimeCountTask(start, mid);
            PrimeCountTask right = new PrimeCountTask(mid + 1, end);
            left.fork();
            long r = right.compute();
            return left.join() + r;
        }
    }
    public static long countRange(long start, long end, int threads) {
        if (threads < 1) throw new IllegalArgumentException("threads deve ser positivo");
        if (start > end) return 0;
        ForkJoinPool pool = new ForkJoinPool(threads);
        try { return pool.invoke(new PrimeCountTask(start, end)); }
        finally { pool.shutdown(); }
    }
    public static long countPrimesParallel(long n, int threads) { return countRange(1, n, threads); }
    public static void main(String[] args) {
        System.out.println(countPrimesParallel(Long.parseLong(args[0]), Integer.parseInt(args[1])));
    }
}
