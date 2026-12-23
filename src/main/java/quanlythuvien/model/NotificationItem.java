package quanlythuvien.model;

import java.time.LocalDateTime;

/**
 * One row of a user's notification inbox, read from {@code notification_log}.
 *
 * @param id        notification primary key
 * @param eventType machine-readable event name
 * @param title     short Vietnamese heading
 * @param message   full message body
 * @param read      whether the recipient has already read it
 * @param createdAt time the notification was created
 */
public record NotificationItem(long id, String eventType, String title, String message,
                               boolean read, LocalDateTime createdAt) {

    // Bean-style getters for JSP EL 3.0 (Tomcat 8.5/9).

    /** @return notification primary key */
    public long getId() {
        return id;
    }

    /** @return machine-readable event name */
    public String getEventType() {
        return eventType;
    }

    /** @return short Vietnamese heading */
    public String getTitle() {
        return title;
    }

    /** @return full message body */
    public String getMessage() {
        return message;
    }

    /** @return whether the recipient has already read it */
    public boolean isRead() {
        return read;
    }

    /** @return time the notification was created */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
