package quanlythuvien.dao;

import quanlythuvien.model.Budget;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Persistence for the yearly {@code budget} table.
 */
public interface BudgetDao {

    /**
     * Lists every budget, newest fiscal year first.
     *
     * @return all budgets
     */
    List<Budget> findAll();

    /**
     * Reads one budget by primary key.
     *
     * @param id budget primary key
     * @return the budget, empty when the id is unknown
     */
    Optional<Budget> findById(String id);

    /**
     * Reads the budget of one year.
     *
     * @param fiscalYear budget year
     * @return the budget, empty when the year has no row
     */
    Optional<Budget> findByYear(int fiscalYear);

    /**
     * Inserts a budget with zero spent amount.
     *
     * @param fiscalYear  budget year
     * @param totalAmount yearly limit
     * @return the generated budget id
     */
    String insert(int fiscalYear, BigDecimal totalAmount);

    /**
     * Changes only the yearly limit; {@code spent_amount} is left untouched.
     *
     * @param id       budget primary key
     * @param newTotal new yearly limit
     */
    void updateTotal(String id, BigDecimal newTotal);

    /**
     * Sums approved orders that are not received yet for one year.
     *
     * @param fiscalYear budget year
     * @return committed amount, zero when there is none
     */
    BigDecimal committedForYear(int fiscalYear);
}
