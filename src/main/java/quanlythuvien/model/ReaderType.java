package quanlythuvien.model;

import quanlythuvien.service.policy.BorrowPolicy;
import quanlythuvien.service.policy.LecturerPolicy;
import quanlythuvien.service.policy.StaffPolicy;
import quanlythuvien.service.policy.StudentPolicy;

/**
 * Reader category stored in {@code reader_detail.reader_type}, mapped to the
 * matching {@link BorrowPolicy}.
 */
public enum ReaderType {

    STUDENT,
    LECTURER,
    STAFF;

    private static final BorrowPolicy STUDENT_POLICY = new StudentPolicy();
    private static final BorrowPolicy LECTURER_POLICY = new LecturerPolicy();
    private static final BorrowPolicy STAFF_POLICY = new StaffPolicy();

    /**
     * Loan policy for this reader category.
     *
     * @return policy carrying the quota and loan length
     */
    public BorrowPolicy policy() {
        return switch (this) {
            case STUDENT -> STUDENT_POLICY;
            case LECTURER -> LECTURER_POLICY;
            case STAFF -> STAFF_POLICY;
        };
    }

    /**
     * Vietnamese label shown on the reader pages.
     *
     * @return display label
     */
    public String label() {
        return switch (this) {
            case STUDENT -> "Sinh viên";
            case LECTURER -> "Giảng viên";
            case STAFF -> "Cán bộ";
        };
    }
}
