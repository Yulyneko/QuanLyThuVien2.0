package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.model.Notification;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Objects;

/**
 * Writes every published notification to {@code notification_log} so the events
 * survive a restart and the librarian screens can read them.
 * <p>
 * A database failure is logged and swallowed on purpose: a notification is a
 * side effect, and it must never roll back the business transaction that
 * produced it.
 * </p>
 */
public final class NotificationLogObserver implements LibraryObserver {

    private static final Logger log = LoggerFactory.getLogger(NotificationLogObserver.class);

    private static final String INSERT =
            "INSERT INTO notification_log (event_type, target_person_id, title, message) "
                    + "VALUES (?, ?, ?, ?)";

    private static final String CHECKOUT_TITLE = "Mượn sách";
    private static final String FINE_PAID_TITLE = "Thu phạt";

    private final ConnectionProvider provider;

    /**
     * Creates the observer.
     *
     * @param provider connection source, normally the Hikari pool
     */
    public NotificationLogObserver(ConnectionProvider provider) {
        this.provider = Objects.requireNonNull(provider, "provider");
    }

    @Override
    public void onNotification(Notification notification) {
        Objects.requireNonNull(notification, "notification");
        try (Connection connection = provider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setString(1, notification.eventType());
            setTarget(statement, notification.targetPersonId());
            statement.setString(3, titleOf(notification.eventType()));
            statement.setString(4, notification.message());
            statement.executeUpdate();
        } catch (SQLException e) {
            log.warn("Không ghi được notification_log cho {}", notification.eventType(), e);
        }
    }

    private static void setTarget(PreparedStatement statement, String targetPersonId)
            throws SQLException {
        if (targetPersonId == null || targetPersonId.isBlank()) {
            statement.setNull(2, Types.VARCHAR);
        } else {
            statement.setString(2, targetPersonId.trim());
        }
    }

    /**
     * Vietnamese title shown in the notification list.
     * <p>
     * {@code event_type} stays machine-readable; {@code title} is what a
     * librarian reads, so writing the same string twice would lose information.
     * An unknown event keeps its code instead of failing the write.
     * </p>
     *
     * @param eventType machine-readable event name
     * @return human-readable title
     */
    private static String titleOf(String eventType) {
        return switch (eventType) {
            case "CHECKOUT" -> CHECKOUT_TITLE;
            case "FINE_PAID" -> FINE_PAID_TITLE;
            default -> eventType;
        };
    }
}
