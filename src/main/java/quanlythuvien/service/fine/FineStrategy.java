package quanlythuvien.service.fine;

import java.math.BigDecimal;

/**
 * Calculates an overdue fine for one loan.
 */
@FunctionalInterface
public interface FineStrategy {

    /**
     * Computes the fine amount in whole dong.
     *
     * @param price    document price at assessment time
     * @param daysLate number of late days
     * @return fine amount
     */
    BigDecimal calculate(BigDecimal price, long daysLate);
}
