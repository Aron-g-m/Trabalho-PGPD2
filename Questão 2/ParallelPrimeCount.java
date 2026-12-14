import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

public class ParallelPrimeCount {

    private static final long THRESHOLD = 10_000L;

    static class PrimeCountTask extends RecursiveTask<Long> {
        private final long start;
        private final long end;

        PrimeCountTask(long start, long end) {
            this.start = start;
            this.end = end;
        }

        @Override
        protected Long compute() {
            long length = end - start + 1;
            if (length <= THRESHOLD) {
                return ConcurrentPrimeCount.countPrimesInRange(start, end);
            }

            long mid = start + (end - start) / 2;
            PrimeCountTask left = new PrimeCountTask(start, mid);
            PrimeCountTask right = new PrimeCountTask(mid + 1, end);

            left.fork();
            long rightResult = right.compute();
            long leftResult = left.join();
            return leftResult + rightResult;
        }
    }

    public static long countPrimesParallel(long n, int threadCount) {
        if (n < 2) {
            return 0L;
        }
        ForkJoinPool pool = new ForkJoinPool(threadCount);
        try {
            return pool.invoke(new PrimeCountTask(1L, n));
        } finally {
            pool.shutdown();
        }
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: java ParallelPrimeCount <n> [threads]");
            System.exit(1);
        }
        long n = Long.parseLong(args[0]);
        int threads = args.length >= 2 ? Integer.parseInt(args[1]) : ForkJoinPool.getCommonPoolParallelism();
        System.out.println(countPrimesParallel(n, threads));
    }
}