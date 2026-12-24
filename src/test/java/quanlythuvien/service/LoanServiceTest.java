package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import quanlythuvien.dao.FineDao;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.Notification;
import quanlythuvien.model.Role;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Return request and post-return inspection rules. The DAO runs a mocked
 * transaction executor and the clock is fixed so dates are deterministic.
 */
@DisplayName("LoanService - yeu cau tra va hau kiem")
class LoanServiceTest {

    private static final String COPY_ID = "CP1";
    private static final String DOCUMENT_ID = "DOC1";
    private static final String ACTOR = "LIB1";
    private static final String LOAN_ID = "L00000001";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-06T05:00:00Z");
    private static final LocalDateTime CLOCK_NOW = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

    private LoanDao loanDao;
    private Connection connection;
    private FakeFineService fineService;
    private List<Notification> notifications;
    private LoanService service;

    @BeforeEach
    void setUp() throws Exception {
        loanDao = mock(LoanDao.class);
        connection = fakeConnection();
        fineService = new FakeFineService();
        notifications = new ArrayList<>();
        NotificationCenter center = NotificationCenter.create();
        center.subscribe(notifications::add);
        ReaderService readerService = new ReaderService(mock(PersonDao.class),
                mock(ReaderDao.class), ClockProvider.of(Clock.fixed(NOW, ZONE)));
        service = new LoanService(readerService, loanDao,
                ClockProvider.of(Clock.fixed(NOW, ZONE)), fineService, center);

        when(loanDao.inTransaction(any())).thenAnswer(invocation -> {
            LoanDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(loanDao.documentOfCopy(connection, COPY_ID)).thenReturn(Optional.of(DOCUMENT_ID));
        when(loanDao.actorRole(connection, ACTOR)).thenReturn(Optional.of(Role.LIBRARIAN));
    }

    @Test
    @DisplayName("requestReturn allows the owning reader")
    void requestReturn_ByOwner_MarksPendingInspection() throws Exception {
        String owner = "P002";
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.BORROWED, null, owner)));

        service.requestReturn(LOAN_ID, owner);

        verify(loanDao).markPendingInspection(connection, LOAN_ID, CLOCK_NOW);
    }

    @Test
    @DisplayName("requestReturn rejects another reader at the service layer")
    void requestReturn_ByOtherReader_Rejected() throws Exception {
        String owner = "P002";
        String other = "P003";
        when(loanDao.actorRole(connection, other)).thenReturn(Optional.of(Role.READER));
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.BORROWED, null, owner)));

        assertThatThrownBy(() -> service.requestReturn(LOAN_ID, other))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bạn chỉ có thể trả phiếu của mình");

        verify(loanDao, never()).markPendingInspection(any(), anyString(), any());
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
        assertThat(notifications).hasSize(1);
        assertThat(notifications.get(0).eventType()).isEqualTo("RETURN_INSPECTED");
        assertThat(notifications.get(0).targetPersonId()).isEqualTo(Notification.ADMINS);
        assertThat(notifications.get(0).message()).contains(LOAN_ID, ACTOR);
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
    @DisplayName("inspect charges the receipt date when the reader kept the copy over 48h")
    void inspect_HandoverMoreThan48HoursLater_UsesActualReturnDate() throws Exception {
        LocalDateTime requestedAt = LocalDateTime.of(2026, 12, 4, 10, 0);
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION, requestedAt)));

        service.inspect(LOAN_ID, false, ACTOR);

        assertThat(captureInspection().returnDate()).isEqualTo(TODAY);
        assertThat(fineService.returnDates()).containsExactly(TODAY);
    }

    @Test
    @DisplayName("inspect keeps an intact copy on hold when a reservation is waiting")
    void inspect_IntactCopyWithPendingHold_BecomesReserved() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION)));
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countReservedCopies(connection, DOCUMENT_ID)).thenReturn(0L);

        service.inspect(LOAN_ID, false, ACTOR);

        assertThat(captureInspection().copyStatus()).isEqualTo(CopyStatus.RESERVED);
    }

    @Test
    @DisplayName("inspect frees an intact copy when a copy is already held for the waiter")
    void inspect_IntactCopyWithEnoughReservedCopies_BecomesAvailable() throws Exception {
        when(loanDao.lockLoan(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.LoanSnapshot(LOAN_ID, COPY_ID,
                        LoanStatus.PENDING_INSPECTION)));
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);
        when(loanDao.countReservedCopies(connection, DOCUMENT_ID)).thenReturn(1L);

        service.inspect(LOAN_ID, false, ACTOR);

        assertThat(captureInspection().copyStatus()).isEqualTo(CopyStatus.AVAILABLE);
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
        ArgumentCaptor<LoanDao.Inspection> captor =
                ArgumentCaptor.forClass(LoanDao.Inspection.class);
        verify(loanDao).completeInspection(eq(connection), captor.capture());
        return captor.getValue();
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
}
