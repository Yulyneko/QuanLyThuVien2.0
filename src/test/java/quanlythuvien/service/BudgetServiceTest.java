package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import quanlythuvien.dao.BudgetDao;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.error.LibraryException;
import quanlythuvien.model.Budget;

import java.math.BigDecimal;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("BudgetService - kiem tra ngan sach theo nam")
class BudgetServiceTest {

    private static final int YEAR = 2026;
    private static final String BUDGET_ID = "B001";

    private BudgetDao budgetDao;
    private BudgetService service;

    @BeforeEach
    void setUp() {
        budgetDao = mock(BudgetDao.class);
        service = new BudgetService(budgetDao);
    }

    @Test
    @DisplayName("create tu choi nam da co ngan sach")
    void create_DuplicateYear_Rejected() {
        when(budgetDao.findByYear(YEAR)).thenReturn(Optional.of(budget("50000000", "0")));

        assertThatThrownBy(() -> service.create(YEAR, new BigDecimal("40000000")))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đã tồn tại");
        verify(budgetDao, never()).insert(anyInt(), any());
    }

    @Test
    @DisplayName("create tu choi trung nam o lop rang buoc du lieu")
    void create_DuplicateConstraint_Rejected() {
        when(budgetDao.findByYear(YEAR)).thenReturn(Optional.empty());
        SQLIntegrityConstraintViolationException sql =
                new SQLIntegrityConstraintViolationException("uq_budget_year");
        when(budgetDao.insert(anyInt(), any()))
                .thenThrow(new DataAccessException("Không lưu được ngân sách", sql));

        assertThatThrownBy(() -> service.create(YEAR, new BigDecimal("40000000")))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đã tồn tại");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-100.50"})
    @DisplayName("create tu choi tong ngan sach khong duong")
    void create_NonPositiveTotal_Rejected(String rawTotal) {
        assertThatThrownBy(() -> service.create(YEAR, new BigDecimal(rawTotal)))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("lớn hơn 0");
        verify(budgetDao, never()).insert(anyInt(), any());
    }

    @Test
    @DisplayName("create hop le tra ve id ngan sach")
    void create_Valid_Inserts() {
        when(budgetDao.findByYear(YEAR)).thenReturn(Optional.empty());
        when(budgetDao.insert(YEAR, new BigDecimal("50000000"))).thenReturn(BUDGET_ID);

        String id = service.create(YEAR, new BigDecimal("50000000"));

        assertThat(id).isEqualTo(BUDGET_ID);
        verify(budgetDao).insert(YEAR, new BigDecimal("50000000"));
    }

    @Test
    @DisplayName("updateTotal tu choi giam duoi so da chi")
    void updateTotal_BelowSpent_Rejected() {
        when(budgetDao.findById(BUDGET_ID))
                .thenReturn(Optional.of(budget("50000000", "30000000")));
        when(budgetDao.committedForYear(YEAR)).thenReturn(BigDecimal.ZERO);

        assertThatThrownBy(() -> service.updateTotal(BUDGET_ID, new BigDecimal("20000000")))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("đã chi");
        verify(budgetDao, never()).updateTotal(any(), any());
    }

    @Test
    @DisplayName("updateTotal tu choi khi chua du cho ca don da duyet chua nhan")
    void updateTotal_BelowSpentPlusCommitted_Rejected() {
        when(budgetDao.findById(BUDGET_ID))
                .thenReturn(Optional.of(budget("50000000", "10000000")));
        when(budgetDao.committedForYear(YEAR)).thenReturn(new BigDecimal("20000000"));

        assertThatThrownBy(() -> service.updateTotal(BUDGET_ID, new BigDecimal("25000000")))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("chưa nhận");
        verify(budgetDao, never()).updateTotal(any(), any());
    }

    @Test
    @DisplayName("updateTotal chap nhan muc bang dung so da chi va cam ket")
    void updateTotal_EqualToFloor_Updates() {
        when(budgetDao.findById(BUDGET_ID))
                .thenReturn(Optional.of(budget("50000000", "10000000")));
        when(budgetDao.committedForYear(YEAR)).thenReturn(new BigDecimal("5000000"));

        service.updateTotal(BUDGET_ID, new BigDecimal("15000000"));

        verify(budgetDao).updateTotal(BUDGET_ID, new BigDecimal("15000000"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    @DisplayName("updateTotal tu choi tong khong duong")
    void updateTotal_NonPositiveTotal_Rejected(String rawTotal) {
        assertThatThrownBy(() -> service.updateTotal(BUDGET_ID, new BigDecimal(rawTotal)))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("lớn hơn 0");
        verify(budgetDao, never()).updateTotal(any(), any());
    }

    @Test
    @DisplayName("updateTotal tu choi id khong ton tai")
    void updateTotal_UnknownId_Rejected() {
        when(budgetDao.findById("B404")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateTotal("B404", new BigDecimal("10000000")))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("Không tìm thấy ngân sách");
        verify(budgetDao, never()).updateTotal(any(), any());
    }

    @Test
    @DisplayName("findById bo qua id rong")
    void findById_Blank_ReturnsEmpty() {
        assertThat(service.findById("  ")).isEmpty();
        verify(budgetDao, never()).findById(any());
    }

    private static Budget budget(String total, String spent) {
        return new Budget(BUDGET_ID, YEAR, new BigDecimal(total), new BigDecimal(spent));
    }
}
