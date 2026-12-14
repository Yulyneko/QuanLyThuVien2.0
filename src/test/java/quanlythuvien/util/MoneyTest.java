package quanlythuvien.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dong has no subunit, so amounts must be shown as whole numbers with digit
 * groups separated by one space: {@code 1 200 000}, never {@code 1200000.00}.
 */
@DisplayName("Money - Vietnamese dong formatting")
class MoneyTest {

    private static final String SPACE = "\u00A0";

    @Test
    @DisplayName("leaves amounts below one thousand unchanged")
    void formatsSmallAmount() {
        assertThat(Money.format(new BigDecimal("500"))).isEqualTo("500");
        assertThat(Money.format(new BigDecimal("0"))).isEqualTo("0");
    }

    @Test
    @DisplayName("groups thousands with a space")
    void formatsGroupedAmount() {
        assertThat(Money.format(new BigDecimal("50000"))).isEqualTo("50" + SPACE + "000");
        assertThat(Money.format(new BigDecimal("1200000"))).isEqualTo("1" + SPACE + "200" + SPACE + "000");
        assertThat(Money.format(new BigDecimal("1234567890")))
                .isEqualTo("1" + SPACE + "234" + SPACE + "567" + SPACE + "890");
    }

    @Test
    @DisplayName("drops the decimal part instead of showing .00")
    void dropsDecimals() {
        assertThat(Money.format(new BigDecimal("900000.00"))).isEqualTo("900" + SPACE + "000");
        assertThat(Money.format(new BigDecimal("1234.40"))).isEqualTo("1" + SPACE + "234");
        assertThat(Money.format(new BigDecimal("1234.50"))).isEqualTo("1" + SPACE + "235");
    }

    @Test
    @DisplayName("keeps the sign of a negative amount")
    void formatsNegativeAmount() {
        assertThat(Money.format(new BigDecimal("-50000"))).isEqualTo("-50" + SPACE + "000");
    }

    @Test
    @DisplayName("treats a missing amount as zero")
    void formatsNullAsZero() {
        assertThat(Money.format(null)).isEqualTo("0");
    }
}
