package quanlythuvien.dao;

/**
 * Raised when a copy would be shelved in a zone whose loan policy differs from
 * the policy of its document (BR-06).
 * <p>
 * The zone policy decides how long a copy may leave the library, so a
 * {@code SEMESTER} title must not sit on a shelf of the {@code SHORT} reading
 * room. The hold area ({@code is_hold_area = TRUE}) has no policy at all and is
 * never a storage zone.
 * </p>
 */
public class SlotPolicyMismatchException extends DataAccessException {

    private static final long serialVersionUID = 1L;

    private final String slotId;
    private final String slotPolicyId;
    private final String documentPolicyId;

    /**
     * Creates the failure.
     *
     * @param slotId           slot primary key
     * @param slotPolicyId     loan policy of the slot's zone, {@code null} for a
     *                         hold area
     * @param documentPolicyId loan policy of the document
     */
    public SlotPolicyMismatchException(String slotId, String slotPolicyId,
                                       String documentPolicyId) {
        super("Ô kệ " + slotId + " thuộc khu chính sách " + slotPolicyId
                + ", không khớp chính sách " + documentPolicyId + " của tài liệu", null);
        this.slotId = slotId;
        this.slotPolicyId = slotPolicyId;
        this.documentPolicyId = documentPolicyId;
    }

    /** @return slot primary key */
    public String getSlotId() {
        return slotId;
    }

    /** @return loan policy of the slot's zone, {@code null} for a hold area */
    public String getSlotPolicyId() {
        return slotPolicyId;
    }

    /** @return loan policy of the document */
    public String getDocumentPolicyId() {
        return documentPolicyId;
    }
}
