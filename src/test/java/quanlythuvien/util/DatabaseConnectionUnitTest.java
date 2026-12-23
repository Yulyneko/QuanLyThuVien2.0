package quanlythuvien.util;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for DatabaseConnection that do not need Docker.
 * <p>
 * Covers the pre-initialization state, the failure path when the pool cannot
 * start, and the test-support hooks. The Testcontainers-based
 * {@code DatabaseConnectionTest} remains the integration test.
 * </p>
 */
@DisplayName("DatabaseConnection - no live database")
class DatabaseConnectionUnitTest {

    private static final String[] DB_PROPERTIES = {
            "db.url", "db.user", "db.password",
            "db.pool.maxSize", "db.pool.minIdle", "db.pool.connectionTimeout"
    };

    @BeforeAll
    static void setUp() {
        // Port 1 is never a MySQL server: the pool must fail fast instead of hanging.
        DatabaseConnection.configureForTest(
                "jdbc:mysql://127.0.0.1:1/thuvien?connectTimeout=200", "test", "test");
        System.setProperty("db.pool.connectionTimeout", "250");
    }

    @AfterAll
    static void tearDown() {
        DatabaseConnection.resetForTest();
        for (String name : DB_PROPERTIES) {
            System.clearProperty(name);
        }
    }

    @Test
    @DisplayName("Pool metrics are zero and health is false before initialization")
    void metricsAreZeroBeforeInitialization() throws ReflectiveOperationException {
        DatabaseConnection connection = singleton();

        assertThat(connection.getPoolSize()).isZero();
        assertThat(connection.getActiveConnections()).isZero();
        assertThat(connection.getIdleConnections()).isZero();
        assertThat(connection.getThreadsAwaitingConnection()).isZero();
        assertThat(connection.isHealthy()).isFalse();
        connection.closePool(); // no-op without a pool
    }

    @Test
    @DisplayName("Initialization fails fast when the database is unreachable")
    void initializationFailsWhenDatabaseIsUnreachable() {
        assertThatThrownBy(DatabaseConnection::getInstance)
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to initialize pool");
    }

    @Test
    @DisplayName("connectionInitSql resets @audit_actor and @skip_loan_triggers on every connection")
    void poolPropertiesSetConnectionInitSql() {
        Properties props = DatabaseConnection.poolProperties();

        assertThat(props.getProperty("connectionInitSql"))
                .isEqualTo("SET @audit_actor = NULL, @skip_loan_triggers = 0");
    }

    @Test
    @DisplayName("configureForTest rejects configuration after initialization")
    void configureForTestRejectsConfigurationAfterInitialization() throws ReflectiveOperationException {
        DatabaseConnection connection = singleton();
        Field initialized = initializedField();
        initialized.setBoolean(connection, true);
        try {
            assertThat(DatabaseConnection.getInstance()).isSameAs(connection);
            assertThatThrownBy(() -> DatabaseConnection.configureForTest(
                    "jdbc:mysql://127.0.0.1:1/other", "user", "secret"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Already initialized");
        } finally {
            initialized.setBoolean(connection, false);
        }
    }

    private static DatabaseConnection singleton() throws ReflectiveOperationException {
        Field instance = DatabaseConnection.class.getDeclaredField("INSTANCE");
        instance.setAccessible(true);
        return (DatabaseConnection) instance.get(null);
    }

    private static Field initializedField() throws NoSuchFieldException {
        Field initialized = DatabaseConnection.class.getDeclaredField("initialized");
        initialized.setAccessible(true);
        return initialized;
    }
}
