package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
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

    @Test
    @DisplayName("of(Clock) derives local dates from the injected clock zone")
    void fixedClockZoneIsHonoured() {
        Instant fixedInstant = Instant.parse("2026-12-06T05:00:00Z");
        ZoneId zone = ZoneOffset.ofHours(-11);
        ClockProvider provider = ClockProvider.of(Clock.fixed(fixedInstant, zone));

        assertThat(provider.zone()).isEqualTo(zone);
        assertThat(provider.localDateTime()).isEqualTo(LocalDateTime.of(2026, 12, 5, 18, 0));
        assertThat(provider.today()).isEqualTo(LocalDate.of(2026, 12, 5));
    }
}
