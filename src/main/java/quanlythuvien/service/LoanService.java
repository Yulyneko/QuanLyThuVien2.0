package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;

import java.time.LocalDate;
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

    /**
     * Creates the service.
     *
     * @param qrTokenService single-use token consumer
     * @param readerService  quota and reader profile lookups
     * @param loanDao        loan writes and reads
     * @param clock          clock used for loan dates
     */
    public LoanService(QrTokenService qrTokenService, ReaderService readerService,
                       LoanDao loanDao, ClockProvider clock) {
        this.qrTokenService = Objects.requireNonNull(qrTokenService, "qrTokenService");
        this.readerService = Objects.requireNonNull(readerService, "readerService");
        this.loanDao = Objects.requireNonNull(loanDao, "loanDao");
        this.clock = Objects.requireNonNull(clock, "clock");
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
            LocalDate dueDate = today.plusDays(loanDays(profile));
            return loanDao.insert(connection, reader, copy, today, dueDate);
        });
        log.info("Loan {} checked out for reader {} by {}", loanId, reader, actorId);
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
     * path: the loan becomes {@code RETURNED} and the copy {@code DAMAGED}.
     * Fine calculation belongs to a later task.
     *
     * @param loanId  loan primary key
     * @param damaged true when the returned copy is damaged
     * @param actorId librarian performing the inspection
     * @throws LibraryException when the loan is missing or not pending
     */
    public void inspect(String loanId, boolean damaged, String actorId) {
        String id = requiredText(loanId, "Mã phiếu mượn không được để trống");
        String inspector = requiredText(actorId, "Mã thủ thư không được để trống");
        run(connection -> {
            LoanDao.LoanSnapshot loan = loanDao.lockLoan(connection, id)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
            requirePendingInspection(loan.status());
            CopyStatus target = damaged ? CopyStatus.DAMAGED : CopyStatus.AVAILABLE;
            requireCopyTransition(target);
            loanDao.completeInspection(connection, new LoanDao.Inspection(id, loan.copyId(),
                    damaged, inspector, clock.today(), clock.localDateTime()));
            return null;
        });
        log.info("Loan {} inspected by {} (damaged={})", id, inspector, damaged);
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

    private static int loanDays(ReaderProfile profile) {
        ReaderType type = profile.getReaderType();
        if (type == null) {
            throw new LibraryException("Loại độc giả không hợp lệ");
        }
        return type.policy().loanDays();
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
