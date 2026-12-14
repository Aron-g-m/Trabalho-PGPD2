import java.math.BigInteger;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

public class ParallelSquareSum {

    private static final long THRESHOLD = 10_000L;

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

    static class SquareSumTask extends RecursiveTask<BigInteger> {
        private final long start;
        private final long end;

        SquareSumTask(long start, long end) {
            this.start = start;
            this.end = end;
        }

        @Override
        protected BigInteger compute() {
            long length = end - start + 1;
            if (length <= THRESHOLD) {
                return sumRange(start, end);
            }

            long mid = start + (end - start) / 2;
            SquareSumTask left = new SquareSumTask(start, mid);
            SquareSumTask right = new SquareSumTask(mid + 1, end);

            left.fork();
            BigInteger rightResult = right.compute();
            BigInteger leftResult = left.join();
            return leftResult.add(rightResult);
        }
    }

    public static BigInteger sumSquaresParallel(long n, int threadCount) {
        if (n <= 0) {
            return BigInteger.ZERO;
        }
        ForkJoinPool pool = new ForkJoinPool(threadCount);
        try {
            return pool.invoke(new SquareSumTask(1L, n));
        } finally {
            pool.shutdown();
        }
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: java ParallelSquareSum <n> [threads]");
            System.exit(1);
        }
        long n = Long.parseLong(args[0]);
        int threads = args.length >= 2 ? Integer.parseInt(args[1]) : ForkJoinPool.getCommonPoolParallelism();
        System.out.println(sumSquaresParallel(n, threads));
    }
}