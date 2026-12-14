package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import quanlythuvien.dao.FineDao;
import quanlythuvien.model.AuditEntry;
import quanlythuvien.model.DamageLevel;
import quanlythuvien.model.FineType;
import quanlythuvien.model.Role;
import quanlythuvien.service.fine.PerDayFineStrategy;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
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
    private FineService service;

    @BeforeEach
    void setUp() throws Exception {
        fineDao = mock(FineDao.class);
        connection = fakeConnection();
        auditRows = new ArrayList<>();
        AuditService auditService = new AuditService((conn, entry) -> auditRows.add(entry));
        service = new FineService(fineDao, new PerDayFineStrategy(),
                ClockProvider.of(Clock.fixed(NOW, ZONE)), auditService);

        when(fineDao.inTransaction(any())).thenAnswer(invocation -> {
            FineDao.Work<?> work = invocation.getArgument(0);
            return work.run(connection);
        });
        when(fineDao.loanForFine(connection, LOAN_ID))
                .thenReturn(Optional.of(new FineDao.LoanFine(LOAN_ID, DUE, PRICE)));
        when(fineDao.exists(eq(connection), eq(LOAN_ID), any())).thenReturn(false);
        when(fineDao.insert(eq(connection), any())).thenReturn(FINE_ID);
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
    @DisplayName("mat sach den 110% gia, khong dung cot damage_level")
    void assess_LostCopy_ChargesOneHundredTenPercent() throws Exception {
        service.assess(connection, LOAN_ID, DUE, DamageLevel.LOST);

        FineDao.FineInsert insert = capturedInsert();
        assertThat(insert.fineType()).isEqualTo(FineType.LOST);
        assertThat(insert.damageLevel()).isNull();
        assertThat(insert.amount()).isEqualByComparingTo("11000.00");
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
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, null)));

        service.pay(FINE_ID, LIBRARIAN);

        verify(fineDao).markPaid(connection, FINE_ID, TODAY, LIBRARIAN);
    }

    @Test
    @DisplayName("khong thu lai phieu phat da thu")
    void pay_AlreadyPaid_Rejected() throws Exception {
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, true, null)));

        assertThatThrownBy(() -> service.pay(FINE_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu phạt đã được thu");

        verify(fineDao, never()).markPaid(any(), any(), any(), any());
    }

    @Test
    @DisplayName("khong thu phieu phat da mien")
    void pay_AlreadyWaived_Rejected() throws Exception {
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, ADMIN)));

        assertThatThrownBy(() -> service.pay(FINE_ID, LIBRARIAN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Phiếu phạt đã được miễn");

        verify(fineDao, never()).markPaid(any(), any(), any(), any());
    }

    @Test
    @DisplayName("mien phat ghi ly do, nguoi mien va audit_log")
    void waive_AdminWithReason_RecordsAudit() throws Exception {
        when(fineDao.actorRole(connection, ADMIN)).thenReturn(Optional.of(Role.ADMIN));
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, null)));

        service.waive(FINE_ID, "Mất thẻ độc giả", ADMIN);

        InOrder order = inOrder(fineDao);
        order.verify(fineDao).suppressTriggers(connection);
        order.verify(fineDao).markWaived(connection, FINE_ID, "Mất thẻ độc giả", ADMIN, CLOCK_NOW);
        order.verify(fineDao).restoreTriggers(connection);
        assertThat(auditRows).hasSize(1);
        AuditEntry entry = auditRows.get(0);
        assertThat(entry.actorId()).isEqualTo(ADMIN);
        assertThat(entry.action()).isEqualTo("FINE_WAIVED");
        assertThat(entry.entityType()).isEqualTo("fine_record");
        assertThat(entry.entityId()).isEqualTo(FINE_ID);
        assertThat(entry.newValue()).contains("Mất thẻ độc giả");
    }

    @Test
    @DisplayName("co trigger duoc bat lai ca khi mien phat that bai")
    void waive_WhenMarkFails_RestoresTriggers() throws Exception {
        when(fineDao.actorRole(connection, ADMIN)).thenReturn(Optional.of(Role.ADMIN));
        when(fineDao.lockFine(connection, FINE_ID))
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, false, null)));
        doThrow(new LibraryException("Lỗi cập nhật"))
                .when(fineDao).markWaived(connection, FINE_ID, "Mất thẻ", ADMIN, CLOCK_NOW);

        assertThatThrownBy(() -> service.waive(FINE_ID, "Mất thẻ", ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Lỗi cập nhật");

        InOrder order = inOrder(fineDao);
        order.verify(fineDao).suppressTriggers(connection);
        order.verify(fineDao).markWaived(connection, FINE_ID, "Mất thẻ", ADMIN, CLOCK_NOW);
        order.verify(fineDao).restoreTriggers(connection);
        assertThat(auditRows).isEmpty();
    }

    @Test
    @DisplayName("ly do mien phat toi da 255 ky tu")
    void waive_ReasonTooLong_Rejected() throws Exception {
        String reason = "a".repeat(256);

        assertThatThrownBy(() -> service.waive(FINE_ID, reason, ADMIN))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Lý do miễn phạt không được vượt quá 255 ký tự");

        verify(fineDao, never()).suppressTriggers(any());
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
                .thenReturn(Optional.of(new FineDao.FineRow(FINE_ID, LOAN_ID, true, null)));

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
    private static Connection fakeConnection() {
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
