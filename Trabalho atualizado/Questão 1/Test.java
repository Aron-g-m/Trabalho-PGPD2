import java.math.BigInteger;
/** Fórmula apenas como oráculo de teste; o cálculo de produção usa laços. */
public class Test {
    static BigInteger reference(long n) {
        BigInteger x=BigInteger.valueOf(n);
        return x.multiply(x.add(BigInteger.ONE)).multiply(x.shiftLeft(1).add(BigInteger.ONE)).divide(BigInteger.valueOf(6));
    }
    static void check(BigInteger actual, BigInteger expected) {
        if(!actual.equals(expected)) throw new AssertionError(actual+" != "+expected);
    }
    public static void main(String[] args) throws Exception {
        for(long n:new long[]{0,1,2,10,101,100000}) for(int t:new int[]{1,2,3,4}) {
            check(ConcurrentSquareSum.sumSquaresConcurrent(n,t),reference(n));
            check(ParallelSquareSum.sumSquaresParallel(n,t),reference(n));
        }
        // Intervalos altos curtos verificam conversão unsigned e descarregamento do acumulador.
        for(long end:new long[]{10000000000000L,Long.MAX_VALUE}) {
            long start=end-1000;
            BigInteger expected=reference(end).subtract(reference(start-1));
            check(SquareUtils.sumRange(start,end),expected);
            check(ConcurrentSquareSum.sumRange(start,end,3),expected);
            check(ParallelSquareSum.sumRange(start,end,3),expected);
        }
        System.out.println("OK: ambos os modelos, 1/2/3/4 threads, bordas e overflow de 128 bits");
    }
}
