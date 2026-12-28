package quanlythuvien.service;

import quanlythuvien.dao.BudgetDao;
import quanlythuvien.dao.DataAccessException;
import quanlythuvien.error.LibraryException;
import quanlythuvien.model.Budget;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Validates and stores yearly budgets.
 * <p>
 * The spent amount is never edited here: only receiving a purchase order
 * debits it. Lowering the limit must still cover both the spent amount and
 * approved orders that are waiting to be received.
 * </p>
 */
public final class BudgetService {

    private static final String MISSING = "Không tìm thấy ngân sách ";
    private static final String INVALID_TOTAL = "Tổng ngân sách phải lớn hơn 0";

    private final BudgetDao budgetDao;

    /**
     * Creates the service.
     *
     * @param budgetDao budget persistence
     */
    public BudgetService(BudgetDao budgetDao) {
        this.budgetDao = Objects.requireNonNull(budgetDao, "budgetDao");
    }

    /**
     * Lists every budget.
     *
     * @return budgets ordered by fiscal year, newest first
     */
    public List<Budget> findAll() {
        return budgetDao.findAll();
    }

    /**
     * Reads one budget.
     *
     * @param id budget primary key
     * @return the budget, empty when the id is blank or unknown
     */
    public Optional<Budget> findById(String id) {
        String budgetId = trimToNull(id);
        if (budgetId == null) {
            return Optional.empty();
        }
        return budgetDao.findById(budgetId);
    }

    /**
     * Creates the budget of a year that does not have one yet.
     *
     * @param fiscalYear  budget year
     * @param totalAmount yearly limit, greater than zero
     * @return the generated budget id
     * @throws LibraryException when the year is invalid or already budgeted,
     *                          or the amount is not positive
     */
    public String create(int fiscalYear, BigDecimal totalAmount) {
        requireValidYear(fiscalYear);
        requirePositive(totalAmount);
        if (budgetDao.findByYear(fiscalYear).isPresent()) {
            throw new LibraryException("Ngân sách năm " + fiscalYear + " đã tồn tại");
        }
        return insertBudget(fiscalYear, totalAmount);
    }

    private String insertBudget(int fiscalYear, BigDecimal totalAmount) {
        try {
            return budgetDao.insert(fiscalYear, totalAmount);
        } catch (DataAccessException e) {
            if (isDuplicateYear(e)) {
                throw new LibraryException("Ngân sách năm " + fiscalYear + " đã tồn tại", e);
            }
            throw e;
        }
    }

    private static void requireValidYear(int fiscalYear) {
        if (fiscalYear <= 0) {
            throw new LibraryException("Năm ngân sách không hợp lệ");
        }
    }

    private static void requirePositive(BigDecimal totalAmount) {
        if (totalAmount == null || totalAmount.signum() <= 0) {
            throw new LibraryException(INVALID_TOTAL);
        }
    }

    /**
     * Changes the limit of an existing budget without touching its spent amount.
     *
     * @param id       budget primary key
     * @param newTotal new yearly limit, greater than zero
     * @throws LibraryException when the budget is unknown, the amount is not
     *                          positive or the limit is below spent plus
     *                          committed amounts
     */
    public void updateTotal(String id, BigDecimal newTotal) {
        String budgetId = trimToNull(id);
        if (budgetId == null) {
            throw new LibraryException("Mã ngân sách không được để trống");
        }
        requirePositive(newTotal);
        Budget current = budgetDao.findById(budgetId)
                .orElseThrow(() -> new LibraryException(MISSING + budgetId));
        BigDecimal committed = budgetDao.committedForYear(current.fiscalYear());
        BigDecimal floor = current.spentAmount()
                .add(committed == null ? BigDecimal.ZERO : committed);
        if (newTotal.compareTo(current.spentAmount()) < 0) {
            throw new LibraryException("Tổng ngân sách không được nhỏ hơn số tiền đã chi");
        }
        if (newTotal.compareTo(floor) < 0) {
            throw new LibraryException("Tổng ngân sách không được nhỏ hơn số tiền đã chi "
                    + "và các đơn đã duyệt chưa nhận");
        }
        budgetDao.updateTotal(budgetId, newTotal);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isDuplicateYear(DataAccessException failure) {
        Throwable cause = failure.getCause();
        while (cause != null) {
            if (cause instanceof SQLException) {
                String message = cause.getMessage();
                if (message != null
                        && message.toLowerCase(Locale.ROOT).contains("uq_budget_year")) {
                    return true;
                }
            }
            cause = cause.getCause();
        }
        return false;
    }
}
