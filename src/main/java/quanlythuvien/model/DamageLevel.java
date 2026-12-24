package quanlythuvien.model;

import java.math.BigDecimal;

/**
 * Copy condition recorded by an inspection (BR-28).
 * <p>
 * The percentage is the share of the document price charged when the copy comes
 * back in this condition. {@link #LOST} is an inspection outcome rather than a
 * damage grade: it charges 200% of the price, the same ceiling as a 100%
 * overdue fine plus a 100% damage fine, and is stored as
 * {@code fine_type = 'LOST'} with an empty {@code damage_level} column.
 * </p>
 */
public enum DamageLevel {

    LIGHT(new BigDecimal("0.20"), "Hỏng nhẹ"),
    HEAVY(new BigDecimal("0.50"), "Hỏng nặng"),
    UNUSABLE(BigDecimal.ONE, "Không dùng được"),
    LOST(new BigDecimal("2.00"), "Mất sách");

    private final BigDecimal priceShare;
    private final String label;

    DamageLevel(BigDecimal priceShare, String label) {
        this.priceShare = priceShare;
        this.label = label;
    }

    /**
     * Share of the document price charged for this damage level.
     *
     * @return share of the price, up to 2 for a lost copy
     */
    public BigDecimal priceShare() {
        return priceShare;
    }

    /**
     * Vietnamese label shown on the inspection and fine screens.
     *
     * @return display label
     */
    public String label() {
        return label;
    }
}
