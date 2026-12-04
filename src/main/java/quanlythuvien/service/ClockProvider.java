package quanlythuvien.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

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
     * Current date-time in the JVM default zone.
     *
     * @return now as a {@link LocalDateTime}
     */
    default LocalDateTime localDateTime() {
        return LocalDateTime.ofInstant(instant(), ZoneId.systemDefault());
    }

    /**
     * Current date in the JVM default zone.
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
}
