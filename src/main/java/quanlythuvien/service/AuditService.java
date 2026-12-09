package quanlythuvien.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.dao.AuditDao;
import quanlythuvien.model.AuditEntry;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Writes {@code audit_log} rows for service actions that must stay traceable.
 * <p>
 * Rows are inserted on the caller's transaction connection so a rejected
 * action never leaves an audit trail behind.
 * </p>
 */
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditDao auditDao;

    /**
     * Creates the service.
     *
     * @param auditDao audit row writer
     */
    public AuditService(AuditDao auditDao) {
        this.auditDao = Objects.requireNonNull(auditDao, "auditDao");
    }

    /**
     * Appends one audit row inside the caller's transaction.
     *
     * @param connection transaction connection
     * @param entry      audit values
     * @throws SQLException when the insert fails
     */
    public void record(Connection connection, AuditEntry entry) throws SQLException {
        Objects.requireNonNull(entry, "entry");
        auditDao.insert(connection, entry);
        log.info("Audit {} on {} {}", entry.action(), entry.entityType(), entry.entityId());
    }
}
