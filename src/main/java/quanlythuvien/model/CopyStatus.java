package quanlythuvien.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Physical copy lifecycle, mirroring the {@code document_copy.status} enum.
 * Allowed edges match the {@code trg_copy_state_guard} trigger in schema.sql.
 */
public enum CopyStatus {
    AVAILABLE,
    RESERVED,
    ON_LOAN,
    PENDING_INSPECTION,
    DAMAGED,
    LOST,
    MAINTENANCE,
    DISCARDED;

    private static final Set<CopyStatus> FROM_AVAILABLE =
            EnumSet.of(RESERVED, ON_LOAN, MAINTENANCE, DISCARDED);
    private static final Set<CopyStatus> FROM_RESERVED =
            EnumSet.of(AVAILABLE, ON_LOAN);
    private static final Set<CopyStatus> FROM_ON_LOAN =
            EnumSet.of(PENDING_INSPECTION, LOST, DAMAGED);
    private static final Set<CopyStatus> FROM_PENDING_INSPECTION =
            EnumSet.of(AVAILABLE, RESERVED, DAMAGED, LOST, MAINTENANCE);
    private static final Set<CopyStatus> FROM_DAMAGED =
            EnumSet.of(AVAILABLE, MAINTENANCE, DISCARDED);
    private static final Set<CopyStatus> FROM_MAINTENANCE =
            EnumSet.of(AVAILABLE, DISCARDED);
    private static final Set<CopyStatus> FROM_LOST =
            EnumSet.of(AVAILABLE, DISCARDED);
    private static final Set<CopyStatus> FROM_DISCARDED = EnumSet.noneOf(CopyStatus.class);

    /**
     * Tells whether this status may become {@code target}.
     *
     * @param target requested next status
     * @return true when the transition is allowed
     */
    public boolean canTransitionTo(CopyStatus target) {
        if (target == this) {
            return true;
        }
        return switch (this) {
            case AVAILABLE -> FROM_AVAILABLE.contains(target);
            case RESERVED -> FROM_RESERVED.contains(target);
            case ON_LOAN -> FROM_ON_LOAN.contains(target);
            case PENDING_INSPECTION -> FROM_PENDING_INSPECTION.contains(target);
            case DAMAGED -> FROM_DAMAGED.contains(target);
            case MAINTENANCE -> FROM_MAINTENANCE.contains(target);
            case LOST -> FROM_LOST.contains(target);
            case DISCARDED -> FROM_DISCARDED.contains(target);
        };
    }

    /**
     * Applies a transition or fails with a user-facing Vietnamese message.
     *
     * @param target requested next status
     * @throws IllegalStateException when the transition is not allowed
     */
    public void requireTransitionTo(CopyStatus target) {
        if (!canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Không thể chuyển trạng thái bản sao từ " + this + " sang " + target);
        }
    }
}
