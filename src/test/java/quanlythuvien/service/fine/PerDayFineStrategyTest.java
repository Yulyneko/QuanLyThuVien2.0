package quanlythuvien.service.fine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PerDayFineStrategy - 0.5%/day capped at document price")
class PerDayFineStrategyTest {

    private static final BigDecimal PRICE = new BigDecimal("10000");
    private static final BigDecimal ONE_DAY_FINE = new BigDecimal("50");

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
}
