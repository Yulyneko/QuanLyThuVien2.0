package quanlythuvien.service.policy;

/**
 * Policy for student readers.
 */
public final class StudentPolicy implements BorrowPolicy {

    private static final int MAX_BOOKS = 3;
    // Nguon: task context (design doc chi chot maxBooks), xem task-4-report.md
    private static final int LOAN_DAYS = 14;

    @Override
    public int maxBooks() {
        return MAX_BOOKS;
    }

    @Override
    public int loanDays() {
        return LOAN_DAYS;
    }
}
