package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.FakeJdbc;
import quanlythuvien.model.Notification;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * The log observer must write one row per notification and must never let a
 * database failure escape into the caller.
 */
@DisplayName("NotificationLogObserver - notification_log sink")
class NotificationLogObserverTest {

    private static final String INSERT =
            "INSERT INTO notification_log (event_type, target_person_id, title, message) "
                    + "VALUES (?, ?, ?, ?)";
    private static final Notification EVENT = new Notification("CHECKOUT", "PSN1",
            "Phiếu mượn L00000001 đã tạo cho độc giả PSN1",
            LocalDateTime.of(2026, 12, 6, 12, 0));

    @Test
    @DisplayName("publishes to notification_log with event type, title and message")
    void onNotification_InsertsRow() {
        FakeJdbc connection = FakeJdbc.create();
        FakeJdbc statement = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));

        new NotificationLogObserver(() -> connection.proxy(Connection.class)).onNotification(EVENT);

        assertThat(connection.firstArgument("prepareStatement")).isEqualTo(INSERT);
        assertThat(statement.calls("setString"))
                .extracting(args -> args[0] + "=" + args[1])
                .containsExactly("1=CHECKOUT", "2=PSN1", "3=Mượn sách", "4=" + EVENT.message());
        assertThat(statement.count("executeUpdate")).isEqualTo(1);
    }

    @Test
    @DisplayName("swallows a database failure so the business call still succeeds")
    void onNotification_DatabaseFailure_IsSwallowed() {
        NotificationLogObserver observer = new NotificationLogObserver(() -> {
            throw new SQLException("pool down");
        });

        assertThatCode(() -> observer.onNotification(EVENT)).doesNotThrowAnyException();
    }
}
