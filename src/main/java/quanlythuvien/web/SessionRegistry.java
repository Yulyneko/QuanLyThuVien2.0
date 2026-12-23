package quanlythuvien.web;

import javax.servlet.http.HttpSession;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks the active HTTP sessions bound to each signed-in person so they can
 * be revoked together, for example after a password change or a card lock.
 */
public final class SessionRegistry {

    private static final ConcurrentHashMap<String, Set<HttpSession>> SESSIONS =
            new ConcurrentHashMap<>();

    private SessionRegistry() {
    }

    /**
     * Associates a session with a person.
     *
     * @param personId person primary key
     * @param session  authenticated session
     */
    public static void register(String personId, HttpSession session) {
        if (personId == null || session == null) {
            return;
        }
        SESSIONS.computeIfAbsent(personId, key -> ConcurrentHashMap.newKeySet()).add(session);
    }

    /**
     * Invalidates every tracked session of a person and clears its entry.
     * Sessions already invalidated by the container are ignored.
     *
     * @param personId person primary key
     */
    public static void invalidateUser(String personId) {
        if (personId == null) {
            return;
        }
        Set<HttpSession> sessions = SESSIONS.remove(personId);
        if (sessions == null) {
            return;
        }
        for (HttpSession session : sessions) {
            try {
                session.invalidate();
            } catch (IllegalStateException ignored) {
                // Session was already invalidated or expired by the container.
            }
        }
    }

    /**
     * Removes a session that has expired or been invalidated.
     *
     * @param session session being destroyed
     */
    public static void unregister(HttpSession session) {
        if (session == null) {
            return;
        }
        for (String personId : SESSIONS.keySet()) {
            SESSIONS.computeIfPresent(personId, (id, sessions) -> {
                sessions.remove(session);
                return sessions.isEmpty() ? null : sessions;
            });
        }
    }
}
