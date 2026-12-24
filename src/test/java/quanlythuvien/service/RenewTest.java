package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.FineDao;
import quanlythuvien.dao.LoanDao;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;
import quanlythuvien.model.Role;
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Renewal rules (BR-11, BR-12): status, ownership, unpaid fines, pending
 * reservations and the per-policy renewal cap.
 */
@DisplayName("LoanService - gia han phieu muon")
class RenewTest {

    private static final String LOAN_ID = "L00000001";
    private static final String READER_ID = "PSN1";
    private static final String OTHER_READER = "PSN2";
    private static final String LIBRARIAN = "LIB1";
    private static final String COPY_ID = "CP1";
    private static final String DOCUMENT_ID = "DOC1";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-06T05:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);
    private static final LocalDateTime CLOCK_NOW = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static final LocalDate DUE = LocalDate.of(2026, 12, 12);
    private static final int STUDENT_LOAN_DAYS = 14;
    private static final int STUDENT_MAX_RENEWALS = 2;

    private PersonDao personDao;
    private ReaderDao readerDao;
    private ReaderService readerService;
    private LoanDao loanDao;
    private Connection connection;
    private LoanService service;

    @BeforeEach
    void setUp() throws Exception {
        personDao = mock(PersonDao.class);
        readerDao = mock(ReaderDao.class);
        readerService = new ReaderService(personDao, readerDao,
                ClockProvider.of(Clock.fixed(NOW, ZONE)));
        loanDao = mock(LoanDao.class);
        connection = fakeConnection();
        ClockProvider clock = ClockProvider.of(Clock.fixed(NOW, ZONE));
        FineService fineService = new FineService(mock(FineDao.class), new PerDayFineStrategy(),
                clock, new AuditService((conn, entry) -> { }));
        service = new LoanService(readerService, loanDao, clock, fineService);

        when(loanDao.inTransaction(any())).thenAnswer(invocation -> {
            LoanDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(loanDao.lockForRenew(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.RenewalSnapshot(LOAN_ID, READER_ID, COPY_ID,
                        DUE, LoanStatus.BORROWED, 0, STUDENT_LOAN_DAYS, STUDENT_MAX_RENEWALS)));
        when(personDao.find(connection, READER_ID)).thenReturn(Optional.of(profile(READER_ID)));
        when(personDao.find(LIBRARIAN)).thenReturn(Optional.empty());
        when(loanDao.actorRole(connection, READER_ID)).thenReturn(Optional.of(Role.READER));
        when(loanDao.actorRole(connection, OTHER_READER)).thenReturn(Optional.of(Role.READER));
        when(loanDao.actorRole(connection, LIBRARIAN)).thenReturn(Optional.of(Role.LIBRARIAN));
        when(loanDao.countUnpaidFines(connection, READER_ID)).thenReturn(0L);
        when(loanDao.documentOfCopy(connection, COPY_ID)).thenReturn(Optional.of(DOCUMENT_ID));
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(0L);
    }

    @Test
    @DisplayName("gia han cong them so ngay cua chinh sach va tang renew_count")
    void renew_Allowed_ExtendsDueDate() throws Exception {
        service.renew(LOAN_ID, READER_ID);

        verify(loanDao).extend(connection, LOAN_ID, DUE.plusDays(STUDENT_LOAN_DAYS));
    }

    @Test
    @DisplayName("thu thu gia han ho bat ky phieu nao")
    void renew_ByLibrarian_Allowed() throws Exception {
        service.renew(LOAN_ID, LIBRARIAN);

        verify(loanDao).extend(connection, LOAN_ID, DUE.plusDays(STUDENT_LOAN_DAYS));
    }

    @Test
    @DisplayName("het luot gia han thi bao loi")
    void renew_MaxRenewalsReached_Rejected() throws Exception {
        when(loanDao.lockForRenew(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.RenewalSnapshot(LOAN_ID, READER_ID, COPY_ID,
                        DUE, LoanStatus.BORROWED, STUDENT_MAX_RENEWALS, STUDENT_LOAN_DAYS, STUDENT_MAX_RENEWALS)));

        assertThatThrownBy(() -> service.renew(LOAN_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu mượn đã hết lượt gia hạn");

        verify(loanDao, never()).extend(any(), any(), any());
    }

    @Test
    @DisplayName("con phat chua tra thi khong duoc gia han")
    void renew_UnpaidFine_Rejected() throws Exception {
        when(loanDao.countUnpaidFines(connection, READER_ID)).thenReturn(1L);

        assertThatThrownBy(() -> service.renew(LOAN_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Độc giả còn phạt chưa thanh toán");

        verify(loanDao, never()).extend(any(), any(), any());
    }

    @Test
    @DisplayName("tai lieu dang co nguoi dat truoc thi khong duoc gia han")
    void renew_PendingReservation_Rejected() throws Exception {
        when(loanDao.countPendingReservations(connection, DOCUMENT_ID)).thenReturn(1L);

        assertThatThrownBy(() -> service.renew(LOAN_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Tài liệu đang có người đặt trước");

        verify(loanDao, never()).extend(any(), any(), any());
    }

    @Test
    @DisplayName("qua han thi khong duoc gia han")
    void renew_Overdue_Rejected() throws Exception {
        when(loanDao.lockForRenew(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.RenewalSnapshot(LOAN_ID, READER_ID, COPY_ID,
                        TODAY.minusDays(1), LoanStatus.BORROWED, 0, STUDENT_LOAN_DAYS, STUDENT_MAX_RENEWALS)));

        assertThatThrownBy(() -> service.renew(LOAN_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu mượn đã quá hạn, không thể gia hạn");

        verify(loanDao, never()).extend(any(), any(), any());
    }

    @Test
    @DisplayName("phieu khong o trang thai dang muon thi khong gia han duoc")
    void renew_WrongStatus_Rejected() throws Exception {
        when(loanDao.lockForRenew(connection, LOAN_ID))
                .thenReturn(Optional.of(new LoanDao.RenewalSnapshot(LOAN_ID, READER_ID, COPY_ID,
                        DUE, LoanStatus.PENDING_INSPECTION, 0, STUDENT_LOAN_DAYS, STUDENT_MAX_RENEWALS)));

        assertThatThrownBy(() -> service.renew(LOAN_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chỉ phiếu đang mượn mới được gia hạn");
    }

    @Test
    @DisplayName("doc gia khong duoc gia han phieu cua nguoi khac")
    void renew_ReaderRenewingAnother_Rejected() throws Exception {
        assertThatThrownBy(() -> service.renew(LOAN_ID, OTHER_READER))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bạn chỉ có thể gia hạn phiếu của mình");

        verify(loanDao, never()).extend(any(), any(), any());
    }

    @Test
    @DisplayName("vai tro doc tu person, khong suy ra tu reader_detail")
    void renew_ReaderRoleWithoutReaderDetail_Rejected() throws Exception {
        when(loanDao.actorRole(connection, OTHER_READER)).thenReturn(Optional.of(Role.READER));
        when(personDao.find(OTHER_READER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.renew(LOAN_ID, OTHER_READER))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Bạn chỉ có thể gia hạn phiếu của mình");
    }

    @Test
    @DisplayName("the doc gia bi khoa thi khong duoc gia han")
    void renew_InactiveCard_Rejected() throws Exception {
        when(personDao.find(connection, READER_ID))
                .thenReturn(Optional.of(profile(READER_ID, false, null)));

        assertThatThrownBy(() -> service.renew(LOAN_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Thẻ bạn đọc đã bị khóa");

        verify(loanDao, never()).extend(any(), any(), any());
    }

    @Test
    @DisplayName("tai khoan dang bi khoa tam thoi thi khong duoc gia han")
    void renew_LockedAccount_Rejected() throws Exception {
        when(personDao.find(connection, READER_ID))
                .thenReturn(Optional.of(profile(READER_ID, true, CLOCK_NOW.plusMinutes(5))));

        assertThatThrownBy(() -> service.renew(LOAN_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Tài khoản đang bị khóa");

        verify(loanDao, never()).extend(any(), any(), any());
    }

    @Test
    @DisplayName("khoa tam thoi da het han thi van duoc gia han")
    void renew_ExpiredAccountLock_Allowed() throws Exception {
        when(personDao.find(connection, READER_ID))
                .thenReturn(Optional.of(profile(READER_ID, true, CLOCK_NOW.minusMinutes(5))));

        service.renew(LOAN_ID, READER_ID);

        verify(loanDao).extend(connection, LOAN_ID, DUE.plusDays(STUDENT_LOAN_DAYS));
    }

    private static ReaderProfile profile(String personId) {
        return profile(personId, true, null);
    }

    private static ReaderProfile profile(String personId, boolean active,
                                         LocalDateTime lockedUntil) {
        return new ReaderProfile(personId, "reader-" + personId, "Nguyen Van A", null, null, null,
                "CARD-" + personId, ReaderType.STUDENT, LocalDate.of(2024, 9, 1), active,
                lockedUntil, 3);
    }

    private static Connection fakeConnection() {
        return (Connection) Proxy.newProxyInstance(
                RenewTest.class.getClassLoader(),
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
}
