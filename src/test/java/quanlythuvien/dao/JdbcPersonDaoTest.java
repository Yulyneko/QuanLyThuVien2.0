package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JDBC wiring tests for reader profile reads.
 */
@DisplayName("JdbcPersonDao - reader profile statements")
class JdbcPersonDaoTest {

    private static final String READER_ID = "PSN1A2B3C4D";
    private static final String ESCAPED_PATTERN = "%50\\%\\_x%";

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcPersonDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcPersonDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("search escapes LIKE wildcards and binds the paging window")
    void search_BindsEscapedPatternAndPaging() {
        dao.search("50%_x", 2, 10);

        for (int index = 1; index <= 4; index++) {
            assertThat(statement.calls("setString").get(index - 1))
                    .containsExactly(index, ESCAPED_PATTERN);
        }
        assertThat(statement.calls("setInt").get(0)).containsExactly(5, 10);
        assertThat(statement.calls("setLong").get(0)).containsExactly(6, 10L);
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("LIKE ? ESCAPE"));
        assertThat(preparedSql()).anyMatch(sql ->
                sql.contains("ORDER BY p.full_name, p.id LIMIT ? OFFSET ?"));
        assertThat(preparedSql()).anyMatch(sql ->
                sql.contains("JOIN reader_detail rd ON rd.person_id = p.id"));
    }

    @Test
    @DisplayName("a blank keyword binds null so the filter is skipped")
    void search_WithBlankKeyword_BindsNull() {
        dao.search("   ", 1, 20);

        assertThat(statement.calls("setString").get(0)).containsExactly(1, null);
    }

    @Test
    @DisplayName("count runs the same filter and reads one long")
    void count_BindsPatternAndReadsTotal() {
        resultSet.sequence("next", true);
        resultSet.on("getLong", args -> 7L);

        assertThat(dao.count("an")).isEqualTo(7L);
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("SELECT COUNT(*) FROM person p"));
        assertThat(statement.calls("setString")).hasSize(4);
    }

    @Test
    @DisplayName("find maps every profile column")
    void find_WithRow_MapsAllFields() {
        resultSet.sequence("next", true, false);
        resultSet.on("getString", args -> switch ((String) args[0]) {
            case "id" -> READER_ID;
            case "username" -> "sv01";
            case "full_name" -> "Nguyễn Văn A";
            case "email" -> "a@example.com";
            case "phone" -> "0901234567";
            case "address" -> "Hà Nội";
            case "card_number" -> "CARD-001";
            case "reader_type" -> "STUDENT";
            default -> null;
        });
        resultSet.on("getBoolean", args -> false);
        resultSet.on("getInt", args -> 3);
        resultSet.on("getObject", args -> "membership_date".equals(args[0])
                ? LocalDate.of(2024, 9, 1)
                : LocalDateTime.of(2026, 12, 1, 10, 0));

        Optional<ReaderProfile> found = dao.find(READER_ID);

        assertThat(found).isPresent();
        ReaderProfile profile = found.get();
        assertThat(profile.getPersonId()).isEqualTo(READER_ID);
        assertThat(profile.getUsername()).isEqualTo("sv01");
        assertThat(profile.getReaderType()).isEqualTo(ReaderType.STUDENT);
        assertThat(profile.getMembershipDate()).hasToString("2024-09-01");
        assertThat(profile.isActive()).isFalse();
        assertThat(profile.getLockedUntil()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));
        assertThat(profile.getMaxBooksAllowed()).isEqualTo(3);
        assertThat(statement.calls("setString").get(0)).containsExactly(1, READER_ID);
    }

    @Test
    @DisplayName("find returns empty for an unknown id")
    void find_WithoutRow_ReturnsEmpty() {
        resultSet.sequence("next", false);

        assertThat(dao.find("PSN404")).isEmpty();
    }

    @Test
    @DisplayName("find skips blank ids without touching the pool")
    void find_WithBlankId_ReturnsEmpty() {
        assertThat(dao.find("  ")).isEmpty();
        assertThat(connection.count("prepareStatement")).isZero();
    }

    @Test
    @DisplayName("search wraps SQL failures")
    void search_OnSqlFailure_Wraps() {
        connection.failWith("prepareStatement", new SQLException("boom"));

        assertThatThrownBy(() -> dao.search("an", 1, 10))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("search pages are floored at one")
    void search_WithZeroPage_BindsFirstWindow() {
        dao.search(null, 0, 0);

        assertThat(statement.calls("setInt").get(0)).containsExactly(5, 1);
        assertThat(statement.calls("setLong").get(0)).containsExactly(6, 0L);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }
}
