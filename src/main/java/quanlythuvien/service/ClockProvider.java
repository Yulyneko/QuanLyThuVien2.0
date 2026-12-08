package quanlythuvien.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Abstraction over the system clock so tests can inject a fixed time.
 */
@FunctionalInterface
public interface ClockProvider {

    /**
     * Current instant.
     *
     * @return now as an {@link Instant}
     */
    Instant instant();

    /**
     * Convenience alias for {@link #instant()}.
     *
     * @return now as an {@link Instant}
     */
    default Instant now() {
        return instant();
    }

    /**
     * Zone used to turn the instant into local dates. Defaults to the JVM zone;
     * {@link #of(Clock)} inherits the injected clock's zone.
     *
     * @return zone used by {@link #localDateTime()} and {@link #today()}
     */
    default ZoneId zone() {
        return ZoneId.systemDefault();
    }

    /**
     * Current date-time in {@link #zone()}.
     *
     * @return now as a {@link LocalDateTime}
     */
    default LocalDateTime localDateTime() {
        return LocalDateTime.ofInstant(instant(), zone());
    }

    /**
     * Current date in {@link #zone()}.
     *
     * @return today
     */
    default LocalDate today() {
        return localDateTime().toLocalDate();
    }

    /**
     * Production provider backed by {@link Instant#now()}.
     *
     * @return system clock provider
     */
    static ClockProvider system() {
        return Instant::now;
    }

    /**
     * Adapts a {@link Clock}, useful for fixed-clock tests.
     *
     * @param clock clock to delegate to
     * @return provider backed by {@code clock}
     */
    static ClockProvider of(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        return new ClockProvider() {
            @Override
            public Instant instant() {
                return clock.instant();
            }

            @Override
            public ZoneId zone() {
                return clock.getZone();
            }
        };
    }
}
