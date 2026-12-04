package quanlythuvien;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.servlet.http.HttpServlet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Build wiring - servlet API stack")
class BuildWiringTest {

    @Test
    @DisplayName("resolves javax.servlet (Tomcat 9) on the classpath")
    void usesJavaxServletApi() {
        String servletPackage = HttpServlet.class.getPackage().getName();

        assertThat(servletPackage).startsWith("javax.servlet");
    }

    @Test
    @DisplayName("does not leak jakarta.servlet onto the classpath")
    void doesNotExposeJakartaServletApi() {
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("jakarta.servlet.http.HttpServlet"));
    }
}
