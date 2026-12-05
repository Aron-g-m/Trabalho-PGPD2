import java.math.BigInteger;

public class Test {

    public static void main(String[] args) throws Exception {
        long[] nValues = {1_000_000_000L, 5_000_000_000L, 10_000_000_000L};
        int[] threadCounts = {1, 2, 3, 4};

        System.out.printf(
                "%-15s | %-8s | %-32s | %-18s | %-32s | %-18s%n",
                "N", "Threads", "Concurrent Result", "Concurrent (ms)", "Parallel Result", "Parallel (ms)"
        );
        System.out.println("-----------------------------------------------------------------------------------------------------------------");

        for (long n : nValues) {
            for (int threads : threadCounts) {
                long startConc = System.nanoTime();
                BigInteger concResult = ConcurrentSquareSum.sumSquaresConcurrent(n, threads);
                double concMs = (System.nanoTime() - startConc) / 1_000_000.0;

                long startPar = System.nanoTime();
                BigInteger parResult = ParallelSquareSum.sumSquaresParallel(n, threads);
                double parMs = (System.nanoTime() - startPar) / 1_000_000.0;

                System.out.printf(
                        "%-15d | %-8d | %-32s | %-18.2f | %-32s | %-18.2f%n",
                        n, threads, concResult, concMs, parResult, parMs
                );
            }
        }
    }
}