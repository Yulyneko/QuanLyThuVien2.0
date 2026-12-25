package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.DeskDao;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.DeskReservation;
import quanlythuvien.model.DeskView;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Notification;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Service desk workflows driven by the reader's persistent 8-character code.
 * <p>
 * One lookup shows the reader account, pending reservations with handover
 * readiness and active loans. Handover creates a loan for every ticked
 * reservation in one transaction; receiving a return checks the copy's
 * condition and assesses fines in the same transaction.
 * </p>
 */
public class DeskService {

    private static final Logger log = LoggerFactory.getLogger(DeskService.class);

    private final ReaderCodeService readerCodes;
    private final ReaderService readerService;
    private final DeskDao loanDao;
    private final ClockProvider clock;
    private final FineService fineService;
    private final NotificationCenter notifications;

    /**
     * Creates the desk service.
     *
     * @param readerCodes   persistent reader code lookup
     * @param readerService profile and quota lookups
     * @param loanDao       loan reads and writes
     * @param clock         clock used for dates and hold expiry
     * @param fineService   fine assessment when a copy comes back
     * @param notifications center that receives checkout events
     */
    public DeskService(ReaderCodeService readerCodes, ReaderService readerService,
                       DeskDao loanDao, ClockProvider clock, FineService fineService,
                       NotificationCenter notifications) {
        this.readerCodes = Objects.requireNonNull(readerCodes, "readerCodes");
        this.readerService = Objects.requireNonNull(readerService, "readerService");
        this.loanDao = Objects.requireNonNull(loanDao, "loanDao");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.fineService = Objects.requireNonNull(fineService, "fineService");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
    }

