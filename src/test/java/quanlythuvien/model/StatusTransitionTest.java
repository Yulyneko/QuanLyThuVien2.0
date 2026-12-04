package quanlythuvien.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Domain enums - values and lifecycle transitions")
class StatusTransitionTest {

    @Test
    @DisplayName("BORROWED can move to PENDING_INSPECTION")
    void borrowedCanMoveToPendingInspection() {
        assertThat(LoanStatus.BORROWED.canTransitionTo(LoanStatus.PENDING_INSPECTION)).isTrue();
        LoanStatus.BORROWED.requireTransitionTo(LoanStatus.PENDING_INSPECTION);
    }

    @Test
    @DisplayName("RETURNED cannot move back to BORROWED and reports the failure")
    void returnedCannotMoveBackToBorrowed() {
        assertThat(LoanStatus.RETURNED.canTransitionTo(LoanStatus.BORROWED)).isFalse();
        assertThatThrownBy(() -> LoanStatus.RETURNED.requireTransitionTo(LoanStatus.BORROWED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("RETURNED")
                .hasMessageContaining("BORROWED");
    }

    @Test
    @DisplayName("copy on loan moves to PENDING_INSPECTION on return request")
    void copyOnLoanMovesToPendingInspection() {
        assertThat(CopyStatus.ON_LOAN.canTransitionTo(CopyStatus.PENDING_INSPECTION)).isTrue();
    }

    @Test
    @DisplayName("discarded copy is terminal")
    void discardedCopyIsTerminal() {
        assertThat(CopyStatus.DISCARDED.canTransitionTo(CopyStatus.AVAILABLE)).isFalse();
        assertThatThrownBy(() -> CopyStatus.DISCARDED.requireTransitionTo(CopyStatus.AVAILABLE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DISCARDED");
    }

    @Test
    @DisplayName("enum values mirror the database schema")
    void enumValuesMirrorSchema() {
        assertThat(Role.values()).containsExactly(Role.ADMIN, Role.LIBRARIAN, Role.READER);
        assertThat(FineType.values()).containsExactly(FineType.OVERDUE, FineType.DAMAGE, FineType.LOST);
        assertThat(CopyStatus.values()).containsExactly(
                CopyStatus.AVAILABLE,
                CopyStatus.RESERVED,
                CopyStatus.ON_LOAN,
                CopyStatus.PENDING_INSPECTION,
                CopyStatus.DAMAGED,
                CopyStatus.LOST,
                CopyStatus.MAINTENANCE,
                CopyStatus.DISCARDED);
        assertThat(LoanStatus.values()).containsExactly(
                LoanStatus.BORROWED,
                LoanStatus.OVERDUE,
                LoanStatus.PENDING_INSPECTION,
                LoanStatus.RETURNED,
                LoanStatus.LOST);
        assertThat(PurchaseState.values()).containsExactly(
                PurchaseState.DRAFT,
                PurchaseState.SUBMITTED,
                PurchaseState.APPROVED,
                PurchaseState.RECEIVED,
                PurchaseState.CANCELLED);
        assertThat(QrPurpose.values()).containsExactly(QrPurpose.LOGIN, QrPurpose.CHECKOUT);
    }
}
