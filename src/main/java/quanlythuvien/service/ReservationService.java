package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ReservationDao;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;
import quanlythuvien.service.doctype.DocumentTypes;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Reservation queue and 72-hour hold rules.
 * <p>
 * {@link #place} locks the document row before counting copies, so two readers
 * cannot both slip past the availability check. {@link #cancel} and
 * {@link #expireHolds} also take the document lock first, then the reservation
 * and copy rows, so every flow follows the same lock order. {@link #expireHolds}
 * runs the reconciliation statements with the injected {@link ClockProvider}:
 * overdue holds become {@code EXPIRED}, excess {@code RESERVED} copies are
 * released, the oldest open reservation of a document with a ready copy
 * receives a 72-hour deadline, and the following reservation takes over when
 * that deadline passes. Both passes use the same clock and are idempotent.
 * </p>
 */
public final class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

    /** Default rows per page on the librarian reservation list. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /** Hours a ready reservation is held before it expires (BR-34). */
    public static final int HOLD_HOURS = 72;

    private static final Set<String> STAFF_ROLES = Set.of("LIBRARIAN", "ADMIN");
    private static final int FIRST_PAGE = 1;
    private static final String CANCEL_FORBIDDEN =
            "Bạn không thể huỷ đặt trước của người khác";

    private final ReservationDao reservationDao;
    private final ClockProvider clock;

    /**
     * @param reservationDao queue writes and reads
     * @param clock          clock used for queue dates and hold deadlines
     */
    public ReservationService(ReservationDao reservationDao, ClockProvider clock) {
        this.reservationDao = Objects.requireNonNull(reservationDao, "reservationDao");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Places a reservation when no copy is available.
     *
     * @param readerId   reserving reader primary key
     * @param documentId document primary key
     * @throws LibraryException when copies exist, the reader is unknown or
     *                          locked, the document is unknown, or the reader
     *                          already has a pending reservation
     */
    public void place(String readerId, String documentId) {
        String reader = requiredText(readerId, "Mã độc giả không được để trống");
        String document = requiredText(documentId, "Mã tài liệu không được để trống");
        String reservationId = reservationDao.inTransaction(connection -> {
            String docType = reservationDao.lockDocument(connection, document)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy tài liệu"));
            if (!DocumentTypes.of(docType).isReservable()) {
                throw new LibraryException("Tài liệu điện tử không có bản sao để đặt trước");
            }
            boolean active = reservationDao.lockReaderActive(connection, reader)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
            if (!active) {
                throw new LibraryException("Thẻ độc giả đang bị khoá");
            }
            if (reservationDao.countAvailableCopies(connection, document) > 0) {
                throw new LibraryException("Còn bản, không cần đặt");
            }
            if (reservationDao.hasPending(connection, reader, document)) {
                throw new LibraryException("Bạn đã có đặt trước cho tài liệu này");
            }
            return reservationDao.insert(connection, reader, document, clock.localDateTime());
        });
        log.info("Reservation {} placed for reader {} on document {}",
                reservationId, reader, document);
    }

    /**
     * Cancels a pending reservation. Only the owning reader, a librarian or an
     * administrator may cancel it.
     *
     * @param reservationId reservation primary key
     * @param actorId       person performing the cancellation
     * @throws LibraryException when the reservation is missing, not pending, or
     *                          the actor may not cancel it
     */
    public void cancel(String reservationId, String actorId) {
        String id = requiredText(reservationId, "Mã đặt trước không được để trống");
        String actor = requiredText(actorId, "Mã người dùng không được để trống");
        reservationDao.inTransaction(connection -> {
            String documentId = reservationDao.documentOfReservation(connection, id)
                    .orElseThrow(() -> new LibraryException("Không tìm thấy đặt trước"));
            reservationDao.lockDocument(connection, documentId);
            ReservationDao.ReservationSnapshot snapshot =
                    reservationDao.lockById(connection, id)
                            .orElseThrow(() -> new LibraryException("Không tìm thấy đặt trước"));
            if (snapshot.status() != ReservationStatus.PENDING) {
                throw new LibraryException("Chỉ huỷ được đặt trước đang chờ");
            }
            requireCancellable(connection, snapshot, actor);
            if (reservationDao.cancel(connection, id) == 0) {
                throw new LibraryException("Không thể huỷ đặt trước");
            }
            reservationDao.releaseReservedCopies(connection, snapshot.documentId());
            return null;
        });
        log.info("Reservation {} cancelled by {}", id, actor);
    }

    /**
     * Runs the 72-hour hold reconciliation pass in Java: expires overdue holds,
     * releases reserved copies beyond the remaining pending queue and then
     * assigns the next hold deadline per document.
     *
     * @return number of holds expired
     */
    public int expireHolds() {
        int expired = reservationDao.inTransaction(connection -> {
            reservationDao.lockDocumentsForSweep(connection);
            LocalDateTime now = clock.localDateTime();
            int expiredCount = reservationDao.expireDue(connection, now);
            reservationDao.releaseExcessReservedCopies(connection);
            reservationDao.assignHolds(connection, now.plusHours(HOLD_HOURS));
            return expiredCount;
        });
        log.info("Reservation sweep expired {} hold(s)", expired);
        return expired;
    }

    /**
     * Reservations of one reader for the self-service page.
     *
     * @param readerId reader primary key, may be blank
     * @return reservations newest first
     */
    public List<ReservationSummary> byReader(String readerId) {
        if (readerId == null || readerId.isBlank()) {
            return List.of();
        }
        return reservationDao.byReader(readerId.trim());
    }

    /**
     * One page of all reservations for the librarian screen.
     *
     * @param status status filter, may be {@code null}
     * @param page   1-based page number
     * @param size   requested page size
     * @return page ordered by reservation date descending
     */
    public Page<ReservationSummary> page(ReservationStatus status, int page, int size) {
        return reservationDao.page(status, Math.max(page, FIRST_PAGE), Math.max(size, 1));
    }

    private void requireCancellable(Connection connection,
                                    ReservationDao.ReservationSnapshot snapshot, String actor)
            throws SQLException {
        if (snapshot.readerId().equals(actor)) {
            return;
        }
        Optional<String> role = reservationDao.findRole(connection, actor);
        if (role.isEmpty() || !STAFF_ROLES.contains(role.get())) {
            throw new LibraryException(CANCEL_FORBIDDEN);
        }
    }

    private static String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new LibraryException(message);
        }
        return value.trim();
    }
}
