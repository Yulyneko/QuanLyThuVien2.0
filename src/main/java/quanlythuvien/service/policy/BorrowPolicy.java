package quanlythuvien.service.policy;

/**
 * Loan limits for one reader category.
 */
public interface BorrowPolicy {

    /**
     * Maximum number of books a reader may hold at once.
     *
     * @return book limit
     */
    int maxBooks();

    /**
     * Default loan length in days.
     *
     * @return loan days
     */
    int loanDays();

    /**
     * Number of times a loan may be extended (BR-11).
     *
     * @return renewal limit
     */
    int maxRenewals();
}
