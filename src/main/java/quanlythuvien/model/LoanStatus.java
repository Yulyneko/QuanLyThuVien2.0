package quanlythuvien.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Loan lifecycle, mirroring the {@code loan.status} enum.
 */
public enum LoanStatus {
    BORROWED,
    OVERDUE,
    PENDING_INSPECTION,
    RETURNED,
    LOST;

    private static final Set<LoanStatus> FROM_BORROWED =
            EnumSet.of(OVERDUE, PENDING_INSPECTION, LOST);
    private static final Set<LoanStatus> FROM_OVERDUE =
            EnumSet.of(PENDING_INSPECTION, LOST);
    private static final Set<LoanStatus> FROM_PENDING_INSPECTION =
            EnumSet.of(RETURNED, LOST);
    private static final Set<LoanStatus> FROM_RETURNED = EnumSet.noneOf(LoanStatus.class);
    private static final Set<LoanStatus> FROM_LOST = EnumSet.noneOf(LoanStatus.class);

    /**
     * Tells whether this status may become {@code target}.
     *
     * @param target requested next status
     * @return true when the transition is allowed
     */
    public boolean canTransitionTo(LoanStatus target) {
        if (target == this) {
            return true;
        }
        return switch (this) {
            case BORROWED -> FROM_BORROWED.contains(target);
            case OVERDUE -> FROM_OVERDUE.contains(target);
            case PENDING_INSPECTION -> FROM_PENDING_INSPECTION.contains(target);
            case RETURNED -> FROM_RETURNED.contains(target);
            case LOST -> FROM_LOST.contains(target);
        };
    }

    /**
     * Applies a transition or fails with a user-facing Vietnamese message.
     *
     * @param target requested next status
     * @throws IllegalStateException when the transition is not allowed
     */
    public void requireTransitionTo(LoanStatus target) {
        if (!canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Không thể chuyển trạng thái phiếu mượn từ " + this + " sang " + target);
        }
    }

    /**
     * Vietnamese label shown on the reader profile history table.
     *
     * @return display label
     */
    public String label() {
        return switch (this) {
            case BORROWED -> "Đang mượn";
            case OVERDUE -> "Quá hạn";
            case PENDING_INSPECTION -> "Chờ kiểm tra";
            case RETURNED -> "Đã trả";
            case LOST -> "Mất";
        };
    }
}
