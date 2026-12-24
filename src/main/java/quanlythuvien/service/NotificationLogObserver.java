package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.model.Notification;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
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

    private static final String ADMIN_IDS =
            "SELECT id FROM person WHERE `role` = 'ADMIN' ORDER BY id";

    private static final String CHECKOUT_TITLE = "Mượn sách";
    private static final String FINE_PAID_TITLE = "Thu phạt";
    private static final String RETURN_INSPECTED_TITLE = "Nhận trả sách";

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
        try (Connection connection = provider.getConnection()) {
            if (Notification.ADMINS.equals(notification.targetPersonId())) {
                writeToAdmins(connection, notification);
            } else {
                insert(connection, notification, notification.targetPersonId());
            }
        } catch (SQLException e) {
            log.warn("Không ghi được notification_log cho {}", notification.eventType(), e);
        }
    }

    private static void writeToAdmins(Connection connection, Notification notification)
            throws SQLException {
        List<String> admins = adminIds(connection);
        if (admins.isEmpty()) {
            log.warn("Không có tài khoản quản trị nào để nhận thông báo {}",
                    notification.eventType());
            return;
        }
        for (String adminId : admins) {
            insert(connection, notification, adminId);
        }
    }

    private static List<String> adminIds(Connection connection) throws SQLException {
        List<String> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(ADMIN_IDS);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                ids.add(resultSet.getString(1));
            }
        }
        return ids;
    }

    private static void insert(Connection connection, Notification notification, String target)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setString(1, notification.eventType());
            setTarget(statement, target);
            statement.setString(3, titleOf(notification.eventType()));
            statement.setString(4, notification.message());
            statement.executeUpdate();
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
            case "RETURN_INSPECTED" -> RETURN_INSPECTED_TITLE;
            default -> eventType;
        };
    }
}
