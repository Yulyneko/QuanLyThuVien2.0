package quanlythuvien.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.FakeJdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for AuthService.
 * Pure password functions are fully testable without a database.
 */
@DisplayName("AuthService - Password Hashing & Validation")
class AuthServiceTest {

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(() -> null);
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
    @DisplayName("Injected connection provider")
    class InjectedConnectionProvider {

        @Test
        @DisplayName("login uses the injected provider for unlock and authentication")
        void login_UsesInjectedProvider() {
            AtomicInteger opened = new AtomicInteger();
            FakeJdbc connection = FakeJdbc.create()
                    .failWith("prepareStatement", new SQLException("db down"));
            AuthService injected = new AuthService(() -> {
                opened.incrementAndGet();
                return connection.proxy(Connection.class);
            });

            assertThat(injected.login("reader01", "secret")).isNull();
            assertThat(opened).hasValue(2);
            assertThat(connection.count("prepareStatement")).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Admin lockout exemption")
    class AdminLockoutExemption {

        private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 12, 0);

        @Test
        @DisplayName("ADMIN with a live lock timestamp can still log in")
        void login_AdminWithActiveLock_Succeeds() {
            String hash = PasswordHasher.hash("admin-secret");
            FakeJdbc connection = adminConnection(hash, NOW.plusHours(1));
            AuthService service = new AuthService(() -> connection.proxy(Connection.class),
                    ClockProvider.of(Clock.fixed(Instant.parse("2026-12-06T05:00:00Z"),
                            ZoneId.of("Asia/Ho_Chi_Minh"))));

            AuthService.LoginResult result = service.login("admin", "admin-secret");

            assertThat(result).isNotNull();
            assertThat(result.role()).isEqualTo("ADMIN");
        }

        @Test
        @DisplayName("wrong ADMIN password is counted but the update never sets a lock")
        void login_AdminWrongPassword_CountsWithoutLocking() {
            FakeJdbc connection = adminConnection(
                    "pbkdf2_sha256$600000$dHV2aWVuLWR1bW15LXNhbHQ="
                            + "$VRlqmim4gtqqm+CMm7iKL2Ln30SrYwXm8bHTJ0WlnPg=",
                    NOW.plusHours(1));
            AuthService service = new AuthService(() -> connection.proxy(Connection.class),
                    ClockProvider.of(Clock.fixed(Instant.parse("2026-12-06T05:00:00Z"),
                            ZoneId.of("Asia/Ho_Chi_Minh"))));

            assertThat(service.login("admin", "wrong-password")).isNull();

            String markSql = connection.calls("prepareStatement").stream()
                    .map(args -> (String) args[0])
                    .filter(sql -> sql.startsWith("UPDATE person"))
                    .findFirst()
                    .orElseThrow();
            assertThat(markSql).contains("`role` = 'ADMIN' THEN NULL");
            assertThat(markSql).contains("failed_login_count = failed_login_count + 1");
        }

        private FakeJdbc adminConnection(String passwordHash, LocalDateTime lockedUntil) {
            FakeJdbc resultSet = FakeJdbc.create();
            resultSet.on("getString", args -> switch ((String) args[0]) {
                case "id" -> "ADM1";
                case "username" -> "admin";
                case "full_name" -> "Administrator";
                case "role" -> "ADMIN";
                case "person_type" -> "STAFF";
                case "password_hash" -> passwordHash;
                default -> null;
            });
            resultSet.result("next", true);
            resultSet.result("getBoolean", false);
            resultSet.result("wasNull", true);
            resultSet.result("getObject", lockedUntil);
            FakeJdbc statement = FakeJdbc.create();
            statement.result("executeQuery", resultSet.proxy(ResultSet.class));
            FakeJdbc connection = FakeJdbc.create();
            connection.result("prepareStatement", statement.proxy(PreparedStatement.class));
            return connection;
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

        @Test
        @DisplayName("Should reject iterations below the lower bound without hashing")
        void verifyPassword_WithIterationsBelowMinimum_ReturnsFalse() {
            assertThat(authService.verifyPassword(
                    "pbkdf2_sha256$1000$c2FsdA==$aGFzaA==", "password")).isFalse();
        }

        @Test
        @DisplayName("Should reject iterations above the upper bound without hashing")
        void verifyPassword_WithIterationsAboveMaximum_ReturnsFalse() {
            assertThat(authService.verifyPassword(
                    "pbkdf2_sha256$999999999$c2FsdA==$aGFzaA==", "password")).isFalse();
        }
    }
}