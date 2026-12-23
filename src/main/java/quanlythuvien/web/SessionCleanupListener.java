package quanlythuvien.web;

import javax.servlet.http.HttpSessionEvent;
import javax.servlet.http.HttpSessionListener;

/**
 * Drops destroyed sessions from {@link SessionRegistry} so runtime expiry does
 * not leave stale references behind.
 */
public class SessionCleanupListener implements HttpSessionListener {

    @Override
    public void sessionCreated(HttpSessionEvent event) {
        // Sessions are registered only after a successful login.
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        SessionRegistry.unregister(event.getSession());
    }
}
