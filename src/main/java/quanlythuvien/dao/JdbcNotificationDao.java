package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.NotificationItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * JDBC implementation of {@link NotificationDao} reading and updating the
 * per-user inbox ordered by creation time.
 */
public final class JdbcNotificationDao implements NotificationDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcNotificationDao.class);

    private static final String BY_RECIPIENT =
            "SELECT id, event_type, title, message, is_read, created_at "
                    + "FROM notification_log "
                    + "WHERE target_person_id = ? "
                    + "ORDER BY created_at DESC, id DESC "
                    + "LIMIT ?";

    private static final String COUNT_UNREAD =
            "SELECT COUNT(*) FROM notification_log "
                    + "WHERE target_person_id = ? AND is_read = FALSE";

    private static final String MARK_ALL_READ =
            "UPDATE notification_log SET is_read = TRUE, read_at = CURRENT_TIMESTAMP "
                    + "WHERE target_person_id = ? AND is_read = FALSE";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcNotificationDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public List<NotificationItem> byRecipient(String personId, int limit) {
        if (personId == null || personId.isBlank() || limit <= 0) {
            return List.of();
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(BY_RECIPIENT)) {
            statement.setString(1, personId.trim());
            statement.setInt(2, limit);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<NotificationItem> items = new ArrayList<>();
                while (resultSet.next()) {
                    items.add(new NotificationItem(
                            resultSet.getLong("id"),
                            resultSet.getString("event_type"),
                            textOrEmpty(resultSet.getString("title")),
                            textOrEmpty(resultSet.getString("message")),
                            resultSet.getBoolean("is_read"),
                            resultSet.getObject("created_at", LocalDateTime.class)));
                }
                return items;
            }
        } catch (SQLException e) {
            log.warn("Không đọc được thông báo của {}", personId, e);
            throw new DataAccessException("Không tải được danh sách thông báo", e);
        }
    }

    @Override
    public int countUnread(String personId) {
        if (personId == null || personId.isBlank()) {
            return 0;
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_UNREAD)) {
            statement.setString(1, personId.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        } catch (SQLException e) {
            log.warn("Không đếm được thông báo chưa đọc của {}", personId, e);
            throw new DataAccessException("Không đếm được thông báo chưa đọc", e);
        }
    }

    @Override
    public int markAllRead(String personId) {
        if (personId == null || personId.isBlank()) {
            return 0;
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(MARK_ALL_READ)) {
            statement.setString(1, personId.trim());
            return statement.executeUpdate();
        } catch (SQLException e) {
            log.warn("Không đánh dấu đã đọc được thông báo của {}", personId, e);
            throw new DataAccessException("Không đánh dấu đã đọc thông báo", e);
        }
    }

    private static String textOrEmpty(String value) {
        return value == null ? "" : value;
    }
}
