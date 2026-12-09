package quanlythuvien.model;

import java.math.BigDecimal;

/**
 * Damage severity stored in {@code fine_record.damage_level} (BR-28).
 * <p>
 * The percentage is the share of the document price charged as a damage fine.
 * </p>
 */
public enum DamageLevel {

    LIGHT(new BigDecimal("0.20"), "Hỏng nhẹ"),
    HEAVY(new BigDecimal("0.50"), "Hỏng nặng"),
    UNUSABLE(BigDecimal.ONE, "Không dùng được");

    private final BigDecimal priceShare;
    private final String label;

    DamageLevel(BigDecimal priceShare, String label) {
        this.priceShare = priceShare;
        this.label = label;
    }

    /**
     * Share of the document price charged for this damage level.
     *
     * @return fraction between 0 and 1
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
