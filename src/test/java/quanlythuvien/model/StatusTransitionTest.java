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
    @DisplayName("BORROWED cannot jump straight to RETURNED")
    void borrowedCannotSkipInspection() {
        assertThat(LoanStatus.BORROWED.canTransitionTo(LoanStatus.RETURNED)).isFalse();
    }

    @Test
    @DisplayName("PENDING_INSPECTION cannot go back to BORROWED")
    void pendingInspectionCannotGoBack() {
        assertThat(LoanStatus.PENDING_INSPECTION.canTransitionTo(LoanStatus.BORROWED)).isFalse();
    }

    @Test
    @DisplayName("copy on loan moves to PENDING_INSPECTION on return request")
    void copyOnLoanMovesToPendingInspection() {
        assertThat(CopyStatus.ON_LOAN.canTransitionTo(CopyStatus.PENDING_INSPECTION)).isTrue();
    }

    @Test
    @DisplayName("inspected copy becomes RESERVED when a hold is waiting")
    void pendingInspectionCopyCanBecomeReserved() {
        assertThat(CopyStatus.PENDING_INSPECTION.canTransitionTo(CopyStatus.RESERVED)).isTrue();
        CopyStatus.PENDING_INSPECTION.requireTransitionTo(CopyStatus.RESERVED);
    }

    @Test
    @DisplayName("borrowed copy cannot become AVAILABLE before inspection")
    void onLoanCopyCannotBecomeAvailableDirectly() {
        // BORROWED is a loan state; its copy analogue is ON_LOAN.
        assertThat(CopyStatus.ON_LOAN.canTransitionTo(CopyStatus.AVAILABLE)).isFalse();
    }

    @Test
    @DisplayName("copy status labels are Vietnamese for every value")
    void copyStatusLabelsAreVietnamese() {
        assertThat(CopyStatus.AVAILABLE.getStatusLabel()).isEqualTo("Sẵn sàng");
        assertThat(CopyStatus.PENDING_INSPECTION.getStatusLabel()).isEqualTo("Chờ kiểm tra");
        assertThat(CopyStatus.ON_LOAN.getStatusLabel()).isEqualTo("Đang mượn");
        for (CopyStatus status : CopyStatus.values()) {
            assertThat(status.getStatusLabel()).isNotBlank().doesNotContain("_");
        }
    }

    @Test
    @DisplayName("same-status transition is a valid no-op")
    void selfTransitionIsNoOp() {
        assertThat(LoanStatus.BORROWED.canTransitionTo(LoanStatus.BORROWED)).isTrue();
        LoanStatus.BORROWED.requireTransitionTo(LoanStatus.BORROWED);
        assertThat(CopyStatus.DISCARDED.canTransitionTo(CopyStatus.DISCARDED)).isTrue();
        CopyStatus.DISCARDED.requireTransitionTo(CopyStatus.DISCARDED);
    }

    @Test
    @DisplayName("available copy can be sent to maintenance or discarded")
    void availableCopyCanBeMaintainedOrDiscarded() {
        assertThat(CopyStatus.AVAILABLE.canTransitionTo(CopyStatus.MAINTENANCE)).isTrue();
        assertThat(CopyStatus.AVAILABLE.canTransitionTo(CopyStatus.DISCARDED)).isTrue();
        CopyStatus.AVAILABLE.requireTransitionTo(CopyStatus.DISCARDED);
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
    }
}
