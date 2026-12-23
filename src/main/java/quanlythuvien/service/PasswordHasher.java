package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.Semaphore;

/**
 * PBKDF2 password hashing shared by authentication and password changes.
 * <p>
 * Pure functions only: no database access, so callers can use the same codec
 * without a connection.
 * </p>
 */
public final class PasswordHasher {

    private static final Logger log = LoggerFactory.getLogger(PasswordHasher.class);

    private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int PBKDF2_ITERATIONS = 600_000; // OWASP 2024 recommendation
    private static final int PBKDF2_KEY_LENGTH = 256;
    private static final int SALT_LENGTH = 16;
    private static final int MIN_ITERATIONS = 100_000;
    private static final int MAX_ITERATIONS = 5_000_000;
    private static final String HASH_FORMAT = "pbkdf2_sha256$%d$%s$%s";

    // HASH_FORMAT layout: pbkdf2_sha256$iterations$saltB64$hashB64
    private static final int PBKDF2_PART_COUNT = 4;
    private static final int PBKDF2_ITERATIONS_INDEX = 1;
    private static final int PBKDF2_SALT_INDEX = 2;
    private static final int PBKDF2_HASH_INDEX = 3;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    // Caps concurrent PBKDF2 work so parallel login attempts cannot exhaust CPU.
    static final Semaphore PBKDF2_LIMITER = new Semaphore(4);

    private PasswordHasher() {
    }

    /**
     * Hashes a raw password with a random salt.
     *
     * @param rawPassword raw password, must not be null
     * @return formatted hash: {@code pbkdf2_sha256$iterations$saltB64$hashB64}
     * @throws IllegalArgumentException when the password is null
     */
    public static String hash(String rawPassword) {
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
     * Verifies a raw password against a stored PBKDF2 hash.
     *
     * @param storedHash  stored hash, may be null or malformed
     * @param rawPassword raw password, may be null
     * @return true when the password matches the stored hash
     */
    public static boolean verify(String storedHash, String rawPassword) {
        if (storedHash == null || rawPassword == null) {
            return false;
        }
        try {
            String[] parts = storedHash.split("\\$");
            if (parts.length != PBKDF2_PART_COUNT || !"pbkdf2_sha256".equals(parts[0])) {
                log.warn("Rejected stored password hash with an unexpected format");
                return false;
            }
            int iterations = Integer.parseInt(parts[PBKDF2_ITERATIONS_INDEX]);
            if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
                log.warn("Rejected stored password hash with iterations outside the allowed range");
                return false;
            }
            byte[] salt = Base64.getDecoder().decode(parts[PBKDF2_SALT_INDEX]);
            byte[] expectedHash = Base64.getDecoder().decode(parts[PBKDF2_HASH_INDEX]);
            byte[] actualHash = pbkdf2(rawPassword.toCharArray(), salt, iterations);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.debug("Password verification failed", e);
            return false;
        }
    }

    private static byte[] generateSalt() {
        byte[] salt = new byte[SALT_LENGTH];
        SECURE_RANDOM.nextBytes(salt);
        return salt;
    }

    private static byte[] pbkdf2(char[] password, byte[] salt) throws GeneralSecurityException {
        return pbkdf2(password, salt, PBKDF2_ITERATIONS);
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations)
            throws GeneralSecurityException {
        PBKDF2_LIMITER.acquireUninterruptibly();
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, PBKDF2_KEY_LENGTH);
            try {
                SecretKeyFactory factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
                return factory.generateSecret(spec).getEncoded();
            } finally {
                spec.clearPassword();
            }
        } finally {
            PBKDF2_LIMITER.release();
        }
    }
}
