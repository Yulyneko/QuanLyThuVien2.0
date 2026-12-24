package quanlythuvien.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Short message published when a library event worth notifying happens.
 *
 * @param eventType      machine-readable event name, for example {@code CHECKOUT}
 * @param targetPersonId recipient person id, or {@code null} for an untargeted notice
 * @param message        human-readable Vietnamese message
 * @param createdAt      time the event happened
 */
public record Notification(String eventType, String targetPersonId, String message,
                           LocalDateTime createdAt) {

    /**
     * Target reserved for a notice addressed to every administrator; the log
     * observer expands it into one row per admin account.
     */
    public static final String ADMINS = "@ADMINS";

    /**
     * Creates an untargeted notification.
     *
     * @param eventType machine-readable event name
     * @param message   human-readable message
     * @param createdAt time the event happened
     */
    public Notification(String eventType, String message, LocalDateTime createdAt) {
        this(eventType, null, message, createdAt);
    }

    /**
     * Validates the required fields.
     *
     * @param eventType      machine-readable event name
     * @param targetPersonId recipient person id, may be {@code null}
     * @param message        human-readable message
     * @param createdAt      time the event happened
     */
    public Notification {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(createdAt, "createdAt");
    }
}
