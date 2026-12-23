package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.NotificationItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("JdbcNotificationDao - per-recipient inbox query")
class JdbcNotificationDaoTest {

    private static final String READER_ID = "P002";
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 20, 9, 30);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcNotificationDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcNotificationDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("byRecipient maps the row and filters by target_person_id")
    void byRecipient_MapsRow() throws Exception {
        resultSet.on("next", args -> resultSet.count("next") == 1);
        resultSet.result("getLong", 9L);
        resultSet.sequence("getString", "RESERVATION_READY", "Đặt trước sẵn sàng",
                "Đặt trước R001 được giữ 72 giờ");
        resultSet.result("getBoolean", false);
        resultSet.result("getObject", CREATED);

        List<NotificationItem> items = dao.byRecipient(READER_ID, 50);

        assertThat(items).containsExactly(new NotificationItem(9L, "RESERVATION_READY",
                "Đặt trước sẵn sàng", "Đặt trước R001 được giữ 72 giờ", false, CREATED));
        assertThat(preparedSql()).containsExactly(
                "SELECT id, event_type, title, message, is_read, created_at "
                        + "FROM notification_log "
                        + "WHERE target_person_id = ? "
                        + "ORDER BY created_at DESC, id DESC "
                        + "LIMIT ?");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
        assertThat(statement.calls("setInt").get(0)).containsExactly(2, 50);
    }

    @Test
    @DisplayName("blank recipient or non-positive limit returns empty without querying")
    void byRecipient_BlankArguments_ReturnEmpty() {
        assertThat(dao.byRecipient("  ", 10)).isEmpty();
        assertThat(dao.byRecipient(READER_ID, 0)).isEmpty();
        assertThat(connection.count("prepareStatement")).isZero();
    }

    @Test
    @DisplayName("SQL failure is wrapped in DataAccessException")
    void byRecipient_SqlFailure_IsWrapped() throws Exception {
        statement.failWith("executeQuery", new SQLException("boom"));

        assertThatThrownBy(() -> dao.byRecipient(READER_ID, 10))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("countUnread counts only unread rows for one recipient")
    void countUnread_ReturnsUnreadCount() throws Exception {
        resultSet.on("next", args -> resultSet.count("next") == 1);
        resultSet.result("getInt", 3);

        assertThat(dao.countUnread(READER_ID)).isEqualTo(3);
        assertThat(preparedSql()).containsExactly(
                "SELECT COUNT(*) FROM notification_log "
                        + "WHERE target_person_id = ? AND is_read = FALSE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("markAllRead updates unread rows and returns the changed count")
    void markAllRead_UpdatesUnreadRows() throws Exception {
        statement.result("executeUpdate", 2);

        assertThat(dao.markAllRead(READER_ID)).isEqualTo(2);
        assertThat(preparedSql()).containsExactly(
                "UPDATE notification_log SET is_read = TRUE, read_at = CURRENT_TIMESTAMP "
                        + "WHERE target_person_id = ? AND is_read = FALSE");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("blank recipient has no unread rows and marks nothing")
    void unreadMethods_BlankRecipient_ReturnZero() {
        assertThat(dao.countUnread("  ")).isZero();
        assertThat(dao.markAllRead(null)).isZero();
        assertThat(connection.count("prepareStatement")).isZero();
    }

    @Test
    @DisplayName("markAllRead SQL failure is wrapped in DataAccessException")
    void markAllRead_SqlFailure_IsWrapped() {
        statement.failWith("executeUpdate", new SQLException("boom"));

        assertThatThrownBy(() -> dao.markAllRead(READER_ID))
                .isInstanceOf(DataAccessException.class);
    }

    private List<String> preparedSql() throws Exception {
        List<String> sql = new java.util.ArrayList<>();
        for (Object[] call : connection.calls("prepareStatement")) {
            sql.add((String) call[0]);
        }
        return sql;
    }
}
