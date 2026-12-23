package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.ConnectionProvider;
import quanlythuvien.model.Role;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Authentication Service - Login with PBKDF2 password hashing.
 * <p>
 * Password hashing runs outside the database connection so a slow hash never
 * holds a pooled connection. A missing, inactive or locked account still pays
 * for one dummy PBKDF2 verification, which keeps the failure time close to a
 * wrong password and makes username enumeration by timing harder. Login
 * outcomes are logged via SLF4J and failures are explicit instead of being
 * swallowed.
 * </p>
 */
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    // SQL Queries
    private static final String FIND_USER = """
            SELECT p.id, p.username, p.password_hash, p.full_name, p.`role`, p.person_type,
                   p.failed_login_count, p.locked_until, rd.active
            FROM person p
            LEFT JOIN reader_detail rd ON rd.person_id = p.id
            WHERE p.username = ?
            """;

    // ADMIN accounts still count failures and log them, but are never locked
    // out by failed logins (locked_until is cleared to NULL).
    private static final String MARK_FAILED = """
            UPDATE person
            SET failed_login_count = failed_login_count + 1,
                locked_until = CASE WHEN `role` = 'ADMIN' THEN NULL
                                    WHEN failed_login_count + 1 >= 5
                                    THEN ? ELSE locked_until END
            WHERE id = ?
            """;

    private static final String RESET_FAILED = """
            UPDATE person SET failed_login_count = 0, locked_until = NULL WHERE id = ?
            """;

    private static final String UNLOCK_EXPIRED = "CALL sp_unlock_expired_accounts()";

    // Valid PBKDF2 hash used only to spend the same CPU time on unknown accounts.
    private static final String DUMMY_HASH = "pbkdf2_sha256$600000$"
            + "dHV2aWVuLWR1bW15LXNhbHQ=$VRlqmim4gtqqm+CMm7iKL2Ln30SrYwXm8bHTJ0WlnPg=";

    private static final long LOCK_MINUTES = 15;

    private final ConnectionProvider connectionProvider;
    private final ClockProvider clock;

    /**
     * Creates the service with an injected connection source and the system
     * clock.
     *
     * @param connectionProvider source of JDBC connections
     */
    public AuthService(ConnectionProvider connectionProvider) {
        this(connectionProvider, ClockProvider.system());
    }

    /**
     * Creates the service with an injected connection source and clock.
     *
     * @param connectionProvider source of JDBC connections
     * @param clock              clock used to compare lock timestamps
     */
    public AuthService(ConnectionProvider connectionProvider, ClockProvider clock) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Login result with user identity.
     */
    public record LoginResult(
            String id,
            String username,
            String fullName,
            String role,
            String personType
    ) {}

    /**
     * Authenticate user with username and password.
     *
     * @param username Username (non-null, non-blank)
     * @param password Raw password (non-null)
     * @return LoginResult on success, null on failure (check logs for reason)
     * @throws IllegalArgumentException if username is null/blank or password is null
     */
    public LoginResult login(String username, String password) {
        validateCredentials(username, password);

        // Auto-unlock expired accounts
        unlockExpiredAccounts();

        try {
            UserRow user = findUser(username);
            if (user == null) {
                verifyDummy(password);
                log.debug("Login failed: user not found - {}", username);
                return null;
            }
            if (!user.readerActive()) {
                verifyDummy(password);
                log.warn("Login failed: reader inactive - {}", username);
                return null;
            }
            if (!isAdmin(user.role()) && isAccountLocked(user.lockedUntil())) {
                verifyDummy(password);
                log.warn("Login failed: account locked - {}", username);
                return null;
            }
            if (!verifyPassword(user.passwordHash(), password)) {
                markFailedLogin(user.id());
                if (isAdmin(user.role())) {
                    log.warn("Login failed: invalid password - {} (ADMIN accounts are not locked)",
                            username);
                } else {
                    log.debug("Login failed: invalid password - {}", username);
                }
                return null;
            }
            resetFailedAttempts(user.id());
            return new LoginResult(
                    user.id(),
                    user.username(),
                    user.fullName(),
                    user.role(),
                    user.personType()
            );
        } catch (SQLException e) {
            log.error("Database connection failed during login", e);
            return null;
        }
    }

    private void validateCredentials(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username cannot be null or blank");
        }
        if (password == null) {
            throw new IllegalArgumentException("Password cannot be null");
        }
    }

    private void unlockExpiredAccounts() {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(UNLOCK_EXPIRED)) {
            ps.execute();
        } catch (SQLException e) {
            log.warn("Failed to unlock expired accounts", e);
        }
    }

    private UserRow findUser(String username) throws SQLException {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_USER)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                boolean active = rs.getBoolean("active");
                boolean readerActive = rs.wasNull() || active;
                return new UserRow(
                        rs.getString("id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getString("role"),
                        rs.getString("person_type"),
                        rs.getString("password_hash"),
                        readerActive,
                        rs.getObject("locked_until", LocalDateTime.class)
                );
            }
        }
    }

    private boolean isAccountLocked(LocalDateTime lockedUntil) {
        return lockedUntil != null && lockedUntil.isAfter(clock.localDateTime());
    }

    private static boolean isAdmin(String role) {
        return Role.ADMIN.name().equals(role);
    }

    private static void verifyDummy(String password) {
        PasswordHasher.verify(DUMMY_HASH, password);
    }

    private void markFailedLogin(String userId) throws SQLException {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(MARK_FAILED)) {
            ps.setObject(1, clock.localDateTime().plusMinutes(LOCK_MINUTES));
            ps.setString(2, userId);
            ps.executeUpdate();
        }
    }

    private void resetFailedAttempts(String userId) throws SQLException {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(RESET_FAILED)) {
            ps.setString(1, userId);
            ps.executeUpdate();
        }
    }

    /**
     * Hashes a raw password using PBKDF2.
     *
     * @param rawPassword raw password, must not be null
     * @return formatted hash: pbkdf2_sha256$iterations$saltB64$hashB64
     * @throws IllegalArgumentException when the raw password is null
     */
    public String hashPassword(String rawPassword) {
        return PasswordHasher.hash(rawPassword);
    }

    /**
     * Verifies a raw password against a stored hash.
     *
     * @param storedHash  hash from the database
     * @param rawPassword raw password to verify
     * @return true when it matches
     */
    public boolean verifyPassword(String storedHash, String rawPassword) {
        return PasswordHasher.verify(storedHash, rawPassword);
    }

    private record UserRow(
            String id,
            String username,
            String fullName,
            String role,
            String personType,
            String passwordHash,
            boolean readerActive,
            LocalDateTime lockedUntil
    ) {
    }
}
