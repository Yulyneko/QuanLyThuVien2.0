package quanlythuvien.service.policy;

/**
 * Policy for student readers.
 */
public final class StudentPolicy implements BorrowPolicy {

    private static final int MAX_BOOKS = 3;
    // Nguon: task context (design doc chi chot maxBooks), xem task-4-report.md
    private static final int LOAN_DAYS = 14;
    // BR-11: sinh vien duoc gia han 2 lan
    private static final int MAX_RENEWALS = 2;

    @Override
    public int maxBooks() {
        return MAX_BOOKS;
    }

    @Override
    public int loanDays() {
        return LOAN_DAYS;
    }

    @Override
    public int maxRenewals() {
        return MAX_RENEWALS;
    }
}
