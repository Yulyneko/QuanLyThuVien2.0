package quanlythuvien.dao;

import quanlythuvien.model.AuditEntry;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Appends rows to {@code audit_log} inside the caller's transaction.
 */
@FunctionalInterface
public interface AuditDao {

    /**
     * Inserts one audit row; every value is bound through a placeholder.
     *
     * @param connection transaction connection
     * @param entry      audit values
     * @throws SQLException when the insert fails
     */
    void insert(Connection connection, AuditEntry entry) throws SQLException;
}
