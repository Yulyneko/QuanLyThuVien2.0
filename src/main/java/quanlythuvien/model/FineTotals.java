package quanlythuvien.model;

import java.math.BigDecimal;
import java.util.List;

import quanlythuvien.util.Money;

/**
 * Totals shown on the reader fine page.
 *
 * @param count         number of fines
 * @param unpaidCount   number of open fines
 * @param unpaidAmount  outstanding amount in whole dong
 */
public record FineTotals(int count, int unpaidCount, BigDecimal unpaidAmount) {

    /**
     * Sums a reader's fines.
     *
     * @param fines fines to summarise
     * @return totals, zero when the list is empty
     */
    public static FineTotals of(List<FineSummary> fines) {
        int unpaid = 0;
        BigDecimal unpaidAmount = BigDecimal.ZERO;
        for (FineSummary fine : fines) {
            if (fine.isUnpaid()) {
                unpaid++;
                unpaidAmount = unpaidAmount.add(fine.getAmount());
            }
        }
        return new FineTotals(fines.size(), unpaid, unpaidAmount);
    }

    /** @return number of fines */
    public int getCount() {
        return count;
    }

    /** @return number of open fines */
    public int getUnpaidCount() {
        return unpaidCount;
    }

    /** @return outstanding amount in whole dong */
    public BigDecimal getUnpaidAmount() {
        return unpaidAmount;
    }

    /** @return outstanding amount formatted as grouped dong */
    public String getUnpaidAmountLabel() {
        return Money.format(unpaidAmount);
    }
}
