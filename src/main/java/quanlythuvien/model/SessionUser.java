package quanlythuvien.model;

/**
 * Authenticated user kept in the HTTP session.
 *
 * @param personId person primary key
 * @param fullName display name
 * @param role     authorization role
 */
public record SessionUser(String personId, String fullName, Role role) {
}
