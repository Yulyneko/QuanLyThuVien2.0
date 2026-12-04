package quanlythuvien.util;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for DatabaseConnection using Testcontainers (real MySQL).
 * Rule #6: Let agents test against a real dependency, not mocks.
 */
@Testcontainers
@Tag("integration")
@DisplayName("DatabaseConnection - MySQL Integration")
class DatabaseConnectionTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.3")
            .withDatabaseName("quanlythuvien_test")
            .withUsername("testuser")
            .withPassword("testpass")
            .withInitScript("schema.sql");

    @BeforeAll
    static void setUp() {
        DatabaseConnection.resetForTest();
        DatabaseConnection.configureForTest(
                MYSQL.getJdbcUrl(),
                MYSQL.getUsername(),
                MYSQL.getPassword()
        );
    }

    @AfterAll
    static void tearDown() {
        DatabaseConnection.resetForTest();
    }

    @Test
    @DisplayName("Should return a valid connection from the pool")
    void getConnection_ReturnsValidConnection() throws SQLException {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            assertThat(conn).isNotNull();
            assertThat(conn.isValid(2)).isTrue();
            assertThat(conn.getCatalog()).isEqualTo("quanlythuvien_test");
        }
    }

    @Test
    @DisplayName("Should report a stable pool size after closing a connection")
    void getConnection_AfterClose_PoolSizeStable() throws SQLException {
        DatabaseConnection db = DatabaseConnection.getInstance();

        try (Connection ignored = db.getConnection()) {
            assertThat(db.getPoolSize()).isGreaterThan(0);
        }

        // After close, connection returns to the pool instead of being destroyed.
        assertThat(db.getPoolSize()).isGreaterThan(0);
    }

    @Test
    @DisplayName("Should support concurrent connections")
    void getConnection_ConcurrentAccess_AllValid() throws Exception {
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        try {
            Future<?>[] futures = new Future<?>[threadCount];
            for (int i = 0; i < threadCount; i++) {
                futures[i] = executor.submit(() -> {
                    try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                        assertThat(conn.isValid(2)).isTrue();
                    } catch (SQLException e) {
                        throw new IllegalStateException(e);
                    }
                    return null;
                });
            }
            for (Future<?> future : futures) {
                future.get(); // Propagate any failure
            }
        } finally {
            executor.shutdown();
        }
    }

    @Test
    @DisplayName("Should have created schema tables from schema.sql")
    void schema_CoreTablesExist() throws SQLException {
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             var stmt = conn.createStatement();
             var rs = stmt.executeQuery("SHOW TABLES")) {

            Set<String> tables = new HashSet<>();
            while (rs.next()) {
                tables.add(rs.getString(1));
            }

            assertThat(tables).contains("person", "document_item", "loan", "qr_token");
        }
    }

    @Test
    @DisplayName("Health check should report healthy when DB is reachable")
    void isHealthy_WhenReachable_ReturnsTrue() {
        assertThat(DatabaseConnection.getInstance().isHealthy()).isTrue();
    }
}