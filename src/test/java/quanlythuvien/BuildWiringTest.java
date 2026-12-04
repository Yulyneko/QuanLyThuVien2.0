package quanlythuvien;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.servlet.http.HttpServlet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Build wiring - servlet API stack")
class BuildWiringTest {

    private static final int MIN_SPEC_MAJOR = 3;
    private static final int MIN_SPEC_MINOR = 1;

    @Test
    @DisplayName("resolves javax.servlet (Tomcat 8.5/9) on the classpath")
    void usesJavaxServletApi() {
        String servletPackage = HttpServlet.class.getPackage().getName();

        assertThat(servletPackage).startsWith("javax.servlet");
    }

    @Test
    @DisplayName("targets Servlet specification 3.1 or newer")
    void servletSpecIsAtLeast31() {
        String specVersion = HttpServlet.class.getPackage().getSpecificationVersion();

        assertThat(specVersion).as("servlet API specification version").isNotNull();
        String[] parts = specVersion.split("\\.");
        assertThat(parts).hasSizeGreaterThanOrEqualTo(2);

        int major = Integer.parseInt(parts[0]);
        int minor = Integer.parseInt(parts[1]);

        assertThat(major)
                .as("servlet spec major version (%s)", specVersion)
                .isGreaterThanOrEqualTo(MIN_SPEC_MAJOR);
        if (major == MIN_SPEC_MAJOR) {
            assertThat(minor)
                    .as("servlet spec minor version (%s)", specVersion)
                    .isGreaterThanOrEqualTo(MIN_SPEC_MINOR);
        }
    }

    @Test
    @DisplayName("does not leak jakarta.servlet onto the classpath")
    void doesNotExposeJakartaServletApi() {
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("jakarta.servlet.http.HttpServlet"));
    }
}
