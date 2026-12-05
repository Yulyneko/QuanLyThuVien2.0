package quanlythuvien.model;

import java.io.Serializable;

/**
 * Authenticated user kept in the HTTP session.
 *
 * @param personId person primary key
 * @param fullName display name
 * @param role     authorization role
 */
public record SessionUser(String personId, String fullName, Role role) implements Serializable {

    private static final long serialVersionUID = 1L;

    /** @return person primary key */
    public String getPersonId() {
        return personId;
    }

    /** @return display name */
    public String getFullName() {
        return fullName;
    }

    /** @return authorization role */
    public Role getRole() {
        return role;
    }
}
