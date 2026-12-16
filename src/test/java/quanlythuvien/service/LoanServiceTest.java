package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.FineDao;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checkout, return request and inspection rules. The DAO runs a mocked
 * transaction executor and the clock is fixed so dates are deterministic.
 */
@DisplayName("LoanService - QR checkout, return request and inspection")
class LoanServiceTest {

    private static final String READER_ID = "PSN1";
    private static final String COPY_ID = "CP1";
    private static final String DOCUMENT_ID = "DOC1";
    private static final String TOKEN = "ABCD2345";
    private static final String ACTOR = "LIB1";
    private static final String LOAN_ID = "L00000001";
    private static final String RESERVATION_ID = "R00000001";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-06T05:00:00Z");
    private static final LocalDateTime CLOCK_NOW = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);
    private static final int STUDENT_LOAN_DAYS = 14;

    private FakeQrTokenService qrTokenService;
    private PersonDao personDao;
    private ReaderDao readerDao;
    private ReaderService readerService;
    private LoanDao loanDao;
    private Connection connection;
    private FakeFineService fineService;
    private LoanService service;

    @BeforeEach
    void setUp() throws Exception {
        qrTokenService = new FakeQrTokenService();
        personDao = mock(PersonDao.class);
        readerDao = mock(ReaderDao.class);
        readerService = new ReaderService(personDao, readerDao,
                ClockProvider.of(Clock.fixed(NOW, ZONE)));
        loanDao = mock(LoanDao.class);
        connection = fakeConnection();
        fineService = new FakeFineService();
        service = new LoanService(qrTokenService, readerService, loanDao,
                ClockProvider.of(Clock.fixed(NOW, ZONE)), fineService);

        when(loanDao.inTransaction(any())).thenAnswer(invocation -> {
            LoanDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(personDao.find(READER_ID)).thenReturn(Optional.of(studentProfile()));
        when(readerDao.activeLoanCount(READER_ID)).thenReturn(0);
        when(loanDao.lockCopy(connection, COPY_ID))
                .thenReturn(Optional.of(new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID,
                        CopyStatus.AVAILABLE, STUDENT_LOAN_DAYS, 2)));
        when(loanDao.lockReader(connection, READER_ID)).thenReturn(Optional.of(READER_ID));
        when(loanDao.documentOfCopy(connection, COPY_ID)).thenReturn(Optional.of(DOCUMENT_ID));
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(0L);
        when(loanDao.findPendingReservation(connection, DOCUMENT_ID, READER_ID, CLOCK_NOW))
                .thenReturn(Optional.empty());
        when(loanDao.insert(connection, READER_ID, COPY_ID, TODAY,
                TODAY.plusDays(STUDENT_LOAN_DAYS))).thenReturn(LOAN_ID);
    }

    @Test
    @DisplayName("bad QR token fails with the exact message and inserts nothing")
    void checkout_WithBadToken_ThrowsAndDoesNotInsert() throws Exception {
        qrTokenService.givenValid(false);

        assertThatThrownBy(() -> service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mã QR không hợp lệ");

        assertThat(qrTokenService.consumeCalls()).isEqualTo(1);
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a missing copy is reported before the token is consumed")
    void checkout_WithUnknownCopy_ThrowsBeforeToken() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy bản sao");

        assertThat(qrTokenService.consumeCalls()).isZero();
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("exhausted quota is rejected before any insert and on the transaction connection")
    void checkout_WithExhaustedQuota_ThrowsAndDoesNotInsert() throws Exception {
        when(readerDao.activeLoanCount(READER_ID)).thenReturn(3);

        assertThatThrownBy(() -> service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Độc giả đã hết hạn mức mượn");

        assertThat(qrTokenService.consumeCalls()).isEqualTo(1);
        assertThat(qrTokenService.lastConnection()).isSameAs(connection);
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a locked card reports the card message, not the quota message")
    void checkout_WithLockedCard_ThrowsCardMessage() throws Exception {
        when(personDao.find(READER_ID)).thenReturn(Optional.of(lockedProfile()));

        assertThatThrownBy(() -> service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Thẻ độc giả đang bị khoá");

        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a missing reader row is rejected after the copy lock, before the token")
    void checkout_WithUnknownReader_ThrowsBeforeToken() throws Exception {
        when(loanDao.lockReader(connection, READER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không tìm thấy độc giả");

        assertThat(qrTokenService.consumeCalls()).isZero();
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("the reader row is locked on the transaction connection before the quota count")
    void checkout_LocksReaderBeforeQuotaCount() throws Exception {
        service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR);

        InOrder order = inOrder(loanDao, readerDao);
        order.verify(loanDao).lockCopy(connection, COPY_ID);
        order.verify(loanDao).lockReader(connection, READER_ID);
        order.verify(readerDao).activeLoanCount(READER_ID);
    }

    @Test
    @DisplayName("a copy reserved for another reader is rejected")
    void checkout_WithCopyReservedByAnother_Throws() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID))
                .thenReturn(Optional.of(new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID,
                        CopyStatus.RESERVED, STUDENT_LOAN_DAYS, 2)));
        when(loanDao.findPendingReservation(connection, DOCUMENT_ID, READER_ID, CLOCK_NOW))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đặt trước");

        assertThat(qrTokenService.lastConnection()).isSameAs(connection);
        verify(loanDao, never()).promoteToAvailable(any(), anyString());
        verify(loanDao, never()).insert(any(), anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("a copy reserved by the reader is promoted, hold fulfilled, then inserted")
    void checkout_WithOwnReservation_PromotesThenInserts() throws Exception {
        when(loanDao.lockCopy(connection, COPY_ID))
                .thenReturn(Optional.of(new LoanDao.CopySnapshot(COPY_ID, DOCUMENT_ID,
                        CopyStatus.RESERVED, STUDENT_LOAN_DAYS, 2)));
        when(loanDao.findPendingReservation(connection, DOCUMENT_ID, READER_ID, CLOCK_NOW))
                .thenReturn(Optional.of(RESERVATION_ID));

        String loanId = service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR);

        assertThat(loanId).isEqualTo(LOAN_ID);
        InOrder order = inOrder(loanDao);
        order.verify(loanDao).promoteToAvailable(connection, COPY_ID);
        order.verify(loanDao).fulfillReservation(connection, RESERVATION_ID);
        order.verify(loanDao).insert(connection, READER_ID, COPY_ID, TODAY,
                TODAY.plusDays(STUDENT_LOAN_DAYS));
        verify(loanDao).findPendingReservation(connection, DOCUMENT_ID, READER_ID, CLOCK_NOW);
    }

    @Test
    @DisplayName("an available copy is inserted directly and returns the loan id")
    void checkout_WithAvailableCopy_ReturnsLoanId() throws Exception {
        String loanId = service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR);

        assertThat(loanId).isEqualTo(LOAN_ID);
        assertThat(qrTokenService.lastConnection()).isSameAs(connection);
        verify(loanDao, never()).promoteToAvailable(any(), anyString());
        verify(loanDao).insert(connection, READER_ID, COPY_ID, TODAY,
                TODAY.plusDays(STUDENT_LOAN_DAYS));
    }

    @Test
    @DisplayName("a trigger failure is translated into a user-facing LibraryException")
    void checkout_WithTriggerFailure_TranslatesToLibraryException() throws Exception {
        doThrow(new DataAccessException("checkout",
                new SQLException("Ban sao khong AVAILABLE, khong the muon", "45000", 1644)))
                .when(loanDao).inTransaction(any());

        assertThatThrownBy(() -> service.checkout(READER_ID, COPY_ID, TOKEN, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bản sao không sẵn sàng để mượn");
    }

    @Test
    @DisplayName("requestReturn moves BORROWED to PENDING_INSPECTION")
    void requestReturn_FromBorrowed_MarksPendingInspection() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.BORROWED)));

        service.requestReturn(LOAN_ID, ACTOR);

        verify(loanDao).markPendingInspection(connection, LOAN_ID, CLOCK_NOW);
    }

    @Test
    @DisplayName("requestReturn reports an already pending loan without changing state")
    void requestReturn_WhenAlreadyPending_ThrowsAndDoesNotChange() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION)));

        assertThatThrownBy(() -> service.requestReturn(LOAN_ID, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("chờ kiểm tra");

        verify(loanDao, never()).markPendingInspection(any(), anyString(), any());
    }

    @Test
    @DisplayName("requestReturn rejects a closed loan")
    void requestReturn_WhenReturned_ThrowsAndDoesNotChange() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.RETURNED)));

        assertThatThrownBy(() -> service.requestReturn(LOAN_ID, ACTOR))
                .isInstanceOf(LibraryException.class);

        verify(loanDao, never()).markPendingInspection(any(), anyString(), any());
    }

    @Test
    @DisplayName("inspect without damage completes the loan and frees the copy")
    void inspect_GoodCopy_CompletesInspection() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION)));

        service.inspect(LOAN_ID, false, ACTOR);

        LoanDao.Inspection inspection = captureInspection();
        assertThat(inspection.loanId()).isEqualTo(LOAN_ID);
        assertThat(inspection.copyId()).isEqualTo(COPY_ID);
        assertThat(inspection.copyStatus()).isEqualTo(CopyStatus.AVAILABLE);
        assertThat(inspection.inspectorId()).isEqualTo(ACTOR);
        assertThat(inspection.returnDate()).isEqualTo(TODAY);
        assertThat(inspection.inspectedAt()).isEqualTo(CLOCK_NOW);
    }

    @Test
    @DisplayName("inspect with damage records the damaged outcome")
    void inspect_DamagedCopy_CompletesInspection() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION)));

        service.inspect(LOAN_ID, true, ACTOR);

        LoanDao.Inspection inspection = captureInspection();
        assertThat(inspection.copyStatus()).isEqualTo(CopyStatus.DAMAGED);
        assertThat(inspection.copyId()).isEqualTo(COPY_ID);
        assertThat(fineService.assessments()).containsExactly(DamageLevel.HEAVY);
    }

    @Test
    @DisplayName("inspect with a lost copy moves the copy to LOST")
    void inspect_LostCopy_MarksCopyLost() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION)));

        service.inspect(LOAN_ID, DamageLevel.LOST, ACTOR);

        LoanDao.Inspection inspection = captureInspection();
        assertThat(inspection.copyStatus()).isEqualTo(CopyStatus.LOST);
        assertThat(fineService.assessments()).containsExactly(DamageLevel.LOST);
    }

    @Test
    @DisplayName("inspect keeps the requested return date when the inspection is late")
    void inspect_LateInspection_KeepsRequestedReturnDate() throws Exception {
        LocalDateTime requestedAt = LocalDateTime.of(2026, 12, 4, 18, 0);
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION, requestedAt)));

        service.inspect(LOAN_ID, false, ACTOR);

        assertThat(captureInspection().returnDate()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(fineService.returnDates()).containsExactly(LocalDate.of(2026, 12, 4));
    }

    @Test
    @DisplayName("inspect keeps an intact copy on hold when a reservation is waiting")
    void inspect_IntactCopyWithPendingHold_BecomesReserved() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION)));
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);

        service.inspect(LOAN_ID, false, ACTOR);

        assertThat(captureInspection().copyStatus()).isEqualTo(CopyStatus.RESERVED);
    }

    @Test
    @DisplayName("inspect rejects a loan that is not pending inspection")
    void inspect_WhenNotPending_Throws() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.BORROWED)));

        assertThatThrownBy(() -> service.inspect(LOAN_ID, false, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu mượn chưa ở trạng thái chờ kiểm tra");

        verify(loanDao, never()).completeInspection(any(), any());
    }

    @Test
    @DisplayName("inspecting an already closed loan fails in the service, not in the trigger")
    void inspect_WhenReturned_ThrowsPendingMessage() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.RETURNED)));

        assertThatThrownBy(() -> service.inspect(LOAN_ID, true, ACTOR))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu mượn chưa ở trạng thái chờ kiểm tra");

        verify(loanDao, never()).completeInspection(any(), any());
    }

    private LoanDao.Inspection captureInspection() throws Exception {
        org.mockito.ArgumentCaptor<LoanDao.Inspection> captor =
                org.mockito.ArgumentCaptor.forClass(LoanDao.Inspection.class);
        verify(loanDao).completeInspection(eq(connection), captor.capture());
        return captor.getValue();
    }

    private static ReaderProfile studentProfile() {
        return new ReaderProfile(READER_ID, "reader1", "Nguyen Van A", null, null, null,
                "CARD-001", ReaderType.STUDENT, LocalDate.of(2024, 9, 1), true, null, 3);
    }

    private static ReaderProfile lockedProfile() {
        return new ReaderProfile(READER_ID, "reader1", "Nguyen Van A", null, null, null,
                "CARD-001", ReaderType.STUDENT, LocalDate.of(2024, 9, 1), false, null, 3);
    }

    /**
     * Identity-only JDBC connection. Byte Buddy cannot instrument JDK classes
     * on the Java 25 test JVM, so a dynamic proxy stands in for the
     * transaction connection the DAO mock receives.
     */
    private static Connection fakeConnection() {
        return (Connection) Proxy.newProxyInstance(
                LoanServiceTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("toString".equals(name)) {
                        return "test-connection";
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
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

    /**
     * Fine service double: the inspection only needs to hand the damage level
     * over, so this overrides the transaction-aware assessment.
     */
    private static final class FakeFineService extends FineService {

        private final List<DamageLevel> assessments = new ArrayList<>();
        private final List<LocalDate> returnDates = new ArrayList<>();

        FakeFineService() {
            super(mock(FineDao.class), new PerDayFineStrategy(),
                    ClockProvider.of(Clock.fixed(NOW, ZONE)), new AuditService((conn, entry) -> { }));
        }

        @Override
        public void assess(Connection connection, String loanId, LocalDate returnedOn,
                           DamageLevel damageLevel) {
            assessments.add(damageLevel);
            returnDates.add(returnedOn);
        }

        List<DamageLevel> assessments() {
            return assessments;
        }

        List<LocalDate> returnDates() {
            return returnDates;
        }
    }

    /**
     * Deterministic token consumer; Byte Buddy cannot instrument concrete
     * services on the Java 25 test JVM, so this overrides the real method.
     */
    private static final class FakeQrTokenService extends QrTokenService {
        private boolean valid = true;
        private int consumeCalls;
        private Connection lastConnection;

        void givenValid(boolean value) {
            this.valid = value;
        }

        int consumeCalls() {
            return consumeCalls;
        }

        Connection lastConnection() {
            return lastConnection;
        }

        @Override
        public boolean consume(Connection connection, String token, String personId) {
            consumeCalls++;
            lastConnection = connection;
            return valid;
        }
    }
}
