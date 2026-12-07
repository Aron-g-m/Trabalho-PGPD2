/** Teste determinístico por divisões; não usa fórmula de contagem. */
public final class PrimeUtils {
    private PrimeUtils() {}
    public static boolean isPrime(long n) {
        if (n < 2) return false;
        if (n % 2 == 0) return n == 2;
        if (n % 3 == 0) return n == 3;
        // d <= n/d evita overflow de d*d.
        for (long d = 5; d <= n / d; d += 6)
            if (n % d == 0 || n % (d + 2) == 0) return false;
        return true;
    }
    public static long countRange(long start, long end) {
        long count = 0;
        if (start > end) return 0;
        for (long i = Math.max(1, start); i <= end; i++) {
            if (isPrime(i)) count++;
            if (i == Long.MAX_VALUE) break;
        }
        return count;
    }
}
