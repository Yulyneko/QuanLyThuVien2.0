package quanlythuvien.service;

import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.dao.DataAccessException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Self-service password change for a signed-in person.
 * <p>
 * The current password is verified against the stored PBKDF2 hash before the
 * new one is written, so possession of a live session is not enough to take
 * over an account. Rules are checked before any database access.
 * </p>
 */
public class PasswordService {

    /** Minimum length accepted for a new password. */
    static final int MIN_LENGTH = 8;

    private static final String SELECT_HASH = "SELECT password_hash FROM person WHERE id = ?";
    private static final String UPDATE_HASH = "UPDATE person SET password_hash = ? WHERE id = ?";

    private final ConnectionProvider provider;
    private final AuthService authService;

    /**
     * Creates the service.
     *
     * @param provider    connection source, normally the Hikari pool
     * @param authService hashing and verification helper
     */
    public PasswordService(ConnectionProvider provider, AuthService authService) {
        this.provider = Objects.requireNonNull(provider, "provider");
        this.authService = Objects.requireNonNull(authService, "authService");
    }

    /**
     * Replaces the password of one account.
     *
     * @param personId        account primary key
     * @param currentPassword password in use today
     * @param newPassword     password to store
     * @throws LibraryException  when a rule is broken or the current password
     *                           does not match
     * @throws DataAccessException when the database fails
     */
    public void change(String personId, String currentPassword, String newPassword) {
        String id = required(personId, "Thiếu mã tài khoản");
        String current = required(currentPassword, "Nhập mật khẩu hiện tại");
        String next = required(newPassword, "Nhập mật khẩu mới");
        if (next.length() < MIN_LENGTH) {
            throw new LibraryException("Mật khẩu mới phải có ít nhất " + MIN_LENGTH + " ký tự");
        }
        if (next.equals(current)) {
            throw new LibraryException("Mật khẩu mới phải khác mật khẩu hiện tại");
        }
        try (Connection connection = provider.getConnection()) {
            String stored = readHash(connection, id);
            if (stored == null) {
                throw new LibraryException("Không tìm thấy tài khoản");
            }
            if (!authService.verifyPassword(stored, current)) {
                throw new LibraryException("Mật khẩu hiện tại không đúng");
            }
            writeHash(connection, id, authService.hashPassword(next));
        } catch (SQLException e) {
            throw new DataAccessException("Không đổi được mật khẩu", e);
        }
    }

    private static String readHash(Connection connection, String personId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_HASH)) {
            statement.setString(1, personId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getString("password_hash") : null;
            }
        }
    }

    private static void writeHash(Connection connection, String personId, String hash)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_HASH)) {
            statement.setString(1, hash);
            statement.setString(2, personId);
            if (statement.executeUpdate() != 1) {
                throw new LibraryException("Không cập nhật được mật khẩu");
            }
        }
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new LibraryException(message);
        }
        return value.trim();
    }
}
