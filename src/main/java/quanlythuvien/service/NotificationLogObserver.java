package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.model.Notification;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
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
            "INSERT INTO notification_log (event_type, title, message) VALUES (?, ?, ?)";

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
            statement.setString(2, notification.eventType());
            statement.setString(3, notification.message());
            statement.executeUpdate();
        } catch (SQLException e) {
            log.warn("Không ghi được notification_log cho {}", notification.eventType(), e);
        }
    }
}
