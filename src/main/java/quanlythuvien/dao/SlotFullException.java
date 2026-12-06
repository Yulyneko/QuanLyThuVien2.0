package quanlythuvien.dao;

/**
 * Raised when a slot already holds as many copies as it can.
 */
public class SlotFullException extends DataAccessException {

    private static final long serialVersionUID = 1L;

    private final String slotId;
    private final int capacity;

    /**
     * Creates the failure.
     *
     * @param slotId   slot primary key
     * @param capacity slot capacity
     */
    public SlotFullException(String slotId, int capacity) {
        super("Ô kệ " + slotId + " đã đầy (sức chứa " + capacity + " bản sao)", null);
        this.slotId = slotId;
        this.capacity = capacity;
    }

    /** @return slot primary key */
    public String getSlotId() {
        return slotId;
    }

    /** @return slot capacity */
    public int getCapacity() {
        return capacity;
    }
}
