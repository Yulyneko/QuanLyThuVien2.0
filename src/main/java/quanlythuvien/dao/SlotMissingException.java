package quanlythuvien.dao;

/**
 * Raised when a copy references a slot that no longer exists.
 */
public class SlotMissingException extends DataAccessException {

    private static final long serialVersionUID = 1L;

    private final String slotId;

    /**
     * Creates the failure.
     *
     * @param slotId slot primary key
     */
    public SlotMissingException(String slotId) {
        super("Không tìm thấy ô kệ " + slotId, null);
        this.slotId = slotId;
    }

    /** @return slot primary key */
    public String getSlotId() {
        return slotId;
    }
}
