package quanlythuvien.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Database connection pool using HikariCP.
 * <p>
 * Configurable for integration tests, metrics exposed for observability and a
 * single pool shared by the whole application.
 * </p>
 */
public class DatabaseConnection {

    private static final DatabaseConnection INSTANCE = new DatabaseConnection();
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3307/thuvien?useSSL=false&allowPublicKeyRetrieval=true"
                    + "&serverTimezone=Asia/Ho_Chi_Minh";
    // Reset session variables on every pooled connection so audit triggers do not
    // inherit an actor or the trigger-skip flag from a previous borrower.
    static final String CONNECTION_INIT_SQL =
            "SET @audit_actor = NULL, @skip_loan_triggers = 0";
    private HikariDataSource dataSource;
    private volatile boolean initialized = false;

    // Private constructor for singleton
    private DatabaseConnection() {}

    /**
     * Get singleton instance.
     * Initializes on first call with config from system properties or defaults.
     */
    public static DatabaseConnection getInstance() {
        if (!INSTANCE.initialized) {
            INSTANCE.initialize();
        }
        return INSTANCE;
    }

    /**
     * Initialize connection pool.
     * Config priority: System Properties > Environment Variables > Defaults
     */
    private synchronized void initialize() {
        if (initialized) {
            return;
        }

        Properties props = poolProperties();
        HikariConfig config = new HikariConfig(props);
        this.dataSource = new HikariDataSource(config);
        this.initialized = true;
    }

    static Properties poolProperties() {
        Properties props = new Properties();
        props.put("dataSourceClassName", "com.mysql.cj.jdbc.MysqlDataSource");

        // URL
        String url = System.getProperty("db.url",
                System.getenv().getOrDefault("DB_URL", DEFAULT_URL));
        props.put("dataSource.url", url);

        // Credentials
        String user = System.getProperty("db.user",
                System.getenv().getOrDefault("DB_USER", "root"));
        props.put("dataSource.user", user);

        String password = System.getProperty("db.password",
                System.getenv().getOrDefault("DB_PASSWORD", ""));
        props.put("dataSource.password", password);

        // HikariCP Pool Settings (tuned for production)
        props.put("maximumPoolSize", System.getProperty("db.pool.maxSize", "20"));
        props.put("minimumIdle", System.getProperty("db.pool.minIdle", "5"));
        props.put("idleTimeout", System.getProperty("db.pool.idleTimeout", "300000")); // 5 min
        props.put("maxLifetime", System.getProperty("db.pool.maxLifetime", "1800000")); // 30 min
        props.put("connectionTimeout", System.getProperty("db.pool.connectionTimeout", "30000")); // 30 sec
        props.put("leakDetectionThreshold", System.getProperty("db.pool.leakDetection", "60000")); // 1 min
        props.put("connectionInitSql", CONNECTION_INIT_SQL);

        // Pool name for monitoring
        props.put("poolName", "QuanLyThuVien-Pool");

        // MySQL specific
        props.put("dataSource.cachePrepStmts", "true");
        props.put("dataSource.prepStmtCacheSize", "250");
        props.put("dataSource.prepStmtCacheSqlLimit", "2048");
        props.put("dataSource.useServerPrepStmts", "true");
        props.put("dataSource.rewriteBatchedStatements", "true");
        return props;
    }

    /**
     * Get a connection from the pool.
     * Caller MUST close the connection (returns to pool).
     *
     * @return Valid connection from pool
     * @throws SQLException if pool exhausted or connection invalid
     */
    public Connection getConnection() throws SQLException {
        if (!initialized) {
            initialize();
        }
        Connection conn = dataSource.getConnection();
        if (!conn.isValid(2)) {
            conn.close();
            throw new SQLException("Connection validation failed");
        }
        return conn;
    }

    /**
     * Get current pool size (for monitoring/health checks).
     */
    public int getPoolSize() {
        return dataSource != null ? dataSource.getHikariPoolMXBean().getTotalConnections() : 0;
    }

    /**
     * Get active connections count.
     */
    public int getActiveConnections() {
        return dataSource != null ? dataSource.getHikariPoolMXBean().getActiveConnections() : 0;
    }

    /**
     * Get idle connections count.
     */
    public int getIdleConnections() {
        return dataSource != null ? dataSource.getHikariPoolMXBean().getIdleConnections() : 0;
    }

    /**
     * Get threads awaiting connection.
     */
    public int getThreadsAwaitingConnection() {
        return dataSource != null ? dataSource.getHikariPoolMXBean().getThreadsAwaitingConnection() : 0;
    }

    /**
     * Shutdown pool gracefully.
     * Called on application shutdown.
     */
    public void closePool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            initialized = false;
        }
    }

    /**
     * Health check for readiness probe.
     */
    public boolean isHealthy() {
        if (dataSource == null || dataSource.isClosed()) {
            return false;
        }
        try (Connection conn = getConnection()) {
            return conn.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    // ========== Test support ==========

    /**
     * Override configuration for testing (e.g., Testcontainers).
     * Only works before first initialization.
     */
    public static void configureForTest(String url, String user, String password) {
        if (INSTANCE.initialized) {
            throw new IllegalStateException("Already initialized - call before getInstance()");
        }
        System.setProperty("db.url", url);
        System.setProperty("db.user", user);
        System.setProperty("db.password", password);
        // Smaller pool for tests
        System.setProperty("db.pool.maxSize", "5");
        System.setProperty("db.pool.minIdle", "1");
    }

    /**
     * Reset singleton for test isolation.
     * Only use in @BeforeAll/@AfterAll.
     */
    public static void resetForTest() {
        INSTANCE.closePool();
        INSTANCE.initialized = false;
    }
}