    /**
     * Builds the service desk view for a reader code.
     *
     * @param rawCode code typed by the librarian
     * @return reader account and desk lists
     * @throws LibraryException when the code matches no reader
     */
    public DeskView deskLookup(String rawCode) {
        String readerId = requireReaderByCode(rawCode);
        ReaderProfile profile = readerService.profile(readerId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
        LocalDateTime now = clock.localDateTime();
        List<ReservationSummary> pending = loanDao.pendingReservations(readerId);
        List<DeskReservation> reservations = pending.isEmpty() ? List.of() : run(connection -> {
            List<DeskReservation> rows = new ArrayList<>();
            for (ReservationSummary summary : pending) {
                boolean hasHold = summary.holdExpiresAt() != null
                        && summary.holdExpiresAt().isAfter(now);
                boolean expired = summary.holdExpiresAt() != null
                        && !summary.holdExpiresAt().isAfter(now);
                boolean ready = !expired && loanDao
                        .findCopyForHandover(connection, summary.documentId(), hasHold)
                        .isPresent();
                String label;
                if (expired) {
                    label = "Hết hạn giữ";
                } else if (ready) {
                    label = "Sẵn sàng giao";
                } else {
                    label = "Chưa có bản sao";
                }
                rows.add(new DeskReservation(summary.reservationId(), summary.documentId(),
                        summary.documentTitle(), summary.reservationDate(),
                        summary.holdExpiresAt(), ready, label));
            }
            return rows;
        });
        String blockReason = readerService.borrowBlockReason(profile).orElse(null);
        return new DeskView(profile, readerService.currentLoans(readerId),
                readerService.remainingQuota(readerId), reservations,
                loanDao.activeByReader(readerId), blockReason);
    }

    /**
     * Hands the ticked reserved copies to the reader in one transaction.
     * <p>
     * Every reservation must belong to the reader's code and still be pending
     * with a live hold, or wait in the queue while a free copy exists. If any
     * line fails the whole handover rolls back and no loan is created. The
     * touched document rows are locked first in id order, then the reader,
     * reservation and copy rows.
     * </p>
     *
     * @param rawCode        code typed by the librarian
     * @param reservationIds ticked pending reservations
     * @param actorId        librarian performing the handover
     * @return ids of the created loans
     * @throws LibraryException when validation fails or a trigger rejects a loan
     */
    public List<String> handoverReserved(String rawCode, List<String> reservationIds,
                                         String actorId) {
        String readerId = requireReaderByCode(rawCode);
        String actor = requiredText(actorId, "Mã thủ thư không được để trống");
        List<String> ids = reservationIds == null ? List.of() : reservationIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .map(String::trim)
                .distinct()
                .sorted()
                .toList();
        if (ids.isEmpty()) {
            throw new LibraryException("Chưa chọn sách nào để giao");
        }
        LocalDateTime now = clock.localDateTime();
        LocalDate today = clock.today();
        List<String> loanIds = run(connection -> {
            Set<String> documents = new TreeSet<>();
            for (String reservationId : ids) {
                documents.add(loanDao.documentOfReservation(connection, reservationId)
                        .orElseThrow(() -> new LibraryException(
                                "Không tìm thấy đặt trước " + reservationId)));
            }
            for (String documentId : documents) {
                loanDao.lockDocument(connection, documentId);
            }
            loanDao.lockReader(connection, readerId)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            ReaderProfile profile = readerService.profile(connection, readerId)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            Optional<String> blocked = readerService.borrowBlockReason(connection, profile);
            if (blocked.isPresent()) {
                throw new LibraryException(blocked.get());
            }
            List<String> created = new ArrayList<>();
            for (String reservationId : ids) {
                created.add(handOver(connection, readerId, reservationId, now, today));
            }
            return created;
        });
        log.info("Desk handover for reader {} by {}: loans {}", readerId, actor, loanIds);
        for (String loanId : loanIds) {
            notifications.publish(new Notification("CHECKOUT", readerId,
                    "Phiếu mượn " + loanId + " đã tạo cho độc giả " + readerId,
                    clock.localDateTime()));
        }
        return loanIds;
    }

    /**
     * Lends an available copy at the desk after checking the reader's code.
     * <p>
     * The document row is locked first (same order as reservation placement)
     * so the availability check serializes with concurrent returns and desk
     * loans, then the reader row and the copy. Only an {@code AVAILABLE} copy
     * can be lent this way, and only while an available copy is not owed to a
     * pending hold; a copy held for a reservation is handed over through
     * {@link #handoverReserved}.
     * </p>
     *
     * @param rawCode reader code typed at the desk
     * @param copyId  copy primary key (for example {@code CP001})
     * @param actorId librarian performing the checkout
     * @return the new loan id
     * @throws LibraryException when the code, card, quota or copy state is
     *                          rejected; nothing is inserted in that case
     */
    public String borrowAtDesk(String rawCode, String copyId, String actorId) {
        String readerId = requireReaderByCode(rawCode);
        String copy = requiredText(copyId, "Mã bản sao không được để trống");
        String actor = requiredText(actorId, "Mã thủ thư không được để trống");
        String loanId = run(connection -> {
            String documentId = loanDao.documentOfCopy(connection, copy)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
            loanDao.lockDocument(connection, documentId);
            loanDao.lockReader(connection, readerId)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            ReaderProfile profile = readerService.profile(connection, readerId)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            Optional<String> blocked = readerService.borrowBlockReason(connection, profile);
            if (blocked.isPresent()) {
                throw new LibraryException(blocked.get());
            }
            LoanDao.CopySnapshot snapshot = loanDao.lockCopy(connection, copy)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
            requireBorrowableCopy(snapshot.status(), false);
            LoanRules.requireWalkInAvailable(loanDao, connection, documentId);
            LocalDate today = clock.today();
            return loanDao.insert(connection, readerId, snapshot.copyId(), today,
                    today.plusDays(loanTerm(snapshot)));
        });
        log.info("Desk loan {} for reader {} by {}", loanId, readerId, actor);
        notifications.publish(new Notification("CHECKOUT", readerId,
                "Phiếu mượn " + loanId + " đã tạo cho độc giả " + readerId,
                clock.localDateTime()));
        return loanId;
    }

    /**
     * Receives a borrowed copy back at the desk and checks its condition in
     * the same transaction. A loan already waiting for inspection skips the
     * return request step.
     *
     * @param rawCode     reader code typed at the desk
     * @param loanId      loan primary key
     * @param damageLevel condition found by the librarian, {@code null} when intact
     * @param actorId     librarian receiving the copy
     * @return fines assessed for this loan
     * @throws LibraryException when the code, ownership or loan state is rejected
     */
    public List<FineSummary> returnAtDesk(String rawCode, String loanId, DamageLevel damageLevel,
                                          String actorId) {
        String readerId = requireReaderByCode(rawCode);
        String id = requiredText(loanId, "Mã phiếu mượn không được để trống");
        String inspector = requiredText(actorId, "Mã thủ thư không được để trống");
        LoanSummary summary = loanDao.find(id)
                .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
        if (!readerId.equals(summary.readerId())) {
            throw new LibraryException("Phiếu mượn không thuộc độc giả này");
        }
        run(connection -> {
            LoanDao.LoanSnapshot loan = loanDao.lockLoan(connection, id)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy phiếu mượn"));
            String documentId = loanDao.documentOfCopy(connection, loan.copyId())
                    .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
            loanDao.lockDocument(connection, documentId);
            LocalDate returnDate;
            if (loan.status() == LoanStatus.PENDING_INSPECTION) {
                returnDate = LoanRules.effectiveReturnDate(loan.returnRequestedAt(),
                        clock.localDateTime());
            } else {
                LoanRules.requireTransition(loan.status(), LoanStatus.PENDING_INSPECTION);
                LocalDateTime now = clock.localDateTime();
                loanDao.markPendingInspection(connection, id, now);
                returnDate = now.toLocalDate();
            }
            closePendingInspection(connection, loan, id, damageLevel, inspector, returnDate);
            return null;
        });
        log.info("Loan {} received at desk from reader {} by {} (condition={})",
                id, readerId, inspector, damageLevel);
        notifications.publish(new Notification("RETURN_INSPECTED", Notification.ADMINS,
                "Thủ thư " + inspector + " đã nhận trả phiếu mượn " + id
                        + " của độc giả " + readerId, clock.localDateTime()));
        return fineService.byLoan(id);
    }

    private String handOver(Connection connection, String readerId, String reservationId,
                            LocalDateTime now, LocalDate today) throws SQLException {
        DeskDao.ReservedReservation reservation = loanDao.lockReservation(connection, reservationId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy đặt trước " + reservationId));
        if (!readerId.equals(reservation.readerId())) {
            throw new LibraryException("Đặt trước không thuộc độc giả này");
        }
        if (reservation.status() != ReservationStatus.PENDING) {
            throw new LibraryException("Đặt trước không còn ở trạng thái chờ giao");
        }
        String earliest = loanDao.earliestPendingReservation(connection, reservation.documentId())
                .orElseThrow(() -> new LibraryException("Không tìm thấy đặt trước đang chờ giao"));
        if (!reservationId.equals(earliest)) {
            throw new LibraryException("Phải giao cho đặt trước sớm nhất trong hàng đợi trước");
        }
        boolean hasHold = reservation.holdExpiresAt() != null
                && reservation.holdExpiresAt().isAfter(now);
        if (reservation.holdExpiresAt() != null && !hasHold) {
            throw new LibraryException("Đặt trước đã hết hạn giữ, không thể giao");
        }
        String copyId = loanDao.findCopyForHandover(connection, reservation.documentId(), hasHold)
                .orElseThrow(() -> new LibraryException("Chưa có bản sao sẵn sàng để giao"));
        LoanDao.CopySnapshot copy = loanDao.lockCopy(connection, copyId)
                .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
        requireBorrowableCopy(copy.status(), hasHold);
        if (copy.status() == CopyStatus.RESERVED) {
            loanDao.promoteToAvailable(connection, copy.copyId());
        }
        String loanId = loanDao.insert(connection, readerId, copy.copyId(), today,
                today.plusDays(loanTerm(copy)));
        loanDao.fulfillReservation(connection, reservationId);
        loanDao.releaseReservedCopies(connection, reservation.documentId());
        return loanId;
    }

    private void closePendingInspection(Connection connection, LoanDao.LoanSnapshot loan,
                                        String loanId, DamageLevel damageLevel, String inspector,
                                        LocalDate returnDate) throws SQLException {
        CopyStatus target = LoanRules.inspectedCopyStatus(loanDao, connection,
                loan.copyId(), damageLevel);
        LoanRules.requireCopyTransition(target);
        loanDao.completeInspection(connection, new LoanDao.Inspection(loanId, loan.copyId(),
                target, inspector, returnDate, clock.localDateTime()));
        fineService.assess(connection, loanId, returnDate, damageLevel);
    }

    private String requireReaderByCode(String rawCode) {
        return readerCodes.resolve(rawCode)
                .orElseThrow(() -> new LibraryException("Mã độc giả không hợp lệ"));
    }

    private <T> T run(LoanDao.Work<T> work) {
        try {
            return loanDao.inTransaction(work);
        } catch (DataAccessException e) {
            throw SqlFailureTranslator.loanFailure(e).orElseThrow(() -> e);
        }
    }

    private static int loanTerm(LoanDao.CopySnapshot snapshot) {
        if (snapshot.loanDays() <= 0) {
            throw new LibraryException("Chính sách mượn của tài liệu không hợp lệ");
        }
        return snapshot.loanDays();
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

    private static String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new LibraryException(message);
        }
        return value.trim();
    }
}
