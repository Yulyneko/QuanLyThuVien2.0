package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import quanlythuvien.dao.DeskDao;
import quanlythuvien.dao.FineDao;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderCodeDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.DeskView;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.LoanSummary;
import quanlythuvien.model.Notification;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.model.ReservationStatus;
import quanlythuvien.model.ReservationSummary;
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("DeskService - code lookup, reserved handover and desk return")
class DeskServiceTest {

    private static final String READER_ID = "P001";
    private static final String OTHER_READER = "P999";
    private static final String CODE = "ABCD2345";
    private static final String UNKNOWN_CODE = "ZZZZ9999";
    private static final String DOCUMENT_ID = "DOC1";
    private static final String SECOND_DOCUMENT = "DOC2";
    private static final String COPY_ID = "CP1";
    private static final String SECOND_COPY = "CP2";
    private static final String RESERVATION_ID = "R00000001";
    private static final String SECOND_RESERVATION = "R00000002";
    private static final String LOAN_ID = "L00000001";
    private static final String SECOND_LOAN = "L00000002";
    private static final String ACTOR = "LIB1";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-17T05:00:00Z");
    private static final LocalDateTime CLOCK_NOW = LocalDateTime.of(2026, 12, 17, 12, 0);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);
    private static final int LOAN_DAYS = 14;

    private FakeReaderCodeDao codeDao;
    private ReaderCodeService readerCodes;
    private PersonDao personDao;
    private ReaderDao readerDao;
    private ReaderService readerService;
    private DeskDao loanDao;
    private Connection connection;
    private FakeFineService fineService;
    private List<Notification> notifications;
    private DeskService service;

    @BeforeEach
    void setUp() throws Exception {
        ClockProvider clock = ClockProvider.of(Clock.fixed(NOW, ZONE));
        codeDao = new FakeReaderCodeDao();
        codeDao.codes.put(READER_ID, CODE);
        readerCodes = new ReaderCodeService(codeDao, clock);
        personDao = mock(PersonDao.class);
        readerDao = mock(ReaderDao.class);
        readerService = new ReaderService(personDao, readerDao, clock);
        loanDao = mock(DeskDao.class);
        connection = fakeConnection();
        fineService = new FakeFineService(clock);
        notifications = new ArrayList<>();

        NotificationCenter center = NotificationCenter.create();
        center.subscribe(notifications::add);
        service = new DeskService(readerCodes, readerService, loanDao, clock,
                fineService, center);

        when(loanDao.inTransaction(any())).thenAnswer(invocation -> {
            LoanDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(personDao.find(READER_ID)).thenReturn(Optional.of(studentProfile(true)));
        when(personDao.find(OTHER_READER)).thenReturn(Optional.of(profileOf(OTHER_READER, true)));
        when(personDao.find(connection, READER_ID)).thenReturn(Optional.of(studentProfile(true)));
        when(personDao.find(connection, OTHER_READER))
                .thenReturn(Optional.of(profileOf(OTHER_READER, true)));
        when(readerDao.activeLoanCount(READER_ID)).thenReturn(0);
        when(readerDao.activeLoanCount(connection, READER_ID)).thenReturn(0);
        when(loanDao.pendingReservations(READER_ID)).thenReturn(List.of());
        when(loanDao.activeByReader(READER_ID)).thenReturn(List.of());
        when(loanDao.lockReader(connection, READER_ID)).thenReturn(Optional.of(READER_ID));
        when(loanDao.findCopyForHandover(connection, DOCUMENT_ID, true))
                .thenReturn(Optional.of(COPY_ID));
        when(loanDao.findCopyForHandover(connection, DOCUMENT_ID, false))
                .thenReturn(Optional.of(COPY_ID));
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.RESERVED, LOAN_DAYS, 2)));
        when(loanDao.insert(connection, READER_ID, COPY_ID, TODAY, TODAY.plusDays(LOAN_DAYS)))
                .thenReturn(LOAN_ID);
        when(loanDao.documentOfReservation(connection, RESERVATION_ID))
                .thenReturn(Optional.of(DOCUMENT_ID));
        when(loanDao.lockReservation(connection, RESERVATION_ID)).thenReturn(Optional.of(
                new DeskDao.ReservedReservation(RESERVATION_ID, READER_ID, DOCUMENT_ID,
                        ReservationStatus.PENDING, CLOCK_NOW.plusHours(24))));
        when(loanDao.earliestPendingReservation(connection, DOCUMENT_ID))
                .thenReturn(Optional.of(RESERVATION_ID));
        when(loanDao.earliestPendingReservation(connection, SECOND_DOCUMENT))
                .thenReturn(Optional.of(SECOND_RESERVATION));
        when(loanDao.find(LOAN_ID)).thenReturn(Optional.of(loanSummary(READER_ID,
                LoanStatus.BORROWED)));
        when(loanDao.lockLoan(connection, LOAN_ID)).thenReturn(Optional.of(
                new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID, LoanStatus.BORROWED, null)));
        when(loanDao.documentOfCopy(connection, COPY_ID)).thenReturn(Optional.of(DOCUMENT_ID));
        when(loanDao.lockDocument(connection, DOCUMENT_ID)).thenReturn(Optional.of("BOOK"));
        when(loanDao.countAvailableCopies(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(0L);
        when(loanDao.countReservedCopies(connection, DOCUMENT_ID)).thenReturn(0L);
    }

    @Test
    @DisplayName("lookup with an unknown code is rejected")
    void deskLookup_UnknownCode_IsRejected() throws Exception {
        assertThatThrownBy(() -> service.deskLookup(UNKNOWN_CODE))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã độc giả không hợp lệ");
    }

    @Test
    @DisplayName("lookup shows profile, quota, ready reservations and active loans")
    void deskLookup_ShowsReaderAccount() throws Exception {
        when(readerDao.activeLoanCount(READER_ID)).thenReturn(1);
        when(loanDao.pendingReservations(READER_ID)).thenReturn(List.of(pending(null)));
        when(loanDao.activeByReader(READER_ID)).thenReturn(List.of(
                loanSummary(READER_ID, LoanStatus.BORROWED)));

        DeskView view = service.deskLookup(" abcd2345 ");

        assertThat(view.getProfile().getFullName()).isEqualTo("Nguyen Van A");
        assertThat(view.getCurrentLoans()).isEqualTo(1);
        assertThat(view.getRemainingQuota()).isEqualTo(2);
        assertThat(view.getBlockReason()).isNull();
        assertThat(view.isBlocked()).isFalse();
        assertThat(view.getActiveLoans()).hasSize(1);
        assertThat(view.getReservations()).singleElement().satisfies(reservation -> {
            assertThat(reservation.isReady()).isTrue();
            assertThat(reservation.getStateLabel()).isEqualTo("Sẵn sàng giao");
        });
        assertThat(view.isHasReadyReservation()).isTrue();
    }

    @Test
    @DisplayName("lookup checks every pending reservation inside one transaction")
    void deskLookup_MultipleReservations_UsesOneTransaction() throws Exception {
        when(loanDao.pendingReservations(READER_ID))
                .thenReturn(List.of(pending(null), pending(null)));

        DeskView view = service.deskLookup(CODE);

        assertThat(view.getReservations()).hasSize(2);
        verify(loanDao).inTransaction(any());
        verify(loanDao, org.mockito.Mockito.times(2))
                .findCopyForHandover(connection, DOCUMENT_ID, false);
    }

    @Test
    @DisplayName("a reservation without a copy yet is shown as not ready")
    void deskLookup_NoCopyYet_IsNotReady() throws Exception {
        when(loanDao.pendingReservations(READER_ID)).thenReturn(List.of(pending(null)));
        when(loanDao.findCopyForHandover(connection, DOCUMENT_ID, false))
                .thenReturn(Optional.empty());

        DeskView view = service.deskLookup(CODE);

        assertThat(view.getReservations()).singleElement().satisfies(reservation -> {
            assertThat(reservation.isReady()).isFalse();
            assertThat(reservation.getStateLabel()).isEqualTo("Chưa có bản sao");
        });
        assertThat(view.isHasReadyReservation()).isFalse();
    }

    @Test
    @DisplayName("an expired hold is never ready and never fetches a copy")
    void deskLookup_ExpiredHold_IsNotReady() throws Exception {
        when(loanDao.pendingReservations(READER_ID))
                .thenReturn(List.of(pending(CLOCK_NOW.minusMinutes(1))));

        DeskView view = service.deskLookup(CODE);

        assertThat(view.getReservations()).singleElement().satisfies(reservation -> {
            assertThat(reservation.isReady()).isFalse();
            assertThat(reservation.getStateLabel()).isEqualTo("Hết hạn giữ");
        });
        verify(loanDao, never()).findCopyForHandover(any(), anyString(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("a locked card reports the borrow block reason")
    void deskLookup_LockedCard_ReportsBlockReason() throws Exception {
        when(personDao.find(READER_ID)).thenReturn(Optional.of(studentProfile(false)));

        DeskView view = service.deskLookup(CODE);

        assertThat(view.isBlocked()).isTrue();
        assertThat(view.getBlockReason()).isNotBlank();
    }

    @Test
    @DisplayName("handover without a ticked reservation is rejected")
    void handoverReserved_NoSelection_IsRejected() throws Exception {
        assertThatThrownBy(() -> service.handoverReserved(CODE, List.of(), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chưa chọn sách nào để giao");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("handover with an unknown code is rejected")
    void handoverReserved_UnknownCode_IsRejected() throws Exception {
        assertThatThrownBy(() -> service.handoverReserved(UNKNOWN_CODE,
                List.of(RESERVATION_ID), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã độc giả không hợp lệ");
    }

    @Test
    @DisplayName("handover promotes the held copy, creates the loan and fulfils the reservation")
    void handoverReserved_WithHeldCopy_CreatesLoan() throws Exception {
        List<String> loans = service.handoverReserved(CODE, List.of(RESERVATION_ID), ACTOR);

        assertThat(loans).containsExactly(LOAN_ID);
        InOrder order = inOrder(loanDao);
        order.verify(loanDao).documentOfReservation(connection, RESERVATION_ID);
        order.verify(loanDao).lockDocument(connection, DOCUMENT_ID);
        order.verify(loanDao).lockReader(connection, READER_ID);
        order.verify(loanDao).lockReservation(connection, RESERVATION_ID);
        order.verify(loanDao).findCopyForHandover(connection, DOCUMENT_ID, true);
        order.verify(loanDao).lockCopy(connection, COPY_ID);
        order.verify(loanDao).promoteToAvailable(connection, COPY_ID);
        order.verify(loanDao).insert(connection, READER_ID, COPY_ID, TODAY,
                TODAY.plusDays(LOAN_DAYS));
        order.verify(loanDao).fulfillReservation(connection, RESERVATION_ID);
        assertThat(notifications).hasSize(1);
        assertThat(notifications.get(0).eventType()).isEqualTo("CHECKOUT");
        assertThat(notifications.get(0).targetPersonId()).isEqualTo(READER_ID);
        assertThat(notifications.get(0).message()).contains(LOAN_ID);
    }

    @Test
    @DisplayName("two ticked reservations are handed over in one transaction")
    void handoverReserved_TwoReservations_UsesOneTransaction() throws Exception {
        when(loanDao.documentOfReservation(connection, SECOND_RESERVATION))
                .thenReturn(Optional.of(SECOND_DOCUMENT));
        when(loanDao.lockDocument(connection, SECOND_DOCUMENT)).thenReturn(Optional.of("BOOK"));
        when(loanDao.lockReservation(connection, SECOND_RESERVATION)).thenReturn(Optional.of(
                new DeskDao.ReservedReservation(SECOND_RESERVATION, READER_ID, SECOND_DOCUMENT,
                        ReservationStatus.PENDING, null)));
        when(loanDao.findCopyForHandover(connection, SECOND_DOCUMENT, false))
                .thenReturn(Optional.of(SECOND_COPY));
        when(loanDao.lockCopy(connection, SECOND_COPY)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(SECOND_COPY, SECOND_DOCUMENT, CopyStatus.AVAILABLE,
                        LOAN_DAYS, 2)));
        when(loanDao.insert(connection, READER_ID, SECOND_COPY, TODAY, TODAY.plusDays(LOAN_DAYS)))
                .thenReturn(SECOND_LOAN);

        List<String> loans = service.handoverReserved(CODE,
                List.of(SECOND_RESERVATION, RESERVATION_ID), ACTOR);

        assertThat(loans).containsExactly(LOAN_ID, SECOND_LOAN);
        verify(loanDao).fulfillReservation(connection, RESERVATION_ID);
        verify(loanDao).fulfillReservation(connection, SECOND_RESERVATION);
        verify(loanDao).inTransaction(any());
    }

    @Test
    @DisplayName("a reservation waiting in the queue only takes a free copy")
    void handoverReserved_QueueReservation_TakesAvailableCopy() throws Exception {
        when(loanDao.lockReservation(connection, RESERVATION_ID)).thenReturn(Optional.of(
                new DeskDao.ReservedReservation(RESERVATION_ID, READER_ID, DOCUMENT_ID,
                        ReservationStatus.PENDING, null)));
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.AVAILABLE,
                        LOAN_DAYS, 2)));

        List<String> loans = service.handoverReserved(CODE, List.of(RESERVATION_ID), ACTOR);

        assertThat(loans).containsExactly(LOAN_ID);
        verify(loanDao).findCopyForHandover(connection, DOCUMENT_ID, false);
        verify(loanDao, never()).promoteToAvailable(any(), anyString());
    }

    @Test
    @DisplayName("a later reservation in the queue cannot jump ahead of the earliest one")
    void handoverReserved_LaterReservation_IsRejected() throws Exception {
        when(loanDao.documentOfReservation(connection, SECOND_RESERVATION))
                .thenReturn(Optional.of(DOCUMENT_ID));
        when(loanDao.lockReservation(connection, SECOND_RESERVATION)).thenReturn(Optional.of(
                new DeskDao.ReservedReservation(SECOND_RESERVATION, READER_ID, DOCUMENT_ID,
                        ReservationStatus.PENDING, CLOCK_NOW.plusHours(24))));

        assertThatThrownBy(() -> service.handoverReserved(CODE, List.of(SECOND_RESERVATION), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phải giao cho đặt trước sớm nhất trong hàng đợi trước");
        verify(loanDao, never()).findCopyForHandover(any(), anyString(), org.mockito.ArgumentMatchers.anyBoolean());
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a reservation of another reader is rejected")
    void handoverReserved_OtherReadersReservation_IsRejected() throws Exception {
        when(loanDao.lockReservation(connection, RESERVATION_ID)).thenReturn(Optional.of(
                new DeskDao.ReservedReservation(RESERVATION_ID, OTHER_READER, DOCUMENT_ID,
                        ReservationStatus.PENDING, CLOCK_NOW.plusHours(24))));

        assertThatThrownBy(() -> service.handoverReserved(CODE, List.of(RESERVATION_ID), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Đặt trước không thuộc độc giả này");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("an expired hold cannot be handed over")
    void handoverReserved_ExpiredHold_IsRejected() throws Exception {
        when(loanDao.lockReservation(connection, RESERVATION_ID)).thenReturn(Optional.of(
                new DeskDao.ReservedReservation(RESERVATION_ID, READER_ID, DOCUMENT_ID,
                        ReservationStatus.PENDING, CLOCK_NOW.minusMinutes(1))));

        assertThatThrownBy(() -> service.handoverReserved(CODE, List.of(RESERVATION_ID), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Đặt trước đã hết hạn giữ, không thể giao");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a reservation with no copy available cannot be handed over")
    void handoverReserved_NoCopy_IsRejected() throws Exception {
        when(loanDao.findCopyForHandover(connection, DOCUMENT_ID, true)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.handoverReserved(CODE, List.of(RESERVATION_ID), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chưa có bản sao sẵn sàng để giao");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a queue reservation is refused when only a held copy exists")
    void handoverReserved_QueueReservation_RefusesHeldCopy() throws Exception {
        when(loanDao.lockReservation(connection, RESERVATION_ID)).thenReturn(Optional.of(
                new DeskDao.ReservedReservation(RESERVATION_ID, READER_ID, DOCUMENT_ID,
                        ReservationStatus.PENDING, null)));
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.RESERVED, LOAN_DAYS, 2)));

        assertThatThrownBy(() -> service.handoverReserved(CODE, List.of(RESERVATION_ID), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bản sao đang được đặt trước cho độc giả khác");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("an exhausted quota blocks the handover")
    void handoverReserved_ExhaustedQuota_IsRejected() throws Exception {
        when(readerDao.activeLoanCount(connection, READER_ID)).thenReturn(3);

        assertThatThrownBy(() -> service.handoverReserved(CODE, List.of(RESERVATION_ID), ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Độc giả đã hết hạn mức mượn");
        verify(loanDao, never()).lockReservation(any(), anyString());
    }

    @Test
    @DisplayName("receiving an intact return closes the loan at the desk")
    void returnAtDesk_IntactCopy_ClosesLoan() throws Exception {
        List<FineSummary> fines = service.returnAtDesk(CODE, LOAN_ID, null, ACTOR);

        assertThat(fines).isEmpty();
        verify(loanDao).markPendingInspection(connection, LOAN_ID, CLOCK_NOW);
        ArgumentCaptor<LoanDao.Inspection> captor =
                ArgumentCaptor.forClass(LoanDao.Inspection.class);
        verify(loanDao).completeInspection(eq(connection), captor.capture());
        assertThat(captor.getValue().copyStatus()).isEqualTo(CopyStatus.AVAILABLE);
        assertThat(captor.getValue().returnDate()).isEqualTo(TODAY);
        assertThat(captor.getValue().inspectorId()).isEqualTo(ACTOR);
        assertThat(fineService.assessments()).containsExactly((DamageLevel) null);
        assertThat(fineService.returnDates()).containsExactly(TODAY);
        assertThat(notifications).hasSize(1);
        assertThat(notifications.get(0).eventType()).isEqualTo("RETURN_INSPECTED");
        assertThat(notifications.get(0).targetPersonId()).isEqualTo(Notification.ADMINS);
        assertThat(notifications.get(0).message()).contains(LOAN_ID, ACTOR, READER_ID);
    }

    @Test
    @DisplayName("a damaged return records DAMAGED and assesses the given condition")
    void returnAtDesk_DamagedCopy_AssessesFine() throws Exception {
        service.returnAtDesk(CODE, LOAN_ID, DamageLevel.HEAVY, ACTOR);

        ArgumentCaptor<LoanDao.Inspection> captor =
                ArgumentCaptor.forClass(LoanDao.Inspection.class);
        verify(loanDao).completeInspection(eq(connection), captor.capture());
        assertThat(captor.getValue().copyStatus()).isEqualTo(CopyStatus.DAMAGED);
        assertThat(fineService.assessments()).containsExactly(DamageLevel.HEAVY);
    }

    @Test
    @DisplayName("a lost return records LOST on the copy")
    void returnAtDesk_LostCopy_RecordsLost() throws Exception {
        service.returnAtDesk(CODE, LOAN_ID, DamageLevel.LOST, ACTOR);

        ArgumentCaptor<LoanDao.Inspection> captor =
                ArgumentCaptor.forClass(LoanDao.Inspection.class);
        verify(loanDao).completeInspection(eq(connection), captor.capture());
        assertThat(captor.getValue().copyStatus()).isEqualTo(CopyStatus.LOST);
        assertThat(fineService.assessments()).containsExactly(DamageLevel.LOST);
    }

    @Test
    @DisplayName("an intact return with a pending reservation reserves the copy")
    void returnAtDesk_IntactWithPendingReservation_ReservesCopy() throws Exception {
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countReservedCopies(connection, DOCUMENT_ID)).thenReturn(0L);

        service.returnAtDesk(CODE, LOAN_ID, null, ACTOR);

        ArgumentCaptor<LoanDao.Inspection> captor =
                ArgumentCaptor.forClass(LoanDao.Inspection.class);
        verify(loanDao).completeInspection(eq(connection), captor.capture());
        assertThat(captor.getValue().copyStatus()).isEqualTo(CopyStatus.RESERVED);
    }

    @Test
    @DisplayName("an intact return frees the copy when the waiter already has a reserved copy")
    void returnAtDesk_IntactWithEnoughReservedCopies_ReleasesCopy() throws Exception {
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countReservedCopies(connection, DOCUMENT_ID)).thenReturn(1L);

        service.returnAtDesk(CODE, LOAN_ID, null, ACTOR);

        ArgumentCaptor<LoanDao.Inspection> captor =
                ArgumentCaptor.forClass(LoanDao.Inspection.class);
        verify(loanDao).completeInspection(eq(connection), captor.capture());
        assertThat(captor.getValue().copyStatus()).isEqualTo(CopyStatus.AVAILABLE);
    }

    @Test
    @DisplayName("a loan already pending inspection skips the return request step")
    void returnAtDesk_PendingInspection_SkipsMarkPending() throws Exception {
        LocalDateTime requested = CLOCK_NOW.minusDays(1);
        when(loanDao.find(LOAN_ID)).thenReturn(Optional.of(loanSummary(READER_ID,
                LoanStatus.PENDING_INSPECTION)));
        when(loanDao.lockLoan(connection, LOAN_ID)).thenReturn(Optional.of(
                new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID, LoanStatus.PENDING_INSPECTION,
                        requested)));

        service.returnAtDesk(CODE, LOAN_ID, null, ACTOR);

        verify(loanDao, never()).markPendingInspection(any(), anyString(), any());
        assertThat(fineService.returnDates()).containsExactly(requested.toLocalDate());
    }

    @Test
    @DisplayName("a return requested more than 48h ago is fined up to the receipt date")
    void returnAtDesk_PendingInspectionOver48h_UsesToday() throws Exception {
        LocalDateTime requested = CLOCK_NOW.minusHours(50);
        when(loanDao.find(LOAN_ID)).thenReturn(Optional.of(loanSummary(READER_ID,
                LoanStatus.PENDING_INSPECTION)));
        when(loanDao.lockLoan(connection, LOAN_ID)).thenReturn(Optional.of(
                new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID, LoanStatus.PENDING_INSPECTION,
                        requested)));

        service.returnAtDesk(CODE, LOAN_ID, null, ACTOR);

        verify(loanDao, never()).markPendingInspection(any(), anyString(), any());
        assertThat(fineService.returnDates()).containsExactly(TODAY);
    }

    @Test
    @DisplayName("a loan of another reader is rejected at the desk")
    void returnAtDesk_OtherReadersLoan_IsRejected() throws Exception {
        when(loanDao.find(LOAN_ID)).thenReturn(Optional.of(loanSummary(OTHER_READER,
                LoanStatus.BORROWED)));

        assertThatThrownBy(() -> service.returnAtDesk(CODE, LOAN_ID, null, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu mượn không thuộc độc giả này");
        verify(loanDao, never()).lockLoan(any(), anyString());
    }

    @Test
    @DisplayName("a closed loan cannot be received again")
    void returnAtDesk_ReturnedLoan_IsRejected() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID)).thenReturn(Optional.of(
                new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID, LoanStatus.RETURNED, null)));

        assertThatThrownBy(() -> service.returnAtDesk(CODE, LOAN_ID, null, ACTOR))
                .isInstanceOf(LibraryException.class);
        verify(loanDao, never()).completeInspection(any(), any());
    }

    @Test
    @DisplayName("borrowing an available copy at the desk creates a loan without a token")
    void borrowAtDesk_AvailableCopy_CreatesLoan() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.AVAILABLE,
                        LOAN_DAYS, 2)));

        String loanId = service.borrowAtDesk(" abcd2345 ", COPY_ID, ACTOR);

        assertThat(loanId).isEqualTo(LOAN_ID);
        InOrder order = inOrder(loanDao);
        order.verify(loanDao).lockReader(connection, READER_ID);
        order.verify(loanDao).lockCopy(connection, COPY_ID);
        order.verify(loanDao).insert(connection, READER_ID, COPY_ID, TODAY,
                TODAY.plusDays(LOAN_DAYS));
        verify(loanDao, never()).promoteToAvailable(any(), anyString());
        verify(loanDao, never()).fulfillReservation(any(), anyString());
        assertThat(notifications).hasSize(1);
        assertThat(notifications.get(0).eventType()).isEqualTo("CHECKOUT");
        assertThat(notifications.get(0).targetPersonId()).isEqualTo(READER_ID);
        assertThat(notifications.get(0).message()).contains(LOAN_ID);
    }

    @Test
    @DisplayName("a walk-in loan is rejected while an available copy is owed to a pending hold")
    void borrowAtDesk_PendingHoldWithoutReservedCopy_IsRejected() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.AVAILABLE,
                        LOAN_DAYS, 2)));
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countReservedCopies(connection, DOCUMENT_ID)).thenReturn(0L);
        when(loanDao.countAvailableCopies(connection, DOCUMENT_ID)).thenReturn(1L);

        assertThatThrownBy(() -> service.borrowAtDesk(CODE, COPY_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bản sao đang được giữ cho đặt trước");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a walk-in loan is allowed once every pending hold already has a reserved copy")
    void borrowAtDesk_PendingHoldAlreadyReserved_AllowsWalkIn() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.AVAILABLE,
                        LOAN_DAYS, 2)));
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countReservedCopies(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countAvailableCopies(connection, DOCUMENT_ID)).thenReturn(1L);

        assertThat(service.borrowAtDesk(CODE, COPY_ID, ACTOR)).isEqualTo(LOAN_ID);

        verify(loanDao).insert(connection, READER_ID, COPY_ID, TODAY,
                TODAY.plusDays(LOAN_DAYS));
    }

    @Test
    @DisplayName("borrowing with an unknown code is rejected")
    void borrowAtDesk_UnknownCode_IsRejected() throws Exception {
        assertThatThrownBy(() -> service.borrowAtDesk(UNKNOWN_CODE, COPY_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã độc giả không hợp lệ");
        verify(loanDao, never()).lockCopy(any(), anyString());
    }

    @Test
    @DisplayName("borrowing without a copy id is rejected")
    void borrowAtDesk_BlankCopyId_IsRejected() throws Exception {
        assertThatThrownBy(() -> service.borrowAtDesk(CODE, " ", ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã bản sao không được để trống");
        verify(loanDao, never()).inTransaction(any());
    }

    @Test
    @DisplayName("borrowing a copy held for a reservation is rejected")
    void borrowAtDesk_ReservedCopy_IsRejected() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.RESERVED,
                        LOAN_DAYS, 2)));

        assertThatThrownBy(() -> service.borrowAtDesk(CODE, COPY_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bản sao đang được đặt trước cho độc giả khác");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("borrowing a copy that is not available is rejected")
    void borrowAtDesk_OnLoanCopy_IsRejected() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.of(
                new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID, CopyStatus.ON_LOAN,
                        LOAN_DAYS, 2)));

        assertThatThrownBy(() -> service.borrowAtDesk(CODE, COPY_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bản sao không sẵn sàng để mượn");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("borrowing an unknown copy is rejected")
    void borrowAtDesk_UnknownCopy_IsRejected() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.borrowAtDesk(CODE, COPY_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy bản sao");
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("an exhausted quota blocks the direct loan")
    void borrowAtDesk_ExhaustedQuota_IsRejected() throws Exception {
        when(readerDao.activeLoanCount(connection, READER_ID)).thenReturn(3);

        assertThatThrownBy(() -> service.borrowAtDesk(CODE, COPY_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Độc giả đã hết hạn mức mượn");
        verify(loanDao, never()).lockCopy(any(), anyString());
    }

    @Test
    @DisplayName("a locked card blocks the direct loan")
    void borrowAtDesk_LockedCard_IsRejected() throws Exception {
        when(personDao.find(connection, READER_ID)).thenReturn(Optional.of(studentProfile(false)));

        assertThatThrownBy(() -> service.borrowAtDesk(CODE, COPY_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Thẻ độc giả đang bị khoá");
        verify(loanDao, never()).lockCopy(any(), anyString());
    }

    private static ReservationSummary pending(LocalDateTime holdExpiresAt) {
        return new ReservationSummary(RESERVATION_ID, READER_ID, "Nguyen Van A", "CARD-001",
                DOCUMENT_ID, "Dac nhan tam", CLOCK_NOW.minusDays(1), holdExpiresAt,
                ReservationStatus.PENDING);
    }

    private static LoanSummary loanSummary(String readerId, LoanStatus status) {
        return new LoanSummary(LOAN_ID, readerId, "Nguyen Van A", "CARD-001", COPY_ID,
                "BC-001", "Dac nhan tam", TODAY.minusDays(3), TODAY.plusDays(11), null, status);
    }

    private static ReaderProfile studentProfile(boolean active) {
        return profileOf(READER_ID, active);
    }

    private static ReaderProfile profileOf(String id, boolean active) {
        return new ReaderProfile(id, "reader1", "Nguyen Van A", null, null, null,
                "CARD-001", ReaderType.STUDENT, LocalDate.of(2024, 9, 1), active, null, 3);
    }

    private static Connection fakeConnection() {
        return (Connection) Proxy.newProxyInstance(
                DeskServiceTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == int.class) {
                        return 0;
                    }
                    if (type == long.class) {
                        return 0L;
                    }
                    return null;
                });
    }

    private static final class FakeReaderCodeDao implements ReaderCodeDao {

        private final Map<String, String> codes = new java.util.HashMap<>();

        @Override
        public Optional<String> codeOf(String personId) {
            return Optional.ofNullable(codes.get(personId));
        }

        @Override
        public Optional<String> personOf(String code) {
            return codes.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(code))
                    .map(Map.Entry::getKey)
                    .findFirst();
        }

        @Override
        public Optional<LocalDate> changedOn(String personId) {
            return Optional.empty();
        }

        @Override
        public boolean insert(String personId, String code) {
            return false;
        }

        @Override
        public boolean updateCode(String personId, String code, LocalDate changedOn) {
            return false;
        }
    }

    private static final class FakeFineService extends FineService {

        private final List<DamageLevel> assessments = new java.util.ArrayList<>();
        private final List<LocalDate> returnDates = new java.util.ArrayList<>();

        FakeFineService(ClockProvider clock) {
            super(mock(FineDao.class), new PerDayFineStrategy(), clock,
                    new AuditService((connection, entry) -> { }));
        }

        @Override
        public void assess(Connection connection, String loanId, LocalDate returnedOn,
                           DamageLevel damageLevel) {
            assessments.add(damageLevel);
            returnDates.add(returnedOn);
        }

        @Override
        public List<FineSummary> byLoan(String loanId) {
            return List.of();
        }

        List<DamageLevel> assessments() {
            return assessments;
        }

        List<LocalDate> returnDates() {
            return returnDates;
        }
    }
}
