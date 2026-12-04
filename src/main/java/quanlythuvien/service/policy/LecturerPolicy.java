package quanlythuvien.service.policy;

/**
 * Policy for lecturer readers.
 */
public final class LecturerPolicy implements BorrowPolicy {

    private static final int MAX_BOOKS = 10;
    // Nguon: task context (design doc chi chot maxBooks), xem task-4-report.md
    private static final int LOAN_DAYS = 30;

    @Override
    public int maxBooks() {
        return MAX_BOOKS;
    }

    @Override
    public int loanDays() {
        return LOAN_DAYS;
    }
}
