package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.model.Role;

import java.util.Optional;

/**
 * Approval guards kept apart from {@link ProcurementService} so the service
 * stays inside the class complexity budget.
 */
final class ProcurementRules {

    private ProcurementRules() {
    }

    /**
     * Rejects an approval requested by anyone other than an admin. The role is
     * read from {@code person}, never from the HTTP session.
     *
     * @param actorRole stored role of the actor, empty when unknown
     */
    static void requireAdmin(Optional<Role> actorRole) {
        if (actorRole.isEmpty() || actorRole.get() != Role.ADMIN) {
            throw new LibraryException("Chỉ quản trị viên được duyệt đơn mua");
        }
    }
}
