package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.AuditActor;
import quanlythuvien.dao.FineDao;
import quanlythuvien.dao.FineDao.FineInsert;
import quanlythuvien.model.AuditEntry;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineFilter;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;
import quanlythuvien.model.Notification;
import quanlythuvien.model.Page;
import quanlythuvien.model.Role;
import quanlythuvien.service.fine.FineStrategy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Fine assessment, collection and waiver (BR-26, BR-28, BR-30).
 * <p>
 * Assessment is idempotent: a loan never carries two fines of the same
 * category. The amount always comes from the injected {@link FineStrategy} or
 * {@link DamageLevel} percentage, never from the database trigger, and the
 * return date comes from the injected {@link ClockProvider}.
 * </p>
 */
public class FineService {

    private static final Logger log = LoggerFactory.getLogger(FineService.class);

    private static final int MONEY_SCALE = 2;
    private static final int MAX_REASON_LENGTH = 255;
    private static final String AUDIT_ACTION_PAID = "FINE_PAID";
    private static final String AUDIT_ENTITY = "FINE_RECORD";

    /** Page size used by the fine screens. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    private final FineDao fineDao;
    private final FineStrategy fineStrategy;
    private final ClockProvider clock;
    private final AuditService auditService;
    private final NotificationCenter notifications;

    /**
     * Creates the service with a private no-op notification center.
     *
     * @param fineDao      fine reads and writes
     * @param fineStrategy overdue fine formula
     * @param clock        clock used for return and payment dates
     * @param auditService audit trail writer
     */
    public FineService(FineDao fineDao, FineStrategy fineStrategy, ClockProvider clock,
                       AuditService auditService) {
        this(fineDao, fineStrategy, clock, auditService, NotificationCenter.create());
    }

    /**
     * Creates the service.
     *
     * @param fineDao       fine reads and writes
     * @param fineStrategy  overdue fine formula
     * @param clock         clock used for return and payment dates
     * @param auditService  audit trail writer
     * @param notifications center that receives payment events
     */
    public FineService(FineDao fineDao, FineStrategy fineStrategy, ClockProvider clock,
                       AuditService auditService, NotificationCenter notifications) {
        this.fineDao = Objects.requireNonNull(fineDao, "fineDao");
        this.fineStrategy = Objects.requireNonNull(fineStrategy, "fineStrategy");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.auditService = Objects.requireNonNull(auditService, "auditService");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
    }

    /**
     * Assesses the fines of a returned loan in its own transaction.
     *
     * @param loanId     loan primary key
     * @param returnedOn date the copy came back
     * @throws LibraryException when the loan is missing or the insert fails
     */
    public void assess(String loanId, LocalDate returnedOn) {
        String id = requiredText(loanId, "Mã phiếu mượn không được để trống");
        Objects.requireNonNull(returnedOn, "returnedOn");
        fineDao.inTransaction(connection -> {
            fineDao.lockLoan(connection, id);
            assessLocked(connection, id, returnedOn, null);
            return null;
        });
    }

    /**
     * Assesses the fines on a transaction connection already held by the
     * caller, so the return transition and its fines commit together.
     *
     * @param connection  transaction connection
     * @param loanId      loan primary key
     * @param returnedOn  date the copy came back
     * @param damageLevel damage severity from the inspection, may be
     *                    {@code null} when the copy came back intact
     * @throws SQLException when a statement fails
     */
    public void assess(Connection connection, String loanId, LocalDate returnedOn,
                       DamageLevel damageLevel) throws SQLException {
        String id = requiredText(loanId, "Mã phiếu mượn không được để trống");
        Objects.requireNonNull(returnedOn, "returnedOn");
        assessLocked(connection, id, returnedOn, damageLevel);
    }

