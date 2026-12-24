package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Role;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Loan guards shared by the reader and desk flows (BR-11, BR-12), kept apart
 * from {@link LoanService} so the service stays inside the class complexity
 * budget.
 */
final class LoanRules {

    private static final long RETURN_HOLD_GRACE_HOURS = 48;

    private LoanRules() {
    }

    /**
     * Rejects loans that are not currently out on loan.
     *
     * @param status current loan status
     */
    static void requireBorrowed(LoanStatus status) {
        if (status != LoanStatus.BORROWED) {
            throw new LibraryException("Chỉ phiếu đang mượn mới được gia hạn");
        }
    }

    /**
     * Rejects a renewal requested by another reader; librarians and admins are
     * allowed. The role comes from {@code person}, never from the session.
     *
     * @param readerId  reader owning the loan
     * @param actorId   person asking for the renewal
     * @param actorRole stored role of the actor, empty when unknown
     */
    static void requireRenewalAuthority(String readerId, String actorId,
                                        Optional<Role> actorRole) {
        requireSelfOrStaff(readerId, actorId, actorRole,
                "Bạn chỉ có thể gia hạn phiếu của mình");
    }

    /**
     * Rejects a return request from someone other than the owning reader or a
     * librarian/admin. The role comes from {@code person}, never from the
     * session.
     *
     * @param readerId  reader owning the loan
     * @param actorId   person asking for the return
     * @param actorRole stored role of the actor, empty when unknown
     */
    static void requireReturnAuthority(String readerId, String actorId,
                                       Optional<Role> actorRole) {
        requireSelfOrStaff(readerId, actorId, actorRole,
                "Bạn chỉ có thể trả phiếu của mình");
    }

    private static void requireSelfOrStaff(String readerId, String actorId,
                                           Optional<Role> actorRole, String message) {
        if (actorId.equals(readerId)) {
            return;
        }
        if (actorRole.isEmpty()
                || (actorRole.get() != Role.LIBRARIAN && actorRole.get() != Role.ADMIN)) {
            throw new LibraryException(message);
        }
    }

    /**
     * Wraps a loan state transition rejection in a user-facing error.
     *
     * @param from current loan status
     * @param to   requested loan status
     */
    static void requireTransition(LoanStatus from, LoanStatus to) {
        requireCopyState(() -> from.requireTransitionTo(to));
    }

    /**
     * Validates the copy transition from {@code PENDING_INSPECTION} to the
     * inspected status.
     *
     * @param target status chosen by the inspection
     */
    static void requireCopyTransition(CopyStatus target) {
        requireCopyState(() -> CopyStatus.PENDING_INSPECTION.requireTransitionTo(target));
    }

    private static void requireCopyState(Runnable transition) {
        try {
            transition.run();
        } catch (IllegalStateException e) {
            throw new LibraryException(e.getMessage(), e);
        }
    }

    /**
     * Copy status after an intact return: a copy becomes {@code RESERVED} only
     * while pending reservations outnumber the copies already held, keeping
     * the invariant {@code RESERVED <= PENDING} for every document.
     * <p>
     * The document row is locked before counting so two concurrent returns of
     * the same title see each other's update.
     * </p>
     *
     * @param loanDao     loan DAO sharing the transaction
     * @param connection  active transaction
     * @param copyId      returned copy
     * @param damageLevel condition found by the inspector, null when intact
     * @return target copy status
     * @throws SQLException when the copy lookup fails
     */
    static CopyStatus inspectedCopyStatus(LoanDao loanDao, Connection connection,
                                          String copyId, DamageLevel damageLevel)
            throws SQLException {
        if (damageLevel != null) {
            return damageLevel == DamageLevel.LOST ? CopyStatus.LOST : CopyStatus.DAMAGED;
        }
        String documentId = loanDao.documentOfCopy(connection, copyId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
        loanDao.lockDocument(connection, documentId);
        long pending = loanDao.countPendingReservations(connection, documentId);
        long reserved = loanDao.countReservedCopies(connection, documentId);
        return pending > reserved ? CopyStatus.RESERVED : CopyStatus.AVAILABLE;
    }

    /**
     * Blocks a walk-in loan while the document's available copies are needed
     * to satisfy pending holds that do not have a {@code RESERVED} copy yet.
     * <p>
     * The caller must already hold the document row lock so two desk loans
     * cannot both pass the check.
     * </p>
     *
     * @param loanDao     loan DAO sharing the transaction
     * @param connection  active transaction with the document row locked
     * @param documentId  document primary key
     * @throws SQLException when a count query fails
     */
    static void requireWalkInAvailable(LoanDao loanDao, Connection connection, String documentId)
            throws SQLException {
        long pending = loanDao.countPendingReservations(connection, documentId);
        long reserved = loanDao.countReservedCopies(connection, documentId);
        long waiting = Math.max(0, pending - reserved);
        if (loanDao.countAvailableCopies(connection, documentId) <= waiting) {
            throw new LibraryException("Bản sao đang được giữ cho đặt trước");
        }
    }

    /**
     * Return date used for overdue fines. A return request freezes the date
     * while the reader has up to 48 hours to hand the copy in; after that the
     * actual receipt date applies so nobody can keep a book indefinitely
     * without being charged.
     *
     * @param requestedAt timestamp the reader asked for the return, may be null
     * @param now         current timestamp from the service clock
     * @return effective return date
     */
    static LocalDate effectiveReturnDate(LocalDateTime requestedAt, LocalDateTime now) {
        if (requestedAt == null || now.isAfter(requestedAt.plusHours(RETURN_HOLD_GRACE_HOURS))) {
            return now.toLocalDate();
        }
        return requestedAt.toLocalDate();
    }

    /**
     * Rejects a renewal once the due date has passed.
     *
     * @param today   current date from the service clock
     * @param dueDate current due date
     */
    static void requireNotOverdue(LocalDate today, LocalDate dueDate) {
        if (today.isAfter(dueDate)) {
            throw new LibraryException("Phiếu mượn đã quá hạn, không thể gia hạn");
        }
    }

    /**
     * Rejects a renewal once the combined limit is used up.
     * <p>
     * The effective limit is the stricter of the reader allowance and the
     * document policy, so a title lent for a few days cannot be kept alive by
     * a reader profile that allows many renewals.
     * </p>
     *
     * @param renewCount   renewals already used
     * @param renewalLimit effective limit, already combined by the caller
     */
    static void requireRenewalsLeft(int renewCount, int renewalLimit) {
        if (renewCount >= renewalLimit) {
            throw new LibraryException("Phiếu mượn đã hết lượt gia hạn");
        }
    }
}
