package quanlythuvien.service;

import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Role;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Renewal guards (BR-11, BR-12) kept apart from {@link LoanService} so the
 * service stays inside the class complexity budget.
 */
final class LoanRules {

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
