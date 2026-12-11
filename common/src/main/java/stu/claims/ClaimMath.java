package stu.claims;

import java.math.BigInteger;

/** Integer won/point allocations. No current catalogue prices are involved. */
public final class ClaimMath {
    private ClaimMath() { }
    public static long number(Object value) {
        if (value == null) return 0;
        try { return new java.math.BigDecimal(value.toString()).longValueExact(); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("정수 금액·수량 자료를 확인해 주세요."); }
    }
    public static long positive(Object value) {
        long n = number(value);
        if (n <= 0 || n > 9999999999L) throw new IllegalArgumentException("수량은 양의 정수여야 합니다.");
        return n;
    }
    public static long share(long total, long position, long quantity) {
        if (total < 0 || position < 0 || quantity <= 0 || position > quantity)
            throw new IllegalArgumentException("배분 기준을 확인해 주세요.");
        return BigInteger.valueOf(total).multiply(BigInteger.valueOf(position))
                .divide(BigInteger.valueOf(quantity)).longValueExact();
    }
    public static long delta(long total, long done, long count, long quantity) {
        return share(total, Math.addExact(done, count), quantity) - share(total, done, quantity);
    }
}
