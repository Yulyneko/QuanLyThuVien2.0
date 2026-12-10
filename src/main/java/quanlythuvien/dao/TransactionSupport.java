package quanlythuvien.dao;

import java.sql.Connection;
import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rollback and auto-commit helpers shared by the JDBC transaction runners.
 */
final class TransactionSupport {

    private static final Logger LOG = LoggerFactory.getLogger(TransactionSupport.class);

    private TransactionSupport() {
    }

    /**
     * Rolls back and attaches any rollback failure to the original error.
     *
     * @param connection connection to roll back
     * @param failure    original failure
     */
    static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
            LOG.warn("Rollback failed during a transaction", rollbackFailure);
        }
    }

    /**
     * Rolls back, logging without replacing the original failure.
     *
     * @param connection connection to roll back
     */
    static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            LOG.warn("Could not roll back an unfinished transaction", e);
        }
    }

    /**
     * Restores auto-commit so the pooled connection is reusable.
     *
     * @param connection connection to reset
     */
    static void resetAutoCommit(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            LOG.warn("Could not restore auto-commit after a transaction", e);
        }
    }
}
