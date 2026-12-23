package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.service.policy.BorrowPolicy;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Return requests, post-return inspection and loan renewals.
 * <p>
 * Inspection runs in one transaction owned by the service: the loan row is
 * locked, the copy state is validated and the fine is assessed before the
 * loan is closed. Dates come from the injected {@link ClockProvider}; the
 * database triggers remain the final authority and their rejections are
 * translated into {@link LibraryException} messages.
 * </p>
 */
public final class LoanService {

    private static final Logger log = LoggerFactory.getLogger(LoanService.class);

    /** Page size used by the loan screens. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    private final ReaderService readerService;
    private final LoanDao loanDao;
    private final ClockProvider clock;
    private final FineService fineService;

    /**
     * Creates the service.
     *
     * @param readerService quota and reader profile lookups
     * @param loanDao       loan writes and reads
     * @param clock         clock used for loan dates
     * @param fineService   fine assessment called by the inspection
     */
    public LoanService(ReaderService readerService, LoanDao loanDao,
                       ClockProvider clock, FineService fineService) {
        this.readerService = Objects.requireNonNull(readerService, "readerService");
        this.loanDao = Objects.requireNonNull(loanDao, "loanDao");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.fineService = Objects.requireNonNull(fineService, "fineService");
    }

    /**
     * Marks a loan for post-return inspection.
     *
     * @param loanId  loan primary key
     * @param actorId reader or librarian requesting the return
     * @throws LibraryException when the loan is missing, already pending or
     *                          closed
     */
    public void requestReturn(String loanId, String actorId) {
        String id = requiredText(loanId, "Mã phiếu mượn không được để trống");
        String actor = requiredText(actorId, "Mã người dùng không được để trống");
        run(connection -> {
            LoanDao.LoanSnapshot loan = loanDao.lockLoan(connection, id)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
            LoanRules.requireReturnAuthority(loan.readerId(), actor,
                    loanDao.actorRole(connection, actor));
            if (loan.status() == LoanStatus.PENDING_INSPECTION) {
                throw new LibraryException("Phiếu mượn đã ở trạng thái chờ kiểm tra");
            }
            requireTransition(loan.status(), LoanStatus.PENDING_INSPECTION);
            loanDao.markPendingInspection(connection, id, clock.localDateTime());
            return null;
        });
        log.info("Return requested for loan {} by {}", id, actor);
    }

    /**
     * Closes a pending inspection. Damaged copies take the schema's damaged
     * path: the loan becomes {@code RETURNED} and the copy {@code DAMAGED},
     * then the overdue and damage fines are assessed in the same transaction.
     *
     * @param loanId  loan primary key
     * @param damaged true when the returned copy is damaged
     * @param actorId librarian performing the inspection
     * @throws LibraryException when the loan is missing or not pending
     */
    public void inspect(String loanId, boolean damaged, String actorId) {
        inspect(loanId, damaged ? DamageLevel.HEAVY : null, actorId);
    }

    /**
     * Closes a pending inspection. A damaged copy becomes {@code DAMAGED}, a
     * lost one {@code LOST}, an intact one {@code AVAILABLE}; the loan becomes
     * {@code RETURNED} and the overdue, damage or loss fines are assessed in
     * the same transaction.
     *
     * @param loanId      loan primary key
     * @param damageLevel condition found by the inspector, {@code null} when intact
     * @param actorId     librarian performing the inspection
     * @throws LibraryException when the loan is missing or not pending
     */
    public void inspect(String loanId, DamageLevel damageLevel, String actorId) {
        String id = requiredText(loanId, "Mã phiếu mượn không được để trống");
        String inspector = requiredText(actorId, "Mã thủ thư không được để trống");
        run(connection -> {
            LoanDao.LoanSnapshot loan = loanDao.lockLoan(connection, id)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
            requirePendingInspection(loan.status());
            closePendingInspection(connection, loan, id, damageLevel, inspector,
                    returnDateOf(loan));
            return null;
        });
        log.info("Loan {} inspected by {} (condition={})", id, inspector, damageLevel);
    }

    private void closePendingInspection(Connection connection, LoanDao.LoanSnapshot loan,
                                        String loanId, DamageLevel damageLevel, String inspector,
                                        LocalDate returnDate) throws SQLException {
        CopyStatus target = inspectedCopyStatus(connection, loan, damageLevel);
        requireCopyTransition(target);
        loanDao.completeInspection(connection, new LoanDao.Inspection(loanId, loan.copyId(),
                target, inspector, returnDate, clock.localDateTime()));
        fineService.assess(connection, loanId, returnDate, damageLevel);
    }

    /**
     * Date the reader handed the copy back. Fines stop at the return request;
     * using the inspection date would charge days the reader no longer kept
     * the book.
     *
     * @param loan locked loan snapshot
     * @return requested return date, or today when the return was never
     *         requested through the reader screens
     */
    private LocalDate returnDateOf(LoanDao.LoanSnapshot loan) {
        return LoanRules.effectiveReturnDate(loan.returnRequestedAt(), clock.localDateTime());
    }

    /**
     * Copy status after inspection. An intact copy that a pending reservation
     * is waiting for becomes {@code RESERVED} so the next reader in the queue
     * can borrow it, and nobody else can take it from the shelf.
     *
     * @param connection    active transaction
     * @param loan          locked loan snapshot
     * @param damageLevel   condition found by the inspector, null when intact
     * @return target copy status
     * @throws SQLException when the copy lookup fails
     */
    private CopyStatus inspectedCopyStatus(Connection connection, LoanDao.LoanSnapshot loan,
                                           DamageLevel damageLevel) throws SQLException {
        if (damageLevel != null) {
            return damageLevel == DamageLevel.LOST ? CopyStatus.LOST : CopyStatus.DAMAGED;
        }
        String documentId = loanDao.documentOfCopy(connection, loan.copyId())
                .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
        if (loanDao.countPendingReservations(connection, documentId) > 0L) {
            return CopyStatus.RESERVED;
        }
        return CopyStatus.AVAILABLE;
    }