    private void assessLocked(Connection connection, String loanId, LocalDate returnedOn,
                              DamageLevel damageLevel) throws SQLException {
        FineDao.LoanFine loan = fineDao.loanForFine(connection, loanId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
        // A lost copy is charged the replacement rate (200%) instead of overdue days.
        if (damageLevel != DamageLevel.LOST) {
            assessOverdue(connection, loan, returnedOn);
        }
        assessDamage(connection, loan, damageLevel);
    }

    private void assessOverdue(Connection connection, FineDao.LoanFine loan, LocalDate returnedOn)
            throws SQLException {
        if (!returnedOn.isAfter(loan.dueDate())) {
            return;
        }
        long daysLate = ChronoUnit.DAYS.between(loan.dueDate(), returnedOn);
        BigDecimal amount = fineStrategy.calculate(loan.price(), daysLate);
        insertOnce(connection, new FineInsert(loan.loanId(), FineType.OVERDUE, null,
                loan.price(), (int) daysLate, amount));
    }

    private void assessDamage(Connection connection, FineDao.LoanFine loan, DamageLevel level)
            throws SQLException {
        if (level == null) {
            return;
        }
        boolean lost = level == DamageLevel.LOST;
        BigDecimal amount = loan.price().multiply(level.priceShare())
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        insertOnce(connection, new FineInsert(loan.loanId(),
                lost ? FineType.LOST : FineType.DAMAGE,
                lost ? null : level, loan.price(), 0, amount));
    }

    private void insertOnce(Connection connection, FineInsert fine) throws SQLException {
        if (fineDao.exists(connection, fine.loanId(), fine.fineType())) {
            log.debug("Fine {} already recorded for loan {}", fine.fineType(), fine.loanId());
            return;
        }
        String fineId = fineDao.insert(connection, fine);
        log.info("Fine {} of {} d recorded for loan {}", fineId, fine.amount(), fine.loanId());
    }

    /**
     * Records the collection of a fine.
     *
     * @param fineId  fine primary key
     * @param actorId librarian who collected the money
     * @throws LibraryException when the fine is missing, paid or waived
     */
    public void pay(String fineId, String actorId) {
        String id = requiredText(fineId, "Mã phiếu phạt không được để trống");
        String collector = requiredText(actorId, "Mã thủ thư không được để trống");
        String readerId = fineDao.inTransaction(connection -> {
            requireCollector(connection, collector);
            FineDao.FineRow fine = requireOpenFine(connection, id);
            fineDao.markPaid(connection, id, clock.today(), collector);
            auditService.record(connection, new AuditEntry(collector, AUDIT_ACTION_PAID,
                    AUDIT_ENTITY, id, describe(fine, null),
                    "paid=true; collectedBy=" + collector));
            return fine.readerId();
        });
        log.info("Fine {} collected by {} for reader {}", id, collector, readerId);
        LocalDateTime now = clock.localDateTime();
        notifications.publish(new Notification("FINE_PAID", readerId,
                "Đã thu phạt " + id, now));
        notifications.publish(new Notification("FINE_PAID", Notification.ADMINS,
                "Thủ thư " + collector + " đã thu phạt " + id
                        + " của độc giả " + readerId, now));
    }

    /**
     * Waives a fine. Only an admin may waive, and a reason is mandatory.
     *
     * @param fineId  fine primary key
     * @param reason  reason shown on the fine list
     * @param actorId admin performing the waiver
     * @throws LibraryException when the reason is blank, the actor is not an
     *                          admin or the fine is already settled
     */
    public void waive(String fineId, String reason, String actorId) {
        String id = requiredText(fineId, "Mã phiếu phạt không được để trống");
        String admin = requiredText(actorId, "Mã quản trị viên không được để trống");
        String waiverReason = requiredText(reason, "Lý do miễn phạt không được để trống");
        if (waiverReason.length() > MAX_REASON_LENGTH) {
            throw new LibraryException("Lý do miễn phạt không được vượt quá "
                    + MAX_REASON_LENGTH + " ký tự");
        }
        fineDao.inTransaction(connection -> {
            requireAdmin(connection, admin);
            requireOpenFine(connection, id);
            // The schema trigger trg_audit_fine_waive writes the single FINE_WAIVED
            // row, copying @audit_actor into audit_log.actor_id.
            AuditActor.set(connection, admin);
            try {
                fineDao.markWaived(connection, id, waiverReason, admin, clock.localDateTime());
            } finally {
                AuditActor.reset(connection);
            }
            return null;
        });
        log.info("Fine {} waived by {}: {}", id, admin, waiverReason);
    }

    /**
     * One page of fines for the librarian screen.
     *
     * @param filter filters to apply, may be {@code null}
     * @param page   1-based page number
     * @param size   requested page size
     * @return page of fines
     */
    public Page<FineSummary> page(FineFilter filter, int page, int size) {
        int pageSize = size > 0 ? size : DEFAULT_PAGE_SIZE;
        return fineDao.page(filter, Math.max(page, 1), pageSize);
    }

    /**
     * All fines of one reader, used by the self-service page.
     *
     * @param readerId reader primary key
     * @return reader fines, empty when the id is blank
     */
    public List<FineSummary> byReader(String readerId) {
        if (readerId == null || readerId.isBlank()) {
            return List.of();
        }
        return fineDao.byReader(readerId.trim());
    }

    /**
     * All fines of one loan, used to report the amount after an inspection.
     *
     * @param loanId loan primary key
     * @return loan fines, empty when the id is blank
     */
    public List<FineSummary> byLoan(String loanId) {
        if (loanId == null || loanId.isBlank()) {
            return List.of();
        }
        return fineDao.byLoan(loanId.trim());
    }

    /**
     * Reads one fine.
     *
     * @param fineId fine primary key
     * @return the fine, or empty when unknown or the id is blank
     */
    public Optional<FineSummary> find(String fineId) {
        if (fineId == null || fineId.isBlank()) {
            return Optional.empty();
        }
        return fineDao.find(fineId.trim());
    }

    private FineDao.FineRow requireOpenFine(Connection connection, String fineId)
            throws SQLException {
        FineDao.FineRow fine = fineDao.lockFine(connection, fineId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu phạt"));
        if (fine.paid()) {
            throw new LibraryException("Phiếu phạt đã được thu");
        }
        if (fine.waivedBy() != null) {
            throw new LibraryException("Phiếu phạt đã được miễn");
        }
        return fine;
    }

    private void requireAdmin(Connection connection, String actorId) throws SQLException {
        Optional<Role> role = fineDao.actorRole(connection, actorId);
        if (role.isEmpty() || role.get() != Role.ADMIN) {
            throw new LibraryException("Chỉ quản trị viên được miễn phạt");
        }
    }

    private void requireCollector(Connection connection, String actorId) throws SQLException {
        Optional<Role> role = fineDao.actorRole(connection, actorId);
        if (role.isEmpty() || (role.get() != Role.LIBRARIAN && role.get() != Role.ADMIN)) {
            throw new LibraryException("Chỉ thủ thư hoặc quản trị viên được thu phạt");
        }
    }

    private static String describe(FineDao.FineRow fine, String waiverReason) {
        StringBuilder text = new StringBuilder("paid=").append(fine.paid());
        if (fine.waivedBy() != null) {
            text.append("; waivedBy=").append(fine.waivedBy());
        }
        if (waiverReason != null) {
            text.append("; reason=").append(waiverReason);
        }
        return text.toString();
    }

    private static String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new LibraryException(message);
        }
        return value.trim();
    }
}
