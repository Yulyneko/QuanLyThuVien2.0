package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ClockProvider - injectable clock")
class ClockProviderTest {

    @Test
    @DisplayName("of(Clock) honours a fixed clock")
    void fixedClockIsHonoured() {
        Instant fixedInstant = Instant.parse("2026-12-04T03:00:00Z");
        ClockProvider provider = ClockProvider.of(Clock.fixed(fixedInstant, ZoneOffset.UTC));

        assertThat(provider.instant()).isEqualTo(fixedInstant);
        assertThat(provider.now()).isEqualTo(fixedInstant);
    }
}
