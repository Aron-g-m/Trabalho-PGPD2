import java.math.BigInteger;
import java.util.concurrent.*;

/** Continuidade de ParallelSquareSum: divisão recursiva com ForkJoinPool. */
public class ParallelSquareSum {
    private static final long THRESHOLD = 10_000;
    static class SquareSumTask extends RecursiveTask<BigInteger> {
        private final long start, end;
        SquareSumTask(long start, long end) { this.start = start; this.end = end; }
        protected BigInteger compute() {
            if (end - start < THRESHOLD) return SquareUtils.sumRange(start, end);
            long mid = start + (end - start) / 2;
            SquareSumTask left = new SquareSumTask(start, mid);
            SquareSumTask right = new SquareSumTask(mid + 1, end);
            left.fork();
            BigInteger r = right.compute();
            return left.join().add(r);
        }
    }
    public static BigInteger sumRange(long start, long end, int threads) {
        if (threads < 1) throw new IllegalArgumentException("threads deve ser positivo");
        if (start > end) return BigInteger.ZERO;
        ForkJoinPool pool = new ForkJoinPool(threads);
        try { return pool.invoke(new SquareSumTask(start, end)); }
        finally { pool.shutdown(); }
    }
    public static BigInteger sumSquaresParallel(long n, int threads) { return sumRange(1, n, threads); }
    public static void main(String[] args) {
        System.out.println(sumSquaresParallel(Long.parseLong(args[0]), (args.length > 1 ? Integer.parseInt(args[1]) : Runtime.getRuntime().availableProcessors())));
    }
}
