package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.FakeJdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Password change rules: length, difference from the current password, proof
 * of the current password, and one row updated.
 */
@DisplayName("PasswordService - self-service password change")
class PasswordServiceTest {

    private static final String PERSON_ID = "PSN1";
    private static final String SELECT_HASH = "SELECT password_hash FROM person WHERE id = ?";
    private static final String UPDATE_HASH = "UPDATE person SET password_hash = ? WHERE id = ?";
    private static final String STORED = "stored-hash";

    @Test
    @DisplayName("rejects a new password shorter than the minimum")
    void change_ShortPassword_IsRejected() {
        PasswordService service = new PasswordService(() -> null, new StubAuth("old-secret"));

        assertThatThrownBy(() -> service.change(PERSON_ID, "old-secret", "short"))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("ít nhất 8 ký tự");
    }

    @Test
    @DisplayName("rejects a new password equal to the current one")
    void change_SamePassword_IsRejected() {
        PasswordService service = new PasswordService(() -> null, new StubAuth("old-secret"));

        assertThatThrownBy(() -> service.change(PERSON_ID, "old-secret", "old-secret"))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("phải khác");
    }

    @Test
    @DisplayName("rejects a blank current password before touching the database")
    void change_BlankCurrent_IsRejected() {
        PasswordService service = new PasswordService(() -> {
            throw new AssertionError("must not open a connection");
        }, new StubAuth("old-secret"));

        assertThatThrownBy(() -> service.change(PERSON_ID, " ", "new-secret-1"))
                .isInstanceOf(LibraryException.class)
                .hasMessageContaining("mật khẩu hiện tại");
    }

    @Test
    @DisplayName("rejects a wrong current password and leaves the hash untouched")
    void change_WrongCurrent_IsRejected() {
        FakeJdbc connection = readingConnection();

        PasswordService service = new PasswordService(() -> connection.proxy(Connection.class),
                new StubAuth("another-secret"));

        assertThatThrownBy(() -> service.change(PERSON_ID, "wrong-secret", "new-secret-1"))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Mật khẩu hiện tại không đúng");
        assertThat(connection.calls("prepareStatement"))
                .extracting(args -> args[0])
                .containsExactly(SELECT_HASH);
    }

    @Test
    @DisplayName("stores a new hash when the current password matches")
    void change_CorrectCurrent_StoresNewHash() {
        FakeJdbc select = FakeJdbc.create();
        FakeJdbc update = FakeJdbc.create();
        FakeJdbc audit = FakeJdbc.create();
        FakeJdbc resultSet = FakeJdbc.create();
        resultSet.result("next", Boolean.TRUE);
        resultSet.result("getString", STORED);
        select.result("executeQuery", resultSet.proxy(ResultSet.class));
        update.result("executeUpdate", 1);
        FakeJdbc connection = FakeJdbc.create();
        connection.on("prepareStatement", args -> {
            if (SELECT_HASH.equals(args[0])) {
                return select.proxy(PreparedStatement.class);
            }
            return UPDATE_HASH.equals(args[0])
                    ? update.proxy(PreparedStatement.class)
                    : audit.proxy(PreparedStatement.class);
        });

        new PasswordService(() -> connection.proxy(Connection.class), new StubAuth("old-secret"))
                .change(PERSON_ID, "old-secret", "new-secret-1");

        assertThat(update.calls("setString"))
                .extracting(args -> args[0] + "=" + args[1])
                .containsExactly("1=hashed:new-secret-1", "2=" + PERSON_ID);
        assertThat(update.count("executeUpdate")).isEqualTo(1);
    }

    private static FakeJdbc readingConnection() {
        FakeJdbc resultSet = FakeJdbc.create();
        resultSet.result("next", Boolean.TRUE);
        resultSet.result("getString", STORED);
        FakeJdbc select = FakeJdbc.create();
        select.result("executeQuery", resultSet.proxy(ResultSet.class));
        FakeJdbc connection = FakeJdbc.create();
        connection.result("prepareStatement", select.proxy(PreparedStatement.class));
        return connection;
    }

    /**
     * Deterministic hasher; the real PBKDF2 loop would slow the suite down.
     */
    private static final class StubAuth extends AuthService {

        private final String expected;

        StubAuth(String expected) {
            this.expected = expected;
        }

        @Override
        public boolean verifyPassword(String storedHash, String rawPassword) {
            return expected.equals(rawPassword) && storedHash != null && !storedHash.isBlank();
        }

        @Override
        public String hashPassword(String rawPassword) {
            return "hashed:" + (rawPassword == null ? "" : rawPassword);
        }
    }
}
