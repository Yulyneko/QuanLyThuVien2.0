package quanlythuvien.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.servlet.http.HttpSession;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Session revocation registry: every session bound to a person is invalidated
 * together and already-invalid sessions never break the operation.
 */
@DisplayName("SessionRegistry - per-person session revocation")
class SessionRegistryTest {

    @Test
    @DisplayName("invalidateUser invalidates every session registered for the person")
    void invalidateUser_InvalidatesAllRegisteredSessions() {
        HttpSession first = mock(HttpSession.class);
        HttpSession second = mock(HttpSession.class);
        SessionRegistry.register("SESSION-REG-1", first);
        SessionRegistry.register("SESSION-REG-1", second);

        SessionRegistry.invalidateUser("SESSION-REG-1");

        verify(first, times(1)).invalidate();
        verify(second, times(1)).invalidate();
        SessionRegistry.invalidateUser("SESSION-REG-1");
        verify(first, times(1)).invalidate();
    }

    @Test
    @DisplayName("unregister removes a session without invalidating it")
    void unregister_RemovesSessionBeforeInvalidation() {
        HttpSession session = mock(HttpSession.class);
        SessionRegistry.register("SESSION-REG-2", session);

        SessionRegistry.unregister(session);
        SessionRegistry.invalidateUser("SESSION-REG-2");

        verify(session, never()).invalidate();
    }

    @Test
    @DisplayName("an already-invalidated session does not abort revocation")
    void invalidateUser_IgnoresAlreadyInvalidatedSession() {
        HttpSession expired = mock(HttpSession.class);
        HttpSession active = mock(HttpSession.class);
        doThrow(new IllegalStateException("expired")).when(expired).invalidate();
        SessionRegistry.register("SESSION-REG-3", expired);
        SessionRegistry.register("SESSION-REG-3", active);

        assertThatCode(() -> SessionRegistry.invalidateUser("SESSION-REG-3"))
                .doesNotThrowAnyException();

        verify(expired, times(1)).invalidate();
        verify(active, times(1)).invalidate();
    }
}
