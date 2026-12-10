package quanlythuvien.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Purchase order lifecycle, mirroring the {@code purchase_order.status} enum.
 */
public enum PurchaseState {
    DRAFT,
    SUBMITTED,
    APPROVED,
    RECEIVED,
    CANCELLED;

    private static final Set<PurchaseState> FROM_DRAFT =
            EnumSet.of(SUBMITTED, CANCELLED);
    private static final Set<PurchaseState> FROM_SUBMITTED =
            EnumSet.of(APPROVED, CANCELLED);
    private static final Set<PurchaseState> FROM_APPROVED =
            EnumSet.of(RECEIVED, CANCELLED);
    private static final Set<PurchaseState> FROM_RECEIVED = EnumSet.noneOf(PurchaseState.class);
    private static final Set<PurchaseState> FROM_CANCELLED = EnumSet.noneOf(PurchaseState.class);

    /**
     * Tells whether this state may become {@code target}.
     *
     * @param target requested next state
     * @return true when the transition is allowed
     */
    public boolean canTransitionTo(PurchaseState target) {
        return switch (this) {
            case DRAFT -> FROM_DRAFT.contains(target);
            case SUBMITTED -> FROM_SUBMITTED.contains(target);
            case APPROVED -> FROM_APPROVED.contains(target);
            case RECEIVED -> FROM_RECEIVED.contains(target);
            case CANCELLED -> FROM_CANCELLED.contains(target);
        };
    }

    /**
     * Applies a transition or fails with a user-facing Vietnamese message.
     *
     * @param target requested next state
     * @throws IllegalStateException when the transition is not allowed
     */
    public void requireTransitionTo(PurchaseState target) {
        if (!canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Không thể chuyển trạng thái đơn mua từ " + this + " sang " + target);
        }
    }

    /**
     * Vietnamese label shown on the purchase screens.
     *
     * @return display label
     */
    public String label() {
        return switch (this) {
            case DRAFT -> "Nháp";
            case SUBMITTED -> "Chờ duyệt";
            case APPROVED -> "Đã duyệt";
            case RECEIVED -> "Đã nhận hàng";
            case CANCELLED -> "Đã huỷ";
        };
    }
}
