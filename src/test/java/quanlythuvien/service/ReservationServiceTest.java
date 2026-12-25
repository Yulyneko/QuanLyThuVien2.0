package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import quanlythuvien.dao.ReservationDao;
import quanlythuvien.model.ReservationStatus;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reservation placement, cancellation and the 72-hour hold sweep.
 * <p>
 * The DAO runs a mocked transaction executor and the clock is fixed so the
 * stored timestamps are deterministic.
 * </p>
 */
@DisplayName("ReservationService - place, cancel and 72-hour holds")
class ReservationServiceTest {

    private static final String READER_ID = "PSN1";
    private static final String OTHER_READER = "PSN2";
    private static final String LIBRARIAN_ID = "LIB1";
    private static final String DOCUMENT_ID = "DOC1";
    private static final String RESERVATION_ID = "R00000001";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-06T05:00:00Z");
    private static final LocalDateTime CLOCK_NOW = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static final LocalDateTime HOLD_UNTIL = CLOCK_NOW.plusHours(72);

    private ReservationDao reservationDao;
    private Connection connection;
    private ReservationService service;

    @BeforeEach
    void setUp() throws Exception {
        reservationDao = mock(ReservationDao.class);
        connection = fakeConnection();
        service = new ReservationService(reservationDao, ClockProvider.of(Clock.fixed(NOW, ZONE)));

        when(reservationDao.inTransaction(any())).thenAnswer(invocation -> {
            ReservationDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(reservationDao.lockDocument(connection, DOCUMENT_ID)).thenReturn(Optional.of("BOOK"));
        when(reservationDao.lockReaderActive(connection, READER_ID)).thenReturn(Optional.of(Boolean.TRUE));
        when(reservationDao.countAvailableCopies(connection, DOCUMENT_ID)).thenReturn(1);
        when(reservationDao.hasPending(connection, READER_ID, DOCUMENT_ID)).thenReturn(false);
        when(reservationDao.insert(connection, READER_ID, DOCUMENT_ID, CLOCK_NOW))
                .thenReturn(RESERVATION_ID);
    }

    @Test
    @DisplayName("place with an available copy is rejected and inserts nothing")
    void place_WithAvailableCopy_ThrowsAndDoesNotInsert() throws Exception {
        assertThatThrownBy(() -> service.place(READER_ID, DOCUMENT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Còn bản, không cần đặt");

        verify(reservationDao, never()).insert(any(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("place with zero available copies inserts a PENDING row dated by the clock")
    void place_WithoutAvailableCopy_InsertsPendingRow() throws Exception {
        when(reservationDao.countAvailableCopies(connection, DOCUMENT_ID)).thenReturn(0);

        service.place(READER_ID, DOCUMENT_ID);

        verify(reservationDao).insert(connection, READER_ID, DOCUMENT_ID, CLOCK_NOW);
        verify(reservationDao, never()).assignHolds(any(), any());
    }

    @Test
    @DisplayName("place locks the document row before counting available copies")
    void place_LocksDocumentBeforeCounting() throws Exception {
        when(reservationDao.countAvailableCopies(connection, DOCUMENT_ID)).thenReturn(0);

        service.place(READER_ID, DOCUMENT_ID);

        InOrder order = inOrder(reservationDao);
        order.verify(reservationDao).lockDocument(connection, DOCUMENT_ID);
        order.verify(reservationDao).countAvailableCopies(connection, DOCUMENT_ID);
        order.verify(reservationDao).insert(connection, READER_ID, DOCUMENT_ID, CLOCK_NOW);
    }

    @Test
    @DisplayName("a duplicate PENDING reservation is rejected without a second hold")
    void place_WithDuplicatePending_Throws() throws Exception {
        when(reservationDao.countAvailableCopies(connection, DOCUMENT_ID)).thenReturn(0);
        when(reservationDao.hasPending(connection, READER_ID, DOCUMENT_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.place(READER_ID, DOCUMENT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bạn đã có đặt trước cho tài liệu này");

        verify(reservationDao, never()).insert(any(), anyString(), anyString(), any());
        verify(reservationDao, never()).assignHolds(any(), any());
    }

    @Test
    @DisplayName("an unknown document is rejected before any copy count")
    void place_WithUnknownDocument_Throws() throws Exception {
        when(reservationDao.lockDocument(connection, DOCUMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.place(READER_ID, DOCUMENT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy tài liệu");

        verify(reservationDao, never()).countAvailableCopies(any(), anyString());
    }

    @Test
    @DisplayName("an unknown reader is rejected")
    void place_WithUnknownReader_Throws() throws Exception {
        when(reservationDao.lockReaderActive(connection, READER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.place(READER_ID, DOCUMENT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy độc giả");
    }

    @Test
    @DisplayName("a locked card is rejected")
    void place_WithLockedReader_Throws() throws Exception {
        when(reservationDao.lockReaderActive(connection, READER_ID))
                .thenReturn(Optional.of(Boolean.FALSE));

        assertThatThrownBy(() -> service.place(READER_ID, DOCUMENT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Thẻ độc giả đang bị khoá");
    }

    @Test
    @DisplayName("place on an EBOOK is rejected before any insert")
    void place_WithEbook_ThrowsAndDoesNotInsert() throws Exception {
        when(reservationDao.lockDocument(connection, DOCUMENT_ID)).thenReturn(Optional.of("EBOOK"));

        assertThatThrownBy(() -> service.place(READER_ID, DOCUMENT_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Tài liệu điện tử không có bản sao để đặt trước");

        verify(reservationDao, never()).countAvailableCopies(any(), anyString());
        verify(reservationDao, never()).insert(any(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("expireHolds returns the expireDue count and expires before assigning holds")
    void expireHolds_ReturnsDueCountInSweepOrder() throws Exception {
        when(reservationDao.assignHolds(connection, HOLD_UNTIL)).thenReturn(1);
        when(reservationDao.expireDue(connection, CLOCK_NOW)).thenReturn(3);

        int expired = service.expireHolds();

        assertThat(expired).isEqualTo(3);
        InOrder order = inOrder(reservationDao);
        order.verify(reservationDao).lockDocumentsForSweep(connection);
        order.verify(reservationDao).expireDue(connection, CLOCK_NOW);
        order.verify(reservationDao).releaseExcessReservedCopies(connection);
        order.verify(reservationDao).assignHolds(connection, HOLD_UNTIL);
    }

    @Test
    @DisplayName("expireHolds assigns a 72-hour hold when a copy became available")
    void expireHolds_WithAvailableCopy_AssignsHoldUntilClockPlus72Hours() throws Exception {
        when(reservationDao.assignHolds(connection, HOLD_UNTIL)).thenReturn(1);

        service.expireHolds();

        verify(reservationDao).assignHolds(connection, HOLD_UNTIL);
        verify(reservationDao).expireDue(connection, CLOCK_NOW);
        verify(reservationDao).releaseExcessReservedCopies(connection);
    }

    @Test
    @DisplayName("the owning reader can cancel a PENDING reservation")
    void cancel_ByOwner_CancelsPendingHold() throws Exception {
        when(reservationDao.documentOfReservation(connection, RESERVATION_ID))
                .thenReturn(Optional.of(DOCUMENT_ID));
        when(reservationDao.lockById(connection, RESERVATION_ID))
                .thenReturn(Optional.of(pendingSnapshot(READER_ID)));
        when(reservationDao.cancel(connection, RESERVATION_ID)).thenReturn(1);

        service.cancel(RESERVATION_ID, READER_ID);

        InOrder order = inOrder(reservationDao);
        order.verify(reservationDao).documentOfReservation(connection, RESERVATION_ID);
        order.verify(reservationDao).lockDocument(connection, DOCUMENT_ID);
        order.verify(reservationDao).lockById(connection, RESERVATION_ID);
        order.verify(reservationDao).cancel(connection, RESERVATION_ID);
        order.verify(reservationDao).releaseReservedCopies(connection, DOCUMENT_ID);
    }

    @Test
    @DisplayName("a reader cannot cancel another reader's reservation")
    void cancel_ByAnotherReader_IsRejected() throws Exception {
        when(reservationDao.documentOfReservation(connection, RESERVATION_ID))
                .thenReturn(Optional.of(DOCUMENT_ID));
        when(reservationDao.lockById(connection, RESERVATION_ID))
                .thenReturn(Optional.of(pendingSnapshot(READER_ID)));
        when(reservationDao.findRole(connection, OTHER_READER)).thenReturn(Optional.of("READER"));

        assertThatThrownBy(() -> service.cancel(RESERVATION_ID, OTHER_READER))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bạn không thể huỷ đặt trước của người khác");

        verify(reservationDao, never()).cancel(any(), anyString());
    }

    @Test
    @DisplayName("a librarian can cancel another reader's PENDING reservation")
    void cancel_ByLibrarian_CancelsAnyPendingHold() throws Exception {
        when(reservationDao.documentOfReservation(connection, RESERVATION_ID))
                .thenReturn(Optional.of(DOCUMENT_ID));
        when(reservationDao.lockById(connection, RESERVATION_ID))
                .thenReturn(Optional.of(pendingSnapshot(READER_ID)));
        when(reservationDao.findRole(connection, LIBRARIAN_ID)).thenReturn(Optional.of("LIBRARIAN"));
        when(reservationDao.cancel(connection, RESERVATION_ID)).thenReturn(1);

        service.cancel(RESERVATION_ID, LIBRARIAN_ID);

        verify(reservationDao).cancel(connection, RESERVATION_ID);
    }

    @Test
    @DisplayName("only a PENDING reservation can be cancelled")
    void cancel_NonPending_IsRejected() throws Exception {
        when(reservationDao.documentOfReservation(connection, RESERVATION_ID))
                .thenReturn(Optional.of(DOCUMENT_ID));
        when(reservationDao.lockById(connection, RESERVATION_ID))
                .thenReturn(Optional.of(new ReservationDao.ReservationSnapshot(
                        RESERVATION_ID, READER_ID, DOCUMENT_ID, ReservationStatus.EXPIRED)));

        assertThatThrownBy(() -> service.cancel(RESERVATION_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chỉ huỷ được đặt trước đang chờ");

        verify(reservationDao, never()).cancel(any(), anyString());
    }

    @Test
    @DisplayName("cancelling an unknown reservation is rejected")
    void cancel_WithUnknownReservation_Throws() throws Exception {
        when(reservationDao.documentOfReservation(connection, RESERVATION_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cancel(RESERVATION_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy đặt trước");
        verify(reservationDao, never()).lockDocument(any(), anyString());
        verify(reservationDao, never()).lockById(any(), anyString());
    }

    @Test
    @DisplayName("a blank document id is rejected before the transaction")
    void place_WithBlankDocument_Throws() throws Exception {
        assertThatThrownBy(() -> service.place(READER_ID, " "))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã tài liệu không được để trống");

        verify(reservationDao, never()).inTransaction(any());
    }

    private static ReservationDao.ReservationSnapshot pendingSnapshot(String readerId) {
        return new ReservationDao.ReservationSnapshot(
                RESERVATION_ID, readerId, DOCUMENT_ID, ReservationStatus.PENDING);
    }

    private static Connection fakeConnection() {
        return (Connection) Proxy.newProxyInstance(
                ReservationServiceTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, arguments) -> {
                    if ("toString".equals(method.getName())) {
                        return "FakeConnection";
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == arguments[0];
                    }
                    return null;
                });
    }
}
