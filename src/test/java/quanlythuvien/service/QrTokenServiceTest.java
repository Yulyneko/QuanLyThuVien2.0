package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.DataAccessException;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("QrTokenService - pure token logic")
class QrTokenServiceTest {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final QrTokenService service = new QrTokenService();

    @Nested
    @DisplayName("generateToken")
    class GenerateToken {

        @Test
        @DisplayName("returns an 8-character token from the safe alphabet")
        void tokenShape() {
            String token = service.generateToken();

            assertThat(token).hasSize(8);
            assertThat(token).matches("^[" + ALPHABET + "]{8}$");
        }

        @Test
        @DisplayName("produces different tokens on each call")
        void tokensAreRandom() {
            Set<String> tokens = new HashSet<>();
            for (int i = 0; i < 20; i++) {
                tokens.add(service.generateToken());
            }
            assertThat(tokens).hasSizeGreaterThan(1);
        }
    }

    @Nested
    @DisplayName("hash")
    class Hash {

        @Test
        @DisplayName("matches the known SHA-256 digest")
        void knownDigest() {
            assertThat(service.hash("abc"))
                    .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        }

        @Test
        @DisplayName("is deterministic and returns lowercase hex")
        void deterministicHex() {
            String first = service.hash("token-123");
            String second = service.hash("token-123");

            assertThat(first).isEqualTo(second).matches("^[0-9a-f]{64}$");
        }
    }

    @Test
    @DisplayName("TTL is two minutes")
    void ttlIsTwoMinutes() {
        assertThat(service.getTtlSeconds()).isEqualTo(120);
    }

    @Nested
    @DisplayName("issue - request validation")
    class IssueValidation {

        @Test
        @DisplayName("rejects a null person id")
        void rejectsNullPerson() {
            assertThatThrownBy(() -> service.issue(null, "LOGIN", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("personId");
        }

        @Test
        @DisplayName("rejects a blank purpose")
        void rejectsBlankPurpose() {
            assertThatThrownBy(() -> service.issue("p1", "  ", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("purpose");
        }

        @Test
        @DisplayName("rejects an unknown purpose")
        void rejectsUnknownPurpose() {
            assertThatThrownBy(() -> service.issue("p1", "RETURN", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Invalid purpose");
        }
    }

    @Nested
    @DisplayName("consume on a caller connection")
    class ConsumeOnConnection {

        @Test
        @DisplayName("updates qr_token on the given connection with the hashed token")
        void updatesOnGivenConnection() throws Exception {
            List<String> statements = new ArrayList<>();
            List<Object[]> bindings = new ArrayList<>();
            Connection connection = connectionPreparing(statements,
                    statementUpdating(1, bindings));

            assertThat(service.consume(connection, "ABCD2345", "PSN1")).isTrue();

            assertThat(statements).singleElement().asString()
                    .contains("UPDATE qr_token SET used_at = NOW()")
                    .contains("used_at IS NULL AND expires_at > NOW()");
            assertThat(bindings).hasSize(2);
            assertThat(bindings.get(0)).containsExactly(1, service.hash("ABCD2345"));
            assertThat(bindings.get(1)).containsExactly(2, "PSN1");
        }

        @Test
        @DisplayName("reports a used, expired or foreign token as not consumed")
        void reportsUnmatchedRow() throws Exception {
            Connection connection = connectionPreparing(new ArrayList<>(),
                    statementUpdating(0, new ArrayList<>()));

            assertThat(service.consume(connection, "ABCD2345", "PSN1")).isFalse();
        }

        @Test
        @DisplayName("wraps a JDBC failure so the checkout transaction can roll back")
        void wrapsSqlFailure() {
            Connection connection = (Connection) Proxy.newProxyInstance(
                    QrTokenServiceTest.class.getClassLoader(),
                    new Class<?>[]{Connection.class},
                    (proxy, method, args) -> {
                        if ("prepareStatement".equals(method.getName())) {
                            throw new SQLException("boom");
                        }
                        return defaultJdbcValue(proxy, method, args);
                    });

            assertThatThrownBy(() -> service.consume(connection, "ABCD2345", "PSN1"))
                    .isInstanceOf(DataAccessException.class)
                    .hasCauseInstanceOf(SQLException.class);
        }
    }

    private static Connection connectionPreparing(List<String> statements,
                                                  PreparedStatement statement) {
        return (Connection) Proxy.newProxyInstance(
                QrTokenServiceTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("prepareStatement".equals(method.getName())) {
                        statements.add((String) args[0]);
                        return statement;
                    }
                    return defaultJdbcValue(proxy, method, args);
                });
    }

    private static PreparedStatement statementUpdating(int updated, List<Object[]> bindings) {
        return (PreparedStatement) Proxy.newProxyInstance(
                QrTokenServiceTest.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    if ("executeUpdate".equals(method.getName())) {
                        return updated;
                    }
                    if ("setString".equals(method.getName())) {
                        bindings.add(args);
                        return null;
                    }
                    return defaultJdbcValue(proxy, method, args);
                });
    }

    private static Object defaultJdbcValue(Object proxy, Method method, Object[] args) {
        String name = method.getName();
        if ("toString".equals(name)) {
            return "jdbc-double";
        }
        if ("hashCode".equals(name)) {
            return System.identityHashCode(proxy);
        }
        if ("equals".equals(name)) {
            return proxy == args[0];
        }
        Class<?> type = method.getReturnType();
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }
}
