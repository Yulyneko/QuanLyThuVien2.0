package quanlythuvien.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Short message published when a library event worth notifying happens.
 *
 * @param eventType machine-readable event name, for example {@code CHECKOUT}
 * @param message   human-readable Vietnamese message
 * @param createdAt time the event happened
 */
public record Notification(String eventType, String message, LocalDateTime createdAt) {

    /**
     * Validates the required fields.
     *
     * @param eventType machine-readable event name
     * @param message   human-readable message
     * @param createdAt time the event happened
     */
    public Notification {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(createdAt, "createdAt");
    }
}
