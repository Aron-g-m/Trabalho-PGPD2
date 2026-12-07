/** Testes locais com oráculo independente (crivo). */
public class Test {
    public static void main(String[] args) throws Exception {
        boolean[] composite = new boolean[100001];
        for (int i=2; i*i<composite.length; i++) if (!composite[i])
            for (int j=i*i; j<composite.length; j+=i) composite[j]=true;
        long expected=0;
        for (int i=0; i<composite.length; i++) {
            boolean prime=i>=2 && !composite[i];
            if (PrimeUtils.isPrime(i)!=prime) throw new AssertionError("isPrime "+i);
            if(prime) expected++;
        }
        for(int t : new int[]{1,2,3,4}) {
            if(ConcurrentPrimeCount.countPrimesConcurrent(100000,t)!=expected) throw new AssertionError("concurrent");
            if(ParallelPrimeCount.countPrimesParallel(100000,t)!=expected) throw new AssertionError("parallel");
            for(long n : new long[]{0,1,2,3,10,101}) {
                long ref=PrimeUtils.countRange(1,n);
                if(ConcurrentPrimeCount.countPrimesConcurrent(n,t)!=ref || ParallelPrimeCount.countPrimesParallel(n,t)!=ref)
                    throw new AssertionError("borda "+n);
            }
        }
        if(PrimeUtils.countRange(Long.MAX_VALUE,Long.MAX_VALUE)!=0) throw new AssertionError("overflow");
        System.out.println("OK: primalidade 0..100000, contagens, threads, bordas e overflow");
    }
}
