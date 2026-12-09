package quanlythuvien.model;

/**
 * Fine category, mirroring the {@code fine_record.fine_type} enum.
 */
public enum FineType {
    OVERDUE("Trễ hạn"),
    DAMAGE("Hỏng"),
    LOST("Mất");

    private final String label;

    FineType(String label) {
        this.label = label;
    }

    /**
     * Vietnamese label shown on the fine screens.
     *
     * @return display label
     */
    public String label() {
        return label;
    }
}
