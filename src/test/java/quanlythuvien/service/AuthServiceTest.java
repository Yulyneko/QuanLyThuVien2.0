package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for AuthService.
 * Rule #6: Let agents test - pure password functions are fully testable without DB.
 */
@DisplayName("AuthService - Password Hashing & Validation")
class AuthServiceTest {

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService();
    }

    @Nested
    @DisplayName("Credential validation")
    class CredentialValidation {

        @Test
        @DisplayName("Should reject null username")
        void login_WithNullUsername_ThrowsException() {
            assertThatThrownBy(() -> authService.login(null, "password"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Username");
        }

        @Test
        @DisplayName("Should reject blank username")
        void login_WithBlankUsername_ThrowsException() {
            assertThatThrownBy(() -> authService.login("   ", "password"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Username");
        }

        @Test
        @DisplayName("Should reject null password")
        void login_WithNullPassword_ThrowsException() {
            assertThatThrownBy(() -> authService.login("user", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Password");
        }
    }

    @Nested
    @DisplayName("Password hashing")
    class PasswordHashing {

        @Test
        @DisplayName("Should hash same password differently each time (random salt)")
        void hashPassword_WithSameInput_ProducesDifferentHashes() {
            String password = "securePassword123";

            String hash1 = authService.hashPassword(password);
            String hash2 = authService.hashPassword(password);

            assertThat(hash1).isNotEqualTo(hash2);
            assertThat(hash1).startsWith("pbkdf2_sha256$");
            assertThat(hash2).startsWith("pbkdf2_sha256$");
        }

        @Test
        @DisplayName("Should produce hash with expected format parts")
        void hashPassword_ProducesFourParts() {
            String hash = authService.hashPassword("password");

            String[] parts = hash.split("\\$");
            assertThat(parts).hasSize(4);
            assertThat(parts[0]).isEqualTo("pbkdf2_sha256");
            assertThat(Integer.parseInt(parts[1])).isGreaterThan(100_000);
            assertThat(parts[2]).isNotBlank(); // salt
            assertThat(parts[3]).isNotBlank(); // hash
        }

        @Test
        @DisplayName("Should reject null password when hashing")
        void hashPassword_WithNull_ThrowsException() {
            assertThatThrownBy(() -> authService.hashPassword(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Password verification")
    class PasswordVerification {

        @Test
        @DisplayName("Should verify correct password against its hash")
        void verifyPassword_WithCorrectPassword_ReturnsTrue() {
            String password = "correctPassword";
            String hash = authService.hashPassword(password);

            assertThat(authService.verifyPassword(hash, password)).isTrue();
        }

        @Test
        @DisplayName("Should reject incorrect password")
        void verifyPassword_WithIncorrectPassword_ReturnsFalse() {
            String hash = authService.hashPassword("correctPassword");

            assertThat(authService.verifyPassword(hash, "wrongPassword")).isFalse();
        }

        @Test
        @DisplayName("Should reject null hash gracefully")
        void verifyPassword_WithNullHash_ReturnsFalse() {
            assertThat(authService.verifyPassword(null, "password")).isFalse();
        }

        @Test
        @DisplayName("Should reject null raw password gracefully")
        void verifyPassword_WithNullRawPassword_ReturnsFalse() {
            String hash = authService.hashPassword("password");

            assertThat(authService.verifyPassword(hash, null)).isFalse();
        }

        @Test
        @DisplayName("Should reject malformed hash")
        void verifyPassword_WithMalformedHash_ReturnsFalse() {
            assertThat(authService.verifyPassword("not-a-valid-hash", "password")).isFalse();
        }

        @Test
        @DisplayName("Should reject unknown hash algorithm prefix")
        void verifyPassword_WithUnknownAlgorithm_ReturnsFalse() {
            assertThat(authService.verifyPassword("md5$1$abc$def", "password")).isFalse();
        }
    }
}