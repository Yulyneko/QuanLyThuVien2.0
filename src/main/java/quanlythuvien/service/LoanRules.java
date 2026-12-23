package quanlythuvien.service;

import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Role;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Renewal guards (BR-11, BR-12) kept apart from {@link LoanService} so the
 * service stays inside the class complexity budget.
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
        if (actorId.equals(readerId)) {
            return;
        }
        if (actorRole.isPresent() && actorRole.get() == Role.READER) {
            throw new LibraryException("Bạn chỉ có thể gia hạn phiếu của mình");
        }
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
        if (actorId.equals(readerId)) {
            return;
        }
        if (actorRole.isEmpty()
                || (actorRole.get() != Role.LIBRARIAN && actorRole.get() != Role.ADMIN)) {
            throw new LibraryException("Bạn chỉ có thể trả phiếu của mình");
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
