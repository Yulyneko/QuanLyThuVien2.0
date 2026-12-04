package quanlythuvien.service.fine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Overdue fine of 0.5% of the document price per late day, capped at 100%.
 */
public final class PerDayFineStrategy implements FineStrategy {

    private static final BigDecimal DAILY_RATE = new BigDecimal("0.005");
    private static final int RESULT_SCALE = 0;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    @Override
    public BigDecimal calculate(BigDecimal price, long daysLate) {
        Objects.requireNonNull(price, "price");
        if (price.signum() < 0) {
            throw new IllegalArgumentException("Giá tài liệu không được âm");
        }
        if (daysLate <= 0) {
            return BigDecimal.ZERO.setScale(RESULT_SCALE, ROUNDING);
        }
        BigDecimal rawFine = price.multiply(DAILY_RATE).multiply(BigDecimal.valueOf(daysLate));
        BigDecimal roundedFine = rawFine.setScale(RESULT_SCALE, ROUNDING);
        BigDecimal priceCap = price.setScale(RESULT_SCALE, RoundingMode.DOWN);
        return roundedFine.min(priceCap);
    }
}
