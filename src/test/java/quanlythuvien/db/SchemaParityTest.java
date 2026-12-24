package quanlythuvien.db;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards that the two in-repo schema copies stay identical.
 * <p>
 * Controller ruling R1: only the copies inside {@code src/} are compared. The
 * canonical file under {@code QuanLyThuVien/database/} is gitignored and absent
 * on CI, so it must never be read by this test.
 * </p>
 */
@DisplayName("Schema parity - main and test copies")
class SchemaParityTest {

    private static final Path MAIN_SCHEMA = Path.of("src", "main", "resources", "schema.sql");
    private static final Path TEST_SCHEMA = Path.of("src", "test", "resources", "schema.sql");

    private static final Pattern CREATE_TABLE = Pattern.compile("(?im)^\\s*CREATE\\s+TABLE\\b");
    private static final Pattern CREATE_VIEW = Pattern.compile("(?im)^\\s*CREATE\\s+(?:OR\\s+REPLACE\\s+)?VIEW\\b");
    private static final Pattern CREATE_TRIGGER = Pattern.compile("(?im)^\\s*CREATE\\s+TRIGGER\\b");
    private static final Pattern CREATE_PROCEDURE = Pattern.compile("(?im)^\\s*CREATE\\s+PROCEDURE\\b");

    private static final int EXPECTED_TABLES = 27;
    private static final int EXPECTED_VIEWS = 1;
    private static final int EXPECTED_TRIGGERS = 12;
    private static final int EXPECTED_PROCEDURES = 1;

    @Test
    @DisplayName("main copy has the v4.1 structure counts")
    void mainCopyHasExpectedStructure() throws IOException {
        assertStructure(MAIN_SCHEMA);
    }

    @Test
    @DisplayName("test copy has the v4.1 structure counts")
    void testCopyHasExpectedStructure() throws IOException {
        assertStructure(TEST_SCHEMA);
    }

    @Test
    @DisplayName("main and test copies are identical after comment removal")
    void copiesAreIdenticalAfterCommentRemoval() throws IOException {
        String mainHash = structuralHash(MAIN_SCHEMA);
        String testHash = structuralHash(TEST_SCHEMA);

        assertThat(mainHash)
                .as("SHA-256 of non-comment lines (normalized to LF)%n"
                        + "  main copy: %s%n  test copy: %s%n%s",
                        mainHash, testHash, firstDifference())
                .isEqualTo(testHash);
    }

    private static void assertStructure(Path schema) throws IOException {
        String sql = structuralText(schema);

        assertThat(count(sql, CREATE_TABLE)).as("CREATE TABLE count in %s", schema).isEqualTo(EXPECTED_TABLES);
        assertThat(count(sql, CREATE_VIEW)).as("CREATE VIEW count in %s", schema).isEqualTo(EXPECTED_VIEWS);
        assertThat(count(sql, CREATE_TRIGGER)).as("CREATE TRIGGER count in %s", schema).isEqualTo(EXPECTED_TRIGGERS);
        assertThat(count(sql, CREATE_PROCEDURE))
                .as("CREATE PROCEDURE count in %s", schema)
                .isEqualTo(EXPECTED_PROCEDURES);
    }

    private static int count(String sql, Pattern pattern) {
        Matcher matcher = pattern.matcher(sql);
        int total = 0;
        while (matcher.find()) {
            total++;
        }
        return total;
    }

    private static String structuralHash(Path schema) throws IOException {
        byte[] hash = sha256(structuralText(schema));
        return HexFormat.of().formatHex(hash);
    }

    private static byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the JVM specification", e);
        }
    }

    /**
     * Reads the schema and returns the lines that carry structure: CRLF is
     * normalized to LF and comment-only lines (trimmed form starts with two
     * hyphens) are dropped so Windows checkouts hash the same as CI.
     */
    private static String structuralText(Path schema) throws IOException {
        String content = Files.readString(schema, StandardCharsets.UTF_8).replace("\r\n", "\n");
        List<String> structuralLines = new ArrayList<>();
        for (String line : content.split("\n", -1)) {
            if (!line.stripLeading().startsWith("--")) {
                structuralLines.add(line);
            }
        }
        return String.join("\n", structuralLines);
    }

    private static String firstDifference() throws IOException {
        List<String> mainLines = List.of(structuralText(MAIN_SCHEMA).split("\n", -1));
        List<String> testLines = List.of(structuralText(TEST_SCHEMA).split("\n", -1));
        int shared = Math.min(mainLines.size(), testLines.size());

        for (int index = 0; index < shared; index++) {
            String mainLine = mainLines.get(index);
            String testLine = testLines.get(index);
            if (!mainLine.equals(testLine)) {
                return String.format("first difference at line %d:%n  main: %s%n  test: %s",
                        index + 1, mainLine, testLine);
            }
        }
        if (mainLines.size() != testLines.size()) {
            return String.format("line count differs: main=%d test=%d", mainLines.size(), testLines.size());
        }
        return "no structural difference found (hashes should match)";
    }
}