    /**
     * Extends a loan by the policy loan length of its reader (BR-11, BR-12).
     *
     * @param loanId  loan primary key
     * @param actorId reader or librarian performing the renewal
     * @throws LibraryException when the loan is not renewable
     */
    public void renew(String loanId, String actorId) {
        String id = requiredText(loanId, "Mã phiếu mượn không được để trống");
        String actor = requiredText(actorId, "Mã người dùng không được để trống");
        LocalDate newDueDate = run(connection -> {
            LoanDao.RenewalSnapshot loan = loanDao.lockForRenew(connection, id)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
            LoanRules.requireBorrowed(loan.status());
            LoanRules.requireRenewalAuthority(loan.readerId(), actor,
                    loanDao.actorRole(connection, actor));
            ReaderProfile profile = readerService.profile(connection, loan.readerId())
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            requireActiveCard(profile);
            LoanRules.requireNotOverdue(clock.today(), loan.dueDate());
            requireNoUnpaidFine(connection, loan.readerId());
            requireNoPendingHold(connection, loan.copyId());
            BorrowPolicy readerPolicy = policyFor(profile);
            int renewalLimit = Math.min(readerPolicy.maxRenewals(), loan.maxRenewals());
            LoanRules.requireRenewalsLeft(loan.renewCount(), renewalLimit);
            LocalDate extended = loan.dueDate().plusDays(loan.loanDays());
            loanDao.extend(connection, id, extended);
            return extended;
        });
        log.info("Loan {} renewed by {} (new due date {})", id, actor, newDueDate);
    }

    /**
     * Fines attached to a loan, used by the inspection flash message.
     *
     * @param loanId loan primary key
     * @return loan fines
     */
    public List<FineSummary> finesForLoan(String loanId) {
        return fineService.byLoan(loanId);
    }

    /**
     * Reads one loan for the detail screens.
     *
     * @param loanId loan primary key
     * @return the loan, or empty when the id is blank or unknown
     */
    public Optional<LoanSummary> find(String loanId) {
        if (loanId == null || loanId.isBlank()) {
            return Optional.empty();
        }
        return loanDao.find(loanId.trim());
    }

    /**
     * One page of loans, optionally filtered by status.
     *
     * @param status status filter, may be {@code null}
     * @param page   1-based page number
     * @param size   requested page size
     * @return page of loans
     */
    public Page<LoanSummary> page(LoanStatus status, int page, int size) {
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        return loanDao.page(status, pageNumber, pageSize);
    }

    /**
     * Loans still out for one reader, used by the self-service page.
     *
     * @param readerId reader primary key
     * @return active loans ordered by due date
     */
    public List<LoanSummary> activeLoans(String readerId) {
        if (readerId == null || readerId.isBlank()) {
            return List.of();
        }
        return loanDao.activeByReader(readerId.trim());
    }

    private <T> T run(LoanDao.Work<T> work) {
        try {
            return loanDao.inTransaction(work);
        } catch (DataAccessException e) {
            throw SqlFailureTranslator.loanFailure(e).orElseThrow(() -> e);
        }
    }

    private void requireActiveCard(ReaderProfile profile) {
        if (!profile.isActive()) {
            throw new LibraryException("Thẻ bạn đọc đã bị khóa");
        }
        // Checked against the service clock so an expired lock does not block renewal.
        LocalDateTime lockedUntil = profile.getLockedUntil();
        if (lockedUntil != null && lockedUntil.isAfter(clock.localDateTime())) {
            throw new LibraryException("Tài khoản đang bị khóa");
        }
    }

    private BorrowPolicy policyFor(ReaderProfile profile) {
        ReaderType type = profile.getReaderType();
        if (type == null) {
            throw new LibraryException("Loại độc giả không hợp lệ");
        }
        return type.policy();
    }

    private void requireNoUnpaidFine(Connection connection, String readerId) throws SQLException {
        if (loanDao.countUnpaidFines(connection, readerId) > 0L) {
            throw new LibraryException("Độc giả còn phạt chưa thanh toán");
        }
    }

    private void requireNoPendingHold(Connection connection, String copyId) throws SQLException {
        String documentId = loanDao.documentOfCopy(connection, copyId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
        if (loanDao.countPendingReservations(connection, documentId) > 0L) {
            throw new LibraryException("Tài liệu đang có người đặt trước");
        }
    }

    private static void requireTransition(LoanStatus from, LoanStatus to) {
        try {
            from.requireTransitionTo(to);
        } catch (IllegalStateException e) {
            throw new LibraryException(e.getMessage(), e);
        }
    }

    private static void requirePendingInspection(LoanStatus status) {
        if (status != LoanStatus.PENDING_INSPECTION) {
            throw new LibraryException("Phiếu mượn chưa ở trạng thái chờ kiểm tra");
        }
    }

    private static void requireCopyTransition(CopyStatus target) {
        try {
            CopyStatus.PENDING_INSPECTION.requireTransitionTo(target);
        } catch (IllegalStateException e) {
            throw new LibraryException(e.getMessage(), e);
        }
    }

    private static String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new LibraryException(message);
        }
        return value.trim();
    }
}
