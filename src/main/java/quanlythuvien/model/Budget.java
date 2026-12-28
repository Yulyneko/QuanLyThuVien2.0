package quanlythuvien.model;

import quanlythuvien.util.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Yearly procurement budget.
 *
 * @param id          budget primary key
 * @param fiscalYear  budget year, unique across rows
 * @param totalAmount yearly limit, greater than zero
 * @param spentAmount amount already debited by received orders
 */
public record Budget(String id, int fiscalYear, BigDecimal totalAmount, BigDecimal spentAmount) {

    /** @return budget primary key */
    public String getId() {
        return id;
    }

    /** @return budget year */
    public int getFiscalYear() {
        return fiscalYear;
    }

    /** @return yearly limit */
    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    /** @return amount already spent by received orders */
    public BigDecimal getSpentAmount() {
        return spentAmount;
    }

    /** @return limit minus spent amount */
    public BigDecimal getRemainingAmount() {
        return totalAmount.subtract(spentAmount);
    }

    /** @return formatted yearly limit */
    public String getTotalAmountLabel() {
        return Money.format(totalAmount);
    }

    /** @return formatted spent amount */
    public String getSpentAmountLabel() {
        return Money.format(spentAmount);
    }

    /** @return formatted remaining amount */
    public String getRemainingAmountLabel() {
        return Money.format(getRemainingAmount());
    }

    /**
     * Share of the yearly limit already spent, rounded to a whole percent.
     * Used by the budget list progress bar and its warning threshold.
     *
     * @return spent percentage (0 when the limit is not positive)
     */
    public int getSpentPercent() {
        if (totalAmount == null || totalAmount.signum() <= 0) {
            return 0;
        }
        BigDecimal spent = spentAmount == null ? BigDecimal.ZERO : spentAmount;
        return spent.multiply(BigDecimal.valueOf(100))
                .divide(totalAmount, 0, RoundingMode.HALF_UP)
                .intValue();
    }
}
