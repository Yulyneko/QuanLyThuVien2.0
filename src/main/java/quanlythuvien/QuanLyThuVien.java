package quanlythuvien;

import quanlythuvien.service.AuthService;
import quanlythuvien.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entry point for QuanLyThuVien Library Management System.
 * <p>
 * Anti-Slop Rules applied:
 * - Rule #3: Plan before build - clear startup sequence
 * - Rule #6: Let agents test - health check endpoint
 * - Rule #7: Fight slop with lint - SLF4J logging
 * - Rule #11: Unified Forge - single entry point
 * </p>
 */
public class QuanLyThuVien {

    private static final Logger log = LoggerFactory.getLogger(QuanLyThuVien.class);

    public static void main(String[] args) {
        log.info("Starting QuanLyThuVien Library Management System...");

        // Parse command line arguments
        String username = args.length > 0 ? args[0] : "reader1";
        String password = args.length > 1 ? args[1] : "123456";

        // Health check: verify database connectivity
        if (!checkDatabaseConnection()) {
            log.error("Database connection failed - check MySQL availability and configuration");
            System.exit(1);
        }

        log.info("Database connection established");

        // Demonstrate authentication
        AuthService authService = new AuthService();
        AuthService.LoginResult user = authService.login(username, password);

        if (user == null) {
            log.warn("Authentication failed for user: {}", username);
            System.exit(1);
        }

        log.info("Login successful: {} ({}) - {}", user.username(), user.role(), user.fullName());
        log.info("System ready for DAO development!");

        // Graceful shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down...");
            DatabaseConnection.getInstance().closePool();
            log.info("Connection pool closed");
        }));
    }

    /**
     * Health check for database connectivity.
     * Used by container orchestration / monitoring.
     *
     * @return true if database is reachable
     */
    public static boolean checkDatabaseConnection() {
        try {
            return DatabaseConnection.getInstance().isHealthy();
        } catch (Exception e) {
            log.error("Health check failed", e);
            return false;
        }
    }
}