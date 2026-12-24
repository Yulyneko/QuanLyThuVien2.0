package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import quanlythuvien.dao.FineDao;
import quanlythuvien.model.AuditEntry;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineType;
import quanlythuvien.model.Notification;
import quanlythuvien.model.Role;
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Fine assessment, collection and waiver rules. Prices are whole dong, the
 * clock is fixed and the DAO runs a mocked transaction executor.
 */
@DisplayName("FineService - phat tre, phat hong, thu va mien phat")
class FineServiceTest {

    private static final String LOAN_ID = "L00000001";
    private static final String FINE_ID = "F00000001";
    private static final String READER_ID = "PSN1";
    private static final String LIBRARIAN = "LIB1";
    private static final String ADMIN = "ADM1";
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-06T05:00:00Z");
    private static final LocalDateTime CLOCK_NOW = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);
    private static final LocalDate DUE = LocalDate.of(2026, 12, 5);
    private static final BigDecimal PRICE = new BigDecimal("10000.00");
    private static final BigDecimal ONE_DAY_FINE = new BigDecimal("50.00");

    private FineDao fineDao;
    private Connection connection;
    private List<AuditEntry> auditRows;
    private List<String> sessionSql;
    private List<Notification> notifications;
    private FineService service;

    @BeforeEach
    void setUp() throws Exception {
        fineDao = mock(FineDao.class);
        sessionSql = new ArrayList<>();
        connection = fakeConnection();
        auditRows = new ArrayList<>();
        notifications = new ArrayList<>();
        AuditService auditService = new AuditService((conn, entry) -> auditRows.add(entry));
        NotificationCenter center = NotificationCenter.create();
        center.subscribe(notifications::add);
        service = new FineService(fineDao, new PerDayFineStrategy(),
                ClockProvider.of(Clock.fixed(NOW, ZONE)), auditService, center);

        when(fineDao.inTransaction(any())).thenAnswer(invocation -> {
            FineDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(fineDao.loanForFine(connection, LOAN_ID))
                .thenReturn(Optional.of(new FineDao.LoanFine(LOAN_ID, DUE, PRICE)));
        when(fineDao.exists(eq(connection), eq(LOAN_ID), any())).thenReturn(false);
        when(fineDao.insert(eq(connection), any())).thenReturn(FINE_ID);
        when(fineDao.actorRole(connection, LIBRARIAN)).thenReturn(Optional.of(Role.LIBRARIAN));
    }

    @Test
    @DisplayName("tra tre 1 ngay tren gia 10.000 d -> phat 50 d")
    void assess_OneDayLate_ChargesFifty() throws Exception {
        service.assess(LOAN_ID, DUE.plusDays(1));

        FineDao.FineInsert insert = capturedInsert();
        assertThat(insert.fineType()).isEqualTo(FineType.OVERDUE);
        assertThat(insert.daysLate()).isEqualTo(1);
        assertThat(insert.basePrice()).isEqualByComparingTo(PRICE);
        assertThat(insert.amount()).isEqualByComparingTo(ONE_DAY_FINE);
        assertThat(insert.damageLevel()).isNull();
    }

    @Test
    @DisplayName("tra tre 400 ngay bi gioi han 100% gia tai lieu")
    void assess_LongOverdue_CapsAtPrice() throws Exception {
        service.assess(LOAN_ID, DUE.plusDays(400));

        FineDao.FineInsert insert = capturedInsert();
        assertThat(insert.daysLate()).isEqualTo(400);
        assertThat(insert.amount()).isEqualByComparingTo(PRICE);
    }

    @Test
    @DisplayName("hong nhe 20%, hong nang 50%, khong dung duoc 100%")
    void assess_DamageLevels_ChargePercentages() throws Exception {
        service.assess(connection, LOAN_ID, DUE, DamageLevel.LIGHT);
        service.assess(connection, LOAN_ID, DUE, DamageLevel.HEAVY);
        service.assess(connection, LOAN_ID, DUE, DamageLevel.UNUSABLE);

        ArgumentCaptor<FineDao.FineInsert> captor =
                ArgumentCaptor.forClass(FineDao.FineInsert.class);
        verify(fineDao, org.mockito.Mockito.times(3)).insert(eq(connection), captor.capture());
        List<FineDao.FineInsert> inserts = captor.getAllValues();
        assertThat(inserts.get(0).amount()).isEqualByComparingTo("2000.00");
        assertThat(inserts.get(1).amount()).isEqualByComparingTo("5000.00");
        assertThat(inserts.get(2).amount()).isEqualByComparingTo("10000.00");
        assertThat(inserts.get(0).damageLevel()).isEqualTo(DamageLevel.LIGHT);
        assertThat(inserts.get(2).fineType()).isEqualTo(FineType.DAMAGE);
    }

    @Test
    @DisplayName("mat sach den 200% gia, khong dung cot damage_level")
    void assess_LostCopy_ChargesTwoHundredPercent() throws Exception {
        service.assess(connection, LOAN_ID, DUE, DamageLevel.LOST);

        FineDao.FineInsert insert = capturedInsert();
        assertThat(insert.fineType()).isEqualTo(FineType.LOST);
        assertThat(insert.damageLevel()).isNull();
        assertThat(insert.amount()).isEqualByComparingTo("20000.00");
    }

    @Test
    @DisplayName("mat sach tra tre chi phat LOST, khong cong phat tre han")
    void assess_LostCopyReturnedLate_SkipsOverdue() throws Exception {
        service.assess(connection, LOAN_ID, DUE.plusDays(3), DamageLevel.LOST);

        FineDao.FineInsert insert = capturedInsert();
        assertThat(insert.fineType()).isEqualTo(FineType.LOST);
        verify(fineDao, never()).exists(connection, LOAN_ID, FineType.OVERDUE);
    }

    @Test
    @DisplayName("hong nang tra tre van ghi ca phat tre lan phat hong")
    void assess_DamagedCopyReturnedLate_ChargesOverdueAndDamage() throws Exception {
        service.assess(connection, LOAN_ID, DUE.plusDays(2), DamageLevel.HEAVY);

        ArgumentCaptor<FineDao.FineInsert> captor =
                ArgumentCaptor.forClass(FineDao.FineInsert.class);
        verify(fineDao, org.mockito.Mockito.times(2)).insert(eq(connection), captor.capture());
        assertThat(captor.getAllValues()).extracting(FineDao.FineInsert::fineType)
                .containsExactly(FineType.OVERDUE, FineType.DAMAGE);
    }

    @Test
    @DisplayName("tra dung han va khong hong thi khong tao phieu phat")
    void assess_OnTimeUndamaged_InsertsNothing() throws Exception {
        service.assess(LOAN_ID, DUE);

        verify(fineDao, never()).insert(any(), any());
    }

    @Test
    @DisplayName("da co phieu phat cung loai thi khong chen them")
    void assess_DuplicateType_SkipsInsert() throws Exception {
        when(fineDao.exists(connection, LOAN_ID, FineType.OVERDUE)).thenReturn(true);

        service.assess(LOAN_ID, DUE.plusDays(2));

        verify(fineDao, never()).insert(any(), any());
    }

    @Test
    @DisplayName("assess khoa dong loan truoc khi kiem tra va chen phat")
    void assess_LocksLoanBeforeCheckAndInsert() throws Exception {
        service.assess(LOAN_ID, DUE.plusDays(1));

        InOrder order = inOrder(fineDao);
        order.verify(fineDao).lockLoan(connection, LOAN_ID);
        order.verify(fineDao).exists(connection, LOAN_ID, FineType.OVERDUE);
        order.verify(fineDao).insert(eq(connection), any());
    }

    @Test
    @DisplayName("thu phat ghi ngay thu theo dong ho va nguoi thu")
    void pay_UnpaidFine_MarksPaidWithClockDate() throws Exception {
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, null, READER_ID)));

        service.pay(FINE_ID, LIBRARIAN);

        verify(fineDao).markPaid(connection, FINE_ID, TODAY, LIBRARIAN);
        assertThat(auditRows).hasSize(1);
        AuditEntry entry = auditRows.get(0);
        assertThat(entry.actorId()).isEqualTo(LIBRARIAN);
        assertThat(entry.action()).isEqualTo("FINE_PAID");
        assertThat(entry.entityType()).isEqualTo("FINE_RECORD");
        assertThat(entry.entityId()).isEqualTo(FINE_ID);
        assertThat(entry.oldValue()).isEqualTo("paid=false");
        assertThat(entry.newValue()).isEqualTo("paid=true; collectedBy=LIB1");
        assertThat(notifications).hasSize(2);
        assertThat(notifications).extracting(Notification::eventType)
                .containsOnly("FINE_PAID");
        assertThat(notifications).extracting(Notification::targetPersonId)
                .containsExactly(READER_ID, Notification.ADMINS);
        assertThat(notifications.get(0).message()).contains(FINE_ID);
        assertThat(notifications.get(0).createdAt()).isEqualTo(CLOCK_NOW);
        assertThat(notifications.get(1).message()).contains(FINE_ID, LIBRARIAN, READER_ID);
        assertThat(notifications.get(1).createdAt()).isEqualTo(CLOCK_NOW);
    }

    @Test
    @DisplayName("chi thu thu hoac admin duoc thu phat")
    void pay_ReaderActor_Rejected() throws Exception {
        when(fineDao.actorRole(connection, READER_ID)).thenReturn(Optional.of(Role.READER));

        assertThatThrownBy(() -> service.pay(FINE_ID, READER_ID))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chỉ thủ thư hoặc quản trị viên được thu phạt");

        verify(fineDao, never()).markPaid(any(), any(), any(), any());
    }

    @Test
    @DisplayName("khong thu lai phieu phat da thu")
    void pay_AlreadyPaid_Rejected() throws Exception {        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, true, null, READER_ID)));

        assertThatThrownBy(() -> service.pay(FINE_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu phạt đã được thu");

        verify(fineDao, never()).markPaid(any(), any(), any(), any());
    }

    @Test
    @DisplayName("khong thu phieu phat da mien")
    void pay_AlreadyWaived_Rejected() throws Exception {
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, ADMIN, READER_ID)));

        assertThatThrownBy(() -> service.pay(FINE_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu phạt đã được miễn");

        verify(fineDao, never()).markPaid(any(), any(), any(), any());
    }

    @Test
    @DisplayName("mien phat dat audit actor cho trigger va khong tu ghi audit")
    void waive_AdminWithReason_SetsAuditActorForTrigger() throws Exception {
        when(fineDao.actorRole(connection, ADMIN)).thenReturn(Optional.of(Role.ADMIN));
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, null, READER_ID)));
        doAnswer(invocation -> {
            assertThat(sessionSql).contains("SET @audit_actor = ?");
            return null;
        }).when(fineDao).markWaived(connection, FINE_ID, "Mất thẻ độc giả", ADMIN, CLOCK_NOW);

        service.waive(FINE_ID, "Mất thẻ độc giả", ADMIN);

        verify(fineDao).markWaived(connection, FINE_ID, "Mất thẻ độc giả", ADMIN, CLOCK_NOW);
        assertThat(sessionSql).containsExactly("SET @audit_actor = ?", "SET @audit_actor = NULL");
        assertThat(auditRows).isEmpty();
    }

    @Test
    @DisplayName("mien phat that bai van reset audit actor")
    void waive_WhenMarkFails_ResetsAuditActor() throws Exception {
        when(fineDao.actorRole(connection, ADMIN)).thenReturn(Optional.of(Role.ADMIN));
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, null, READER_ID)));
        doThrow(new LibraryException("Lỗi cập nhật"))
                .when(fineDao).markWaived(connection, FINE_ID, "Mất thẻ", ADMIN, CLOCK_NOW);

        assertThatThrownBy(() -> service.waive(FINE_ID, "Mất thẻ", ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Lỗi cập nhật");

        verify(fineDao).markWaived(connection, FINE_ID, "Mất thẻ", ADMIN, CLOCK_NOW);
        assertThat(sessionSql).containsExactly("SET @audit_actor = ?", "SET @audit_actor = NULL");
        assertThat(auditRows).isEmpty();
    }

    @Test
    @DisplayName("ly do mien phat toi da 255 ky tu")
    void waive_ReasonTooLong_Rejected() throws Exception {
        String reason = "a".repeat(256);

        assertThatThrownBy(() -> service.waive(FINE_ID, reason, ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Lý do miễn phạt không được vượt quá 255 ký tự");

        assertThat(sessionSql).isEmpty();
        verify(fineDao, never()).markWaived(any(), any(), any(), any(), any());
        assertThat(auditRows).isEmpty();
    }

    @Test
    @DisplayName("mien phat bat buoc co ly do")
    void waive_WithoutReason_Rejected() throws Exception {
        assertThatThrownBy(() -> service.waive(FINE_ID, "  ", ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Lý do miễn phạt không được để trống");

        verify(fineDao, never()).markWaived(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("chi ADMIN duoc mien phat, vai tro doc tu DB")
    void waive_NonAdmin_Rejected() throws Exception {
        when(fineDao.actorRole(connection, LIBRARIAN)).thenReturn(Optional.of(Role.LIBRARIAN));

        assertThatThrownBy(() -> service.waive(FINE_ID, "Hỏng nhẹ", LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Chỉ quản trị viên được miễn phạt");

        verify(fineDao, never()).markWaived(any(), any(), any(), any(), any());
        assertThat(auditRows).isEmpty();
    }

    @Test
    @DisplayName("khong mien phieu phat da thu")
    void waive_PaidFine_Rejected() throws Exception {
        when(fineDao.actorRole(connection, ADMIN)).thenReturn(Optional.of(Role.ADMIN));
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, true, null, READER_ID)));

        assertThatThrownBy(() -> service.waive(FINE_ID, "Hỏng nhẹ", ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu phạt đã được thu");

        verify(fineDao, never()).markWaived(any(), any(), any(), any(), any());
    }

    private FineDao.FineInsert capturedInsert() throws Exception {
        ArgumentCaptor<FineDao.FineInsert> captor =
                ArgumentCaptor.forClass(FineDao.FineInsert.class);
        verify(fineDao).insert(eq(connection), captor.capture());
        return captor.getValue();
    }

    /**
     * Identity-only JDBC connection; Byte Buddy cannot instrument JDK classes
     * on the test JVM, so a dynamic proxy stands in for the transaction
     * connection.
     */
    private Connection fakeConnection() {
        return (Connection) Proxy.newProxyInstance(
                FineServiceTest.class.getClassLoader(),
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
                    if ("prepareStatement".equals(name)) {
                        sessionSql.add((String) args[0]);
                        return dummyStatement();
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

    private static PreparedStatement dummyStatement() {
        return (PreparedStatement) Proxy.newProxyInstance(
                FineServiceTest.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("toString".equals(name)) {
                        return "test-statement";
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
