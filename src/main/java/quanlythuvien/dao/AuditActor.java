package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Sets the {@code @audit_actor} session variable the audit triggers read.
 * <p>
 * The triggers on {@code person} and {@code reader_detail} copy the variable
 * into {@code audit_log.actor_id}, so every write that fires them must set it on
 * the same connection and clear it afterwards. Without the reset a pooled
 * connection would carry the previous librarian into the next unrelated update.
 * </p>
 */
public final class AuditActor {

    private static final Logger log = LoggerFactory.getLogger(AuditActor.class);

    private static final String SET_ACTOR = "SET @audit_actor = ?";
    private static final String RESET_ACTOR = "SET @audit_actor = NULL";

    private AuditActor() {
    }

    /**
     * Marks the person responsible for the statements that follow.
     *
     * @param connection connection used by the write
     * @param actorId    person primary key, ignored when blank
     * @throws SQLException when the variable cannot be set
     */
    public static void set(Connection connection, String actorId) throws SQLException {
        if (actorId == null || actorId.isBlank()) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement(SET_ACTOR)) {
            statement.setString(1, actorId.trim());
            statement.execute();
        }
    }

    /**
     * Clears the variable so the connection returns to the pool clean.
     *
     * @param connection connection used by the write
     */
    public static void reset(Connection connection) {
        try (PreparedStatement statement = connection.prepareStatement(RESET_ACTOR)) {
            statement.execute();
        } catch (SQLException e) {
            log.warn("Could not clear @audit_actor on the connection", e);
        }
    }
}
