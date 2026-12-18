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
import quanlythuvien.model.Notification;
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
 * QR checkout, return request and post-return inspection.
 * <p>
 * Checkout runs in one transaction owned by the service: the copy row is
 * locked, the QR token is consumed for this reader, quota is checked and the
 * copy state is validated before the reservation update and the loan insert.
 * Dates come from the injected {@link ClockProvider}; the database triggers
 * remain the final authority and their rejections are translated into
 * {@link LibraryException} messages.
 * </p>
 */
public final class LoanService {

    private static final Logger log = LoggerFactory.getLogger(LoanService.class);

    /** Page size used by the loan screens. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    private final QrTokenService qrTokenService;
    private final ReaderService readerService;
    private final LoanDao loanDao;
    private final ClockProvider clock;
    private final FineService fineService;
    private final NotificationCenter notifications;

    /**
     * Creates the service with a private no-op notification center.
     *
     * @param qrTokenService single-use token consumer
     * @param readerService  quota and reader profile lookups
     * @param loanDao        loan writes and reads
     * @param clock          clock used for loan dates
     * @param fineService    fine assessment called by the inspection
     */
    public LoanService(QrTokenService qrTokenService, ReaderService readerService,
                       LoanDao loanDao, ClockProvider clock, FineService fineService) {
        this(qrTokenService, readerService, loanDao, clock, fineService, NotificationCenter.create());
    }

    /**
     * Creates the service.
     *
     * @param qrTokenService single-use token consumer
     * @param readerService  quota and reader profile lookups
     * @param loanDao        loan writes and reads
     * @param clock          clock used for loan dates
     * @param fineService    fine assessment called by the inspection
     * @param notifications  center that receives checkout events
     */
    public LoanService(QrTokenService qrTokenService, ReaderService readerService,
                       LoanDao loanDao, ClockProvider clock, FineService fineService,
                       NotificationCenter notifications) {
        this.qrTokenService = Objects.requireNonNull(qrTokenService, "qrTokenService");
        this.readerService = Objects.requireNonNull(readerService, "readerService");
        this.loanDao = Objects.requireNonNull(loanDao, "loanDao");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.fineService = Objects.requireNonNull(fineService, "fineService");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
    }

    /**
     * Checks a copy out to a reader after validating the QR token.
     *
     * @param readerId reader primary key
     * @param copyId   copy primary key
     * @param rawToken raw QR token scanned or typed for this reader
     * @param actorId  librarian performing the checkout
     * @return the new loan id
     * @throws LibraryException when the copy, token, quota or copy state is
     *                          rejected; nothing is inserted in that case
     */
    public String checkout(String readerId, String copyId, String rawToken, String actorId) {
        String reader = requiredText(readerId, "Mã độc giả không được để trống");
        String copy = requiredText(copyId, "Mã bản sao không được để trống");
        String loanId = run(connection -> {
            LoanDao.CopySnapshot snapshot = loanDao.lockCopy(connection, copy)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
            loanDao.lockReader(connection, reader)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            if (!qrTokenService.consume(connection, rawToken, reader)) {
                throw new LibraryException("Mã QR không hợp lệ");
            }
            ReaderProfile profile = readerService.profile(reader)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            Optional<String> blocked = readerService.borrowBlockReason(profile);
            if (blocked.isPresent()) {
                throw new LibraryException(blocked.get());
            }
            Optional<String> hold =
                    loanDao.findPendingReservation(connection, snapshot.documentId(), reader,
                            clock.localDateTime());
            boolean ownHold = snapshot.status() == CopyStatus.RESERVED && hold.isPresent();
            requireBorrowableCopy(snapshot.status(), ownHold);
            if (ownHold) {
                loanDao.promoteToAvailable(connection, copy);
            }
            if (hold.isPresent()) {
                loanDao.fulfillReservation(connection, hold.get());
            }
            LocalDate today = clock.today();
            LocalDate dueDate = today.plusDays(loanTerm(snapshot));
            return loanDao.insert(connection, reader, copy, today, dueDate);
        });
        log.info("Loan {} checked out for reader {} by {}", loanId, reader, actorId);
        notifications.publish(new Notification("CHECKOUT",
                "Phiếu mượn " + loanId + " đã tạo cho độc giả " + reader,
                clock.localDateTime()));
        return loanId;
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
        run(connection -> {
            LoanDao.LoanSnapshot loan = loanDao.lockLoan(connection, id)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
            if (loan.status() == LoanStatus.PENDING_INSPECTION) {
                throw new LibraryException("Phiếu mượn đã ở trạng thái chờ kiểm tra");
            }
            requireTransition(loan.status(), LoanStatus.PENDING_INSPECTION);
            loanDao.markPendingInspection(connection, id, clock.localDateTime());
            return null;
        });
        log.info("Return requested for loan {} by {}", id, actorId);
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
        LocalDateTime requestedAt = loan.returnRequestedAt();
        return requestedAt == null ? clock.today() : requestedAt.toLocalDate();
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
            LoanRules.requireNotOverdue(clock.today(), loan.dueDate());
            requireNoUnpaidFine(connection, loan.readerId());
            requireNoPendingHold(connection, loan.copyId());
            BorrowPolicy readerPolicy = policyFor(loan.readerId());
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

    private static void requireBorrowableCopy(CopyStatus status, boolean ownHold) {
        if (status == CopyStatus.AVAILABLE || ownHold) {
            return;
        }
        if (status == CopyStatus.RESERVED) {
            throw new LibraryException("Bản sao đang được đặt trước cho độc giả khác");
        }
        throw new LibraryException("Bản sao không sẵn sàng để mượn");
    }

    /**
     * Loan length promised by the document policy.
     * <p>
     * {@code loan_policy.loan_days} is the term of the shelf zone the title
     * lives in: a semester textbook may stay out for a whole term while a
     * research title is lent for a few days. The reader policy still caps how
     * many books may be out and how often a loan may be renewed.
     * </p>
     *
     * @param snapshot locked copy with its document policy
     * @return loan term in days
     */
    private static int loanTerm(LoanDao.CopySnapshot snapshot) {
        if (snapshot.loanDays() <= 0) {
            throw new LibraryException("Chính sách mượn của tài liệu không hợp lệ");
        }
        return snapshot.loanDays();
    }

    private BorrowPolicy policyFor(String readerId) {
        ReaderProfile profile = readerService.profile(readerId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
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
