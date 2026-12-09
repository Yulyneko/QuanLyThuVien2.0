package quanlythuvien.model;

/**
 * One {@code audit_log} row written by a service action.
 *
 * @param actorId    person performing the action
 * @param action     action code such as {@code FINE_WAIVED}
 * @param entityType table or domain the action touched
 * @param entityId   changed row primary key
 * @param oldValue   readable snapshot before the change
 * @param newValue   readable snapshot after the change
 */
public record AuditEntry(
        String actorId,
        String action,
        String entityType,
        String entityId,
        String oldValue,
        String newValue) {
}
