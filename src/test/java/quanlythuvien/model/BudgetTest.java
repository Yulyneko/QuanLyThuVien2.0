package quanlythuvien.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Budget - ty le da chi")
class BudgetTest {

    private static Budget budget(String total, String spent) {
        return new Budget("B001", 2026, new BigDecimal(total), new BigDecimal(spent));
    }

    @Test
    @DisplayName("lam tron ty le da chi den phan tram nguyen")
    void spentPercent_RoundsToWholePercent() {
        assertThat(budget("100000000", "25000000").getSpentPercent()).isEqualTo(25);
        assertThat(budget("100", "2").getSpentPercent()).isEqualTo(2);
        assertThat(budget("3", "2").getSpentPercent()).isEqualTo(67);
    }

    @Test
    @DisplayName("cho phep ty le vuot 100 khi du lieu bat thuong")
    void spentPercent_OverLimit_NotClamped() {
        assertThat(budget("100", "120").getSpentPercent()).isEqualTo(120);
    }

    @Test
    @DisplayName("tong khong duong tra ve 0")
    void spentPercent_NonPositiveTotal_ReturnsZero() {
        assertThat(budget("0", "10").getSpentPercent()).isZero();
        assertThat(budget("-5", "10").getSpentPercent()).isZero();
    }
}
