package quanlythuvien.service.fine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PerDayFineStrategy - 0.5%/day capped at document price")
class PerDayFineStrategyTest {

    private static final BigDecimal PRICE = new BigDecimal("10000");
    private static final BigDecimal ONE_DAY_FINE = new BigDecimal("50");
    private static final BigDecimal PRICE_300 = new BigDecimal("300");
    private static final BigDecimal PRICE_101 = new BigDecimal("101");
    private static final BigDecimal PRICE_10 = new BigDecimal("10");
    private static final BigDecimal PRICE_10_50 = new BigDecimal("10.50");
    private static final BigDecimal NEGATIVE_PRICE = new BigDecimal("-1");
    private static final BigDecimal EXPECTED_2 = new BigDecimal("2");
    private static final BigDecimal EXPECTED_1 = new BigDecimal("1");
    private static final BigDecimal EXPECTED_10 = new BigDecimal("10");

    private final FineStrategy strategy = new PerDayFineStrategy();

    @Test
    @DisplayName("10.000 dong one day late costs 50 dong")
    void oneDayLate() {
        BigDecimal fine = strategy.calculate(PRICE, 1);

        assertThat(fine).isEqualByComparingTo(ONE_DAY_FINE);
        assertThat(fine.scale()).isZero();
    }

    @Test
    @DisplayName("400 days late is capped at 100% of the price")
    void capAtPrice() {
        BigDecimal fine = strategy.calculate(PRICE, 400);

        assertThat(fine).isEqualByComparingTo(PRICE);
    }

    @Test
    @DisplayName("zero days late means no fine")
    void zeroDaysLate() {
        BigDecimal fine = strategy.calculate(PRICE, 0);

        assertThat(fine).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("rounds HALF_UP to whole dong: 300 dong one day late costs 2 dong, not 1")
    void roundsHalfUp() {
        assertThat(strategy.calculate(PRICE_300, 1)).isEqualByComparingTo(EXPECTED_2);
    }

    @Test
    @DisplayName("101 dong one day late rounds to 1 dong")
    void roundsUpAtHalf() {
        assertThat(strategy.calculate(PRICE_101, 1)).isEqualByComparingTo(EXPECTED_1);
    }

    @Test
    @DisplayName("negative days late means no fine")
    void negativeDaysLate() {
        assertThat(strategy.calculate(PRICE_10, -5)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("negative price is rejected")
    void negativePriceRejected() {
        assertThatThrownBy(() -> strategy.calculate(NEGATIVE_PRICE, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("cap uses the price floored to whole dong: 10.50 dong caps at 10, not 11")
    void capWithCents() {
        assertThat(strategy.calculate(PRICE_10_50, 400)).isEqualByComparingTo(EXPECTED_10);
    }
}
