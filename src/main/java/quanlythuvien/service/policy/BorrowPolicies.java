package quanlythuvien.service.policy;

import quanlythuvien.model.ReaderType;

/**
 * Maps a reader category to its loan limits.
 */
public final class BorrowPolicies {

    private static final BorrowPolicy STUDENT_POLICY = new StudentPolicy();
    private static final BorrowPolicy LECTURER_POLICY = new LecturerPolicy();
    private static final BorrowPolicy STAFF_POLICY = new StaffPolicy();

    private BorrowPolicies() {
    }

    /**
     * Loan policy for one reader category.
     *
     * @param type reader category
     * @return policy carrying the quota and loan length
     */
    public static BorrowPolicy forType(ReaderType type) {
        return switch (type) {
            case STUDENT -> STUDENT_POLICY;
            case LECTURER -> LECTURER_POLICY;
            case STAFF -> STAFF_POLICY;
        };
    }
}
