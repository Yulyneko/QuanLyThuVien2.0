package quanlythuvien.dao;

import quanlythuvien.model.AuditEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * JDBC writer for {@code audit_log}.
 */
public final class JdbcAuditDao implements AuditDao {

    private static final String INSERT_AUDIT =
            "INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, new_value) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";

    @Override
    public void insert(Connection connection, AuditEntry entry) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_AUDIT)) {
            statement.setString(1, entry.actorId());
            statement.setString(2, entry.action());
            statement.setString(3, entry.entityType());
            statement.setString(4, entry.entityId());
            statement.setString(5, entry.oldValue());
            statement.setString(6, entry.newValue());
            statement.executeUpdate();
        }
    }
}
