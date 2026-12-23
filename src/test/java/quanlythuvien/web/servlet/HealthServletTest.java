package quanlythuvien.web.servlet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("HealthServlet - database readiness probe")
class HealthServletTest {

    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final StringWriter body = new StringWriter();

    private String call(BooleanSupplier supplier) throws Exception {
        when(response.getWriter()).thenReturn(new PrintWriter(body));
        new HealthServlet() {
            @Override
            protected boolean isHealthy() {
                return supplier.getAsBoolean();
            }
        }.doGet(request, response);
        return body.toString();
    }

    @Test
    @DisplayName("healthy database answers 200 OK as plain text")
    void get_Healthy_ReturnsOk() throws Exception {
        String text = call(() -> true);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        verify(response).setContentType("text/plain;charset=UTF-8");
        assertThat(text).isEqualTo("OK");
    }

    @Test
    @DisplayName("unhealthy database answers 503 DOWN")
    void get_Unhealthy_ReturnsServiceUnavailable() throws Exception {
        String text = call(() -> false);

        verify(response).setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        verify(response).setContentType("text/plain;charset=UTF-8");
        assertThat(text).isEqualTo("DOWN");
    }

    @Test
    @DisplayName("a failing health check answers 503 DOWN instead of throwing")
    void get_FailingCheck_ReturnsServiceUnavailable() throws Exception {
        String text = call(() -> {
            throw new IllegalStateException("pool unavailable");
        });

        verify(response).setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        assertThat(text).isEqualTo("DOWN");
    }
}
