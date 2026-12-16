package quanlythuvien.service;

import quanlythuvien.dao.DataAccessException;
import quanlythuvien.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

/**
 * QR Token Service - Issue and consume short-lived, single-use tokens for self-service.
 * <p>
 * Anti-Slop Rules applied:
 * - Rule #3: Plan before build - clear token lifecycle (issue → consume → expire)
 * - Rule #6: Let agents test - pure functions for token generation/hashing
 * - Rule #7: Fight slop with lint - SLF4J logging, no System.err
 * - Rule #10: Accumulate eval - token metrics via DB indexes
 * </p>
 */
public class QrTokenService {

    private static final Logger log = LoggerFactory.getLogger(QrTokenService.class);

    // Token alphabet: exclude confusing chars (I, O, 0, 1) for manual entry fallback (BR-51)
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int TOKEN_LENGTH = 8;
    private static final int TTL_SECONDS = 120; // 2 minutes (BR-50..52)

    // INSERT_TOKEN parameter order: token_hash, person_id, purpose, copy_id, expires_at
    private static final int PARAM_PURPOSE = 3;
    private static final int PARAM_COPY_ID = 4;
    private static final int PARAM_EXPIRES_AT = 5;

    private static final int BYTE_MASK = 0xFF;

    private static final String CONSUME_FAILED = "Không kiểm tra được mã QR";

    private static final String INSERT_TOKEN = """
            INSERT INTO qr_token (token_hash, person_id, purpose, copy_id, expires_at)
            VALUES (?, ?, ?, ?, ?)
            """;

    private static final String CONSUME_TOKEN = """
            UPDATE qr_token SET used_at = NOW()
            WHERE token_hash = ? AND person_id = ?
              AND used_at IS NULL AND expires_at > NOW()
            """;

    private final SecureRandom random = new SecureRandom();

    /**
     * Issued token with metadata.
     */
    public record IssuedToken(String token, LocalDateTime expiresAt) {}

    /**
     * Issue a new QR token.
     *
     * @param personId Person ID (non-null, non-blank)
     * @param purpose  "LOGIN" or "CHECKOUT" (case-insensitive)
     * @param copyId   Document copy ID (required for CHECKOUT, ignored for LOGIN)
     * @return IssuedToken with raw token and expiry, or null on failure
     * @throws IllegalArgumentException if personId is null/blank or purpose invalid
     */
    public IssuedToken issue(String personId, String purpose, String copyId) {
        validateIssueRequest(personId, purpose);

        String normalizedPurpose = normalizePurpose(purpose);
        String token = generateToken();
        LocalDateTime expiresAt = LocalDateTime.now().plusSeconds(TTL_SECONDS);

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_TOKEN)) {

            ps.setString(1, hash(token));
            ps.setString(2, personId);
            ps.setString(PARAM_PURPOSE, normalizedPurpose);
            if (copyId == null || copyId.isBlank()) {
                ps.setNull(PARAM_COPY_ID, Types.VARCHAR);
            } else {
                ps.setString(PARAM_COPY_ID, copyId);
            }
            ps.setTimestamp(PARAM_EXPIRES_AT, Timestamp.valueOf(expiresAt));

            ps.executeUpdate();
            log.debug("Issued {} QR token for person {}", normalizedPurpose, personId);

            return new IssuedToken(token, expiresAt);

        } catch (SQLException e) {
            log.error("Failed to issue QR token for person {}", personId, e);
            return null;
        }
    }

    /**
     * Consume (validate and invalidate) a QR token on a caller-owned connection.
     * <p>
     * Use this overload from a checkout transaction so a rejected checkout can
     * roll the {@code used_at} stamp back and the token stays usable. The
     * single-argument overload keeps the old auto-commit behaviour.
     * </p>
     *
     * @param connection connection owned by the caller; the row update is not
     *                   committed here
     * @param token      raw token from QR scan or manual entry
     * @param personId   person ID claiming the token
     * @return true if token was valid and consumed
     * @throws DataAccessException when the statement fails
     */
    public boolean consume(Connection connection, String token, String personId) {
        Objects.requireNonNull(connection, "connection");
        if (token == null || token.isBlank() || personId == null || personId.isBlank()) {
            log.debug("Consume failed: missing token or personId");
            return false;
        }

        try (PreparedStatement ps = connection.prepareStatement(CONSUME_TOKEN)) {
            ps.setString(1, hash(token));
            ps.setString(2, personId);

            boolean success = ps.executeUpdate() == 1;
            if (success) {
                log.debug("Consumed QR token for person {}", personId);
            } else {
                log.debug("Consume failed: invalid/expired/used token for person {}", personId);
            }
            return success;
        } catch (SQLException e) {
            throw new DataAccessException(CONSUME_FAILED, e);
        }
    }

    /**
     * Consume (validate and invalidate) a QR token on a fresh connection.
     * Atomic: only succeeds if token matches person, unused, and not expired.
     *
     * @param token    Raw token from QR scan or manual entry
     * @param personId Person ID claiming the token
     * @return true if token was valid and consumed
     */
    public boolean consume(String token, String personId) {
        try (Connection connection = DatabaseConnection.getInstance().getConnection()) {
            return consume(connection, token, personId);
        } catch (SQLException | DataAccessException e) {
            log.error("Failed to consume QR token for person {}", personId, e);
            return false;
        }
    }

    // ========== Validation ==========

    private void validateIssueRequest(String personId, String purpose) {
        if (personId == null || personId.isBlank()) {
            throw new IllegalArgumentException("personId cannot be null or blank");
        }
        if (purpose == null || purpose.isBlank()) {
            throw new IllegalArgumentException("purpose cannot be null or blank");
        }
        String normalized = purpose.toUpperCase(Locale.ROOT);
        if (!"LOGIN".equals(normalized) && !"CHECKOUT".equals(normalized)) {
            throw new IllegalArgumentException("Invalid purpose: " + purpose + " (must be LOGIN or CHECKOUT)");
        }
    }

    private String normalizePurpose(String purpose) {
        String normalized = purpose.toUpperCase(Locale.ROOT);
        return "LOGIN".equals(normalized) ? "LOGIN" : "CHECKOUT";
    }

    // ========== Pure Functions (Testable - Rule #6) ==========

    /**
     * Generate a random token.
     * Package-private for testing.
     */
    String generateToken() {
        StringBuilder sb = new StringBuilder(TOKEN_LENGTH);
        for (int i = 0; i < TOKEN_LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /**
     * Hash token with SHA-256.
     * Package-private for testing.
     */
    String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b & BYTE_MASK));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    // ========== Configuration (for testing) ==========

    /**
     * Get TTL for testing.
     */
    int getTtlSeconds() {
        return TTL_SECONDS;
    }
}