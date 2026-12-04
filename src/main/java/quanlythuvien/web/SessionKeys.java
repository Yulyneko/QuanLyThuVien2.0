package quanlythuvien.web;

/**
 * Names of HTTP session and request attributes shared by the web layer.
 */
public final class SessionKeys {

    /** Session attribute holding the authenticated {@code SessionUser}. */
    public static final String USER = "sessionUser";

    /** Session and request attribute holding the CSRF token. */
    public static final String CSRF_TOKEN = "csrfToken";

    private SessionKeys() {
    }
}
