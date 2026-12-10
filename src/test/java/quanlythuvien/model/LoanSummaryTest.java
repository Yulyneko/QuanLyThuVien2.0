package quanlythuvien.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reader/librarian return button flag (R39).
 */
@DisplayName("LoanSummary - co the gui yeu cau tra")
class LoanSummaryTest {

    private static final LocalDate BORROW_DATE = LocalDate.of(2026, 12, 1);
    private static final LocalDate DUE_DATE = LocalDate.of(2026, 12, 15);

    @Test
    @DisplayName("chi BORROWED va OVERDUE moi gui duoc yeu cau tra")
    void returnable_OnlyBorrowedOrOverdue() {
        assertThat(summary(LoanStatus.BORROWED).isReturnable()).isTrue();
        assertThat(summary(LoanStatus.OVERDUE).isReturnable()).isTrue();
    }

    @Test
    @DisplayName("phieu dang cho kiem tra hoac da tra thi khong co nut tra")
    void returnable_FalseOnceInspectionStarted() {
        assertThat(summary(LoanStatus.PENDING_INSPECTION).isReturnable()).isFalse();
        assertThat(summary(LoanStatus.RETURNED).isReturnable()).isFalse();
    }

    private static LoanSummary summary(LoanStatus status) {
        return new LoanSummary("L1", "PSN1", "Nguyen Van A", "CARD-1", "CP1", "BC-1",
                "Java", BORROW_DATE, DUE_DATE, null, status);
    }
}
