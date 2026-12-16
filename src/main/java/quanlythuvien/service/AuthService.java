package quanlythuvien.service;

import quanlythuvien.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * Authentication Service - Login with PBKDF2 password hashing.
 * <p>
 * Anti-Slop Rules applied:
 * - Rule #3: Plan before build - clear method contracts
 * - Rule #6: Let agents test - pure functions for hashing, testable login logic
 * - Rule #7: Fight slop with lint - no System.out, use SLF4J
 * - Rule #12: Human review matters - explicit null handling, no silent failures
 * </p>
 */
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    // PBKDF2 Constants
    private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int PBKDF2_ITERATIONS = 600_000; // OWASP 2024 recommendation
    private static final int PBKDF2_KEY_LENGTH = 256;
    private static final int SALT_LENGTH = 16;
    private static final String HASH_FORMAT = "pbkdf2_sha256$%d$%s$%s";

    // HASH_FORMAT layout: pbkdf2_sha256$iterations$saltB64$hashB64
    private static final int PBKDF2_PART_COUNT = 4;
    private static final int PBKDF2_ITERATIONS_INDEX = 1;
    private static final int PBKDF2_SALT_INDEX = 2;
    private static final int PBKDF2_HASH_INDEX = 3;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    // SQL Queries
    private static final String FIND_USER = """
            SELECT p.id, p.username, p.password_hash, p.full_name, p.`role`, p.person_type,
                   p.failed_login_count, p.locked_until, rd.active
            FROM person p
            LEFT JOIN reader_detail rd ON rd.person_id = p.id
            WHERE p.username = ?
            """;

    private static final String MARK_FAILED = """
            UPDATE person
            SET failed_login_count = failed_login_count + 1,
                locked_until = CASE WHEN failed_login_count + 1 >= 5
                                    THEN DATE_ADD(NOW(), INTERVAL 15 MINUTE)
                                    ELSE locked_until END
            WHERE id = ?
            """;

    private static final String RESET_FAILED = """
            UPDATE person SET failed_login_count = 0, locked_until = NULL WHERE id = ?
            """;

    private static final String UNLOCK_EXPIRED = "CALL sp_unlock_expired_accounts()";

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

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            return authenticateUser(conn, username, password);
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
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(UNLOCK_EXPIRED)) {
            ps.execute();
        } catch (SQLException e) {
            log.warn("Failed to unlock expired accounts", e);
        }
    }

    private LoginResult authenticateUser(Connection conn, String username, String password) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(FIND_USER)) {
            ps.setString(1, username);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    log.debug("Login failed: user not found - {}", username);
                    return null;
                }

                String id = rs.getString("id");

                // Check reader active status
                if (!isReaderActive(rs)) {
                    log.warn("Login failed: reader inactive - {}", username);
                    return null;
                }

                // Check account lock
                if (isAccountLocked(rs)) {
                    log.warn("Login failed: account locked - {}", username);
                    return null;
                }

                // Verify password
                String storedHash = rs.getString("password_hash");
                if (!verifyPassword(storedHash, password)) {
                    markFailedLogin(conn, id);
                    log.debug("Login failed: invalid password - {}", username);
                    return null;
                }

                // Success - reset failed attempts
                resetFailedAttempts(conn, id);

                return new LoginResult(
                        id,
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getString("role"),
                        rs.getString("person_type")
                );
            }
        }
    }

    private boolean isReaderActive(ResultSet rs) throws SQLException {
        Boolean active = rs.getBoolean("active");
        return rs.wasNull() || active; // Null = not a reader (librarian/admin), true = active reader
    }

    private boolean isAccountLocked(ResultSet rs) throws SQLException {
        LocalDateTime locked = rs.getObject("locked_until", LocalDateTime.class);
        return locked != null && locked.isAfter(LocalDateTime.now());
    }

    private void markFailedLogin(Connection conn, String userId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(MARK_FAILED)) {
            ps.setString(1, userId);
            ps.executeUpdate();
        }
    }

    private void resetFailedAttempts(Connection conn, String userId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(RESET_FAILED)) {
            ps.setString(1, userId);
            ps.executeUpdate();
        }
    }

    // ========== Password Hashing (Pure Functions - Rule #6: Testable) ==========

    /**
     * Hash a raw password using PBKDF2.
     *
     * @param rawPassword Raw password (non-null)
     * @return Formatted hash: pbkdf2_sha256$iterations$saltB64$hashB64
     * @throws IllegalArgumentException if rawPassword is null
     */
    public String hashPassword(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password cannot be null");
        }

        try {
            byte[] salt = generateSalt();
            byte[] hash = pbkdf2(rawPassword.toCharArray(), salt);

            String saltB64 = Base64.getEncoder().encodeToString(salt);
            String hashB64 = Base64.getEncoder().encodeToString(hash);

            return String.format(HASH_FORMAT, PBKDF2_ITERATIONS, saltB64, hashB64);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing failed", e);
        }
    }

    /**
     * Verify a raw password against stored hash.
     *
     * @param storedHash Hash from database (format: pbkdf2_sha256$iterations$saltB64$hashB64)
     * @param rawPassword Raw password to verify
     * @return true if matches
     */
    public boolean verifyPassword(String storedHash, String rawPassword) {
        if (storedHash == null || rawPassword == null) {
            return false;
        }

        try {
            String[] parts = storedHash.split("\\$");
            if (parts.length != PBKDF2_PART_COUNT || !"pbkdf2_sha256".equals(parts[0])) {
                log.warn("Invalid hash format: {}", storedHash);
                return false;
            }

            int iterations = Integer.parseInt(parts[PBKDF2_ITERATIONS_INDEX]);
            byte[] salt = Base64.getDecoder().decode(parts[PBKDF2_SALT_INDEX]);
            byte[] expectedHash = Base64.getDecoder().decode(parts[PBKDF2_HASH_INDEX]);

            byte[] actualHash = pbkdf2(rawPassword.toCharArray(), salt, iterations);

            // Constant-time comparison
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.debug("Password verification failed", e);
            return false;
        }
    }

    private byte[] generateSalt() {
        byte[] salt = new byte[SALT_LENGTH];
        SECURE_RANDOM.nextBytes(salt);
        return salt;
    }

    private byte[] pbkdf2(char[] password, byte[] salt) throws GeneralSecurityException {
        return pbkdf2(password, salt, PBKDF2_ITERATIONS);
    }

    private byte[] pbkdf2(char[] password, byte[] salt, int iterations) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, PBKDF2_KEY_LENGTH);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword(); // Clear sensitive data from memory
        }
    }
}