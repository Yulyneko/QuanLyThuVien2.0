package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.ReportDao.OverdueLoan;
import quanlythuvien.dao.ReportDao.TopBook;
import quanlythuvien.model.LoanStatus;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * SQL paging and count queries of {@link JdbcReportDao}.
 */
@DisplayName("JdbcReportDao - phan trang bao cao bang LIMIT/OFFSET")
class JdbcReportDaoTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcReportDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcReportDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("topBooksPage dung LIMIT ? OFFSET ? va bind dung thu tu")
    void topBooksPage_BindsLimitThenOffset() throws Exception {
        resultSet.on("next", args -> resultSet.count("next") == 1);
        resultSet.sequence("getString", "D1", "Java", "BOOK");
        resultSet.result("getLong", 7L);

        List<TopBook> rows = dao.topBooksPage(20, 40);

        assertThat(rows).containsExactly(new TopBook("D1", "Java", "BOOK", 7L));
        assertThat(preparedSql().get(0)).contains("LIMIT ? OFFSET ?");
        assertThat(statement.calls("setInt").get(0)).containsExactly(1, 20);
        assertThat(statement.calls("setInt").get(1)).containsExactly(2, 40);
    }

    @Test
    @DisplayName("topBooksPage chan limit va offset am")
    void topBooksPage_ClampsLimitAndOffset() {
        dao.topBooksPage(0, -5);

        assertThat(statement.calls("setInt").get(0)).containsExactly(1, 1);
        assertThat(statement.calls("setInt").get(1)).containsExactly(2, 0);
    }

    @Test
    @DisplayName("countTopBooks tra ve tong so tai lieu")
    void countTopBooks_ReturnsCount() throws Exception {
        resultSet.on("next", args -> resultSet.count("next") == 1);
        resultSet.result("getLong", 42L);

        assertThat(dao.countTopBooks()).isEqualTo(42L);
        assertThat(preparedSql().get(0)).isEqualTo("SELECT COUNT(*) FROM document_item");
    }

    @Test
    @DisplayName("overduePage bind ngay, limit, offset dung thu tu va map du lieu")
    void overduePage_BindsTodayThenLimitThenOffset() throws Exception {
        resultSet.on("next", args -> resultSet.count("next") == 1);
        resultSet.sequence("getString", "L1", "R1", "An", "C001", "Java", "B001", "BORROWED");
        resultSet.result("getDate", Date.valueOf(TODAY.minusDays(3)));
        resultSet.result("getInt", 3);

        List<OverdueLoan> rows = dao.overduePage(TODAY, 10, 20);

        assertThat(rows).containsExactly(new OverdueLoan("L1", "R1", "An", "C001",
                "Java", "B001", TODAY.minusDays(3), LoanStatus.BORROWED, 3));
        String sql = preparedSql().get(0);
        assertThat(sql).contains("DATEDIFF(?, l.due_date)");
        assertThat(sql).contains("LIMIT ? OFFSET ?");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, TODAY);
        assertThat(statement.calls("setObject").get(1)).containsExactly(2, TODAY);
        assertThat(statement.calls("setInt").get(0)).containsExactly(3, 10);
        assertThat(statement.calls("setInt").get(1)).containsExactly(4, 20);
    }

    @Test
    @DisplayName("countOverdue loc theo ngay va khong phan trang")
    void countOverdue_BindsTodayAndCounts() throws Exception {
        resultSet.on("next", args -> resultSet.count("next") == 1);
        resultSet.result("getLong", 4L);

        assertThat(dao.countOverdue(TODAY)).isEqualTo(4L);
        String sql = preparedSql().get(0);
        assertThat(sql).contains("COUNT(*)");
        assertThat(sql).contains("l.due_date < ?");
        assertThat(sql).doesNotContain("LIMIT");
        assertThat(statement.calls("setObject").get(0)).containsExactly(1, TODAY);
    }

    @Test
    @DisplayName("loi SQL duoc boc trong DataAccessException")
    void topBooksPage_SqlFailure_IsWrapped() {
        statement.failWith("executeQuery", new SQLException("boom"));

        assertThatThrownBy(() -> dao.topBooksPage(20, 0))
                .isInstanceOf(DataAccessException.class);
    }

    private List<String> preparedSql() {
        List<String> sql = new ArrayList<>();
        for (Object[] call : connection.calls("prepareStatement")) {
            sql.add((String) call[0]);
        }
        return sql;
    }
}
