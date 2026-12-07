import java.math.BigInteger;

/** Soma por laços; o acumulador de 128 bits é descarregado antes de transbordar. */
public final class SquareUtils {
    private SquareUtils() {}
    private static BigInteger unsigned128(long high, long low) {
        return new BigInteger(Long.toUnsignedString(high)).shiftLeft(64)
            .add(new BigInteger(Long.toUnsignedString(low)));
    }
    public static BigInteger sumRange(long start, long end) {
        if (start < 1) throw new IllegalArgumentException("inicio deve ser positivo");
        long low=0, high=0;
        BigInteger total=BigInteger.ZERO;
        for (long i=start; i<=end; i++) {
            long sqLow=i*i, sqHigh=Math.multiplyHigh(i,i);
            long newLow=low+sqLow;
            long carry=Long.compareUnsigned(newLow,low)<0 ? 1 : 0;
            long newHigh=high+sqHigh+carry;
            if (Long.compareUnsigned(newHigh,high)<0) {
                total=total.add(unsigned128(high,low));
                low=sqLow; high=sqHigh;
            } else { low=newLow; high=newHigh; }
            if(i==Long.MAX_VALUE) break;
        }
        return total.add(unsigned128(high,low));
    }
}
