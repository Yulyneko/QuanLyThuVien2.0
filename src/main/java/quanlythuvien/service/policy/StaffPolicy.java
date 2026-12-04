package quanlythuvien.service.policy;

/**
 * Policy for staff readers.
 */
public final class StaffPolicy implements BorrowPolicy {

    private static final int MAX_BOOKS = 5;
    // Nguon: task context (design doc chi chot maxBooks), xem task-4-report.md
    private static final int LOAN_DAYS = 21;

    @Override
    public int maxBooks() {
        return MAX_BOOKS;
    }

    @Override
    public int loanDays() {
        return LOAN_DAYS;
    }
}
