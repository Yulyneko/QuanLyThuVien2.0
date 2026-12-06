package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.DocumentForm;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JDBC wiring tests for document writes.
 */
@DisplayName("JdbcDocumentWriteDao - document and book-detail statements")
class JdbcDocumentWriteDaoTest {

    private FakeJdbc connection;
    private FakeJdbc statement;
    private FakeJdbc resultSet;
    private JdbcDocumentWriteDao dao;

    @BeforeEach
    void setUp() {
        connection = FakeJdbc.create();
        statement = FakeJdbc.create();
        resultSet = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));
        statement.on("executeQuery", args -> resultSet.proxy(ResultSet.class));
        dao = new JdbcDocumentWriteDao(() -> connection.proxy(Connection.class));
    }

    @Test
    @DisplayName("create binds the generated id to the id column, then the form fields")
    void create_BindsGeneratedIdBeforeFormFields() {
        statement.sequence("executeUpdate", 1);

        String documentId = dao.create(bookForm());

        assertThat(statement.calls("setString").get(0)).containsExactly(1, documentId);
        assertThat(statement.calls("setString").get(1)).containsExactly(2, "BOOK");
        assertThat(statement.calls("setString").get(2)).containsExactly(3, "Lập trình Java");
    }

    @Test
    @DisplayName("creating a book writes document_item and book_detail in one transaction")
    void create_WithBook_WritesBothTablesAndCommits() {
        statement.sequence("executeUpdate", 1);

        String documentId = dao.create(bookForm());

        assertThat(documentId).startsWith("DOC").hasSize(11);
        assertThat(connection.calls("setAutoCommit").get(0)).containsExactly(false);
        assertThat(connection.count("commit")).isEqualTo(1);
        assertThat(statement.count("executeUpdate")).isEqualTo(2);
    }

    @Test
    @DisplayName("the connection is returned with auto-commit restored")
    void create_RestoresAutoCommit() {
        statement.sequence("executeUpdate", 1);

        dao.create(bookForm());

        assertThat(connection.calls("setAutoCommit")).hasSize(2);
        assertThat(connection.calls("setAutoCommit").get(1)).containsExactly(true);
    }

    @Test
    @DisplayName("creating a magazine writes only document_item")
    void create_WithMagazine_WritesOneTable() {
        DocumentForm form = bookForm();
        form.setDocType("MAGAZINE");
        statement.sequence("executeUpdate", 1);

        dao.create(form);

        assertThat(statement.count("executeUpdate")).isEqualTo(1);
        assertThat(connection.count("commit")).isEqualTo(1);
    }

    @Test
    @DisplayName("updating a book writes both tables")
    void update_WithBook_WritesBothTables() {
        statement.sequence("executeUpdate", 1);

        dao.update("DOC1", bookForm());

        assertThat(statement.count("executeUpdate")).isEqualTo(2);
        assertThat(connection.count("commit")).isEqualTo(1);
    }

    @Test
    @DisplayName("updating to a non-book removes stale book detail")
    void update_WithMagazine_DeletesBookDetail() {
        DocumentForm form = bookForm();
        form.setDocType("MAGAZINE");
        statement.sequence("executeUpdate", 1);

        dao.update("DOC1", form);

        assertThat(preparedSql()).anyMatch(sql -> sql.contains("DELETE FROM book_detail"));
    }

    @Test
    @DisplayName("updating an unknown document rolls back and fails")
    void update_WithUnknownDocument_RollsBack() {
        statement.sequence("executeUpdate", 0, 1);

        assertThatThrownBy(() -> dao.update("DOC404", bookForm()))
                .isInstanceOf(DocumentMissingException.class)
                .hasMessageContaining("DOC404");
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
    }

    @Test
    @DisplayName("a SQL failure rolls back and wraps the cause")
    void create_OnSqlFailure_RollsBackAndWraps() {
        SQLException failure = new SQLException("boom");
        statement.failWith("executeUpdate", failure);

        assertThatThrownBy(() -> dao.create(bookForm()))
                .isInstanceOf(DataAccessException.class)
                .hasCause(failure);
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
    }

    @Test
    @DisplayName("findForm maps every column")
    void findForm_WithRow_MapsAllFields() throws Exception {
        resultSet.sequence("next", true, false);
        resultSet.on("getString", args -> {
            String column = (String) args[0];
            return switch (column) {
                case "id" -> "DOC1";
                case "doc_type" -> "BOOK";
                case "title" -> "Java";
                case "category_id" -> "CNTT";
                case "publisher_id" -> "P1";
                case "loan_policy_id" -> "LP1";
                case "description" -> "Giáo trình";
                case "isbn" -> "978-1";
                default -> null;
            };
        });
        resultSet.on("getInt", args -> "publish_year".equals(args[0]) ? 2020 : 320);
        resultSet.result("getBigDecimal", new BigDecimal("150000.00"));
        resultSet.result("wasNull", false);

        Optional<DocumentForm> form = dao.findForm("DOC1");

        assertThat(form).isPresent();
        assertThat(form.get().getDocumentId()).isEqualTo("DOC1");
        assertThat(form.get().getTitle()).isEqualTo("Java");
        assertThat(form.get().getPublishYear()).isEqualTo("2020");
        assertThat(form.get().getPrice()).isEqualTo("150000.00");
        assertThat(form.get().getPageCount()).isEqualTo("320");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "DOC1");
    }

    @Test
    @DisplayName("findForm returns empty for an unknown id")
    void findForm_WithoutRow_ReturnsEmpty() {
        resultSet.sequence("next", false);

        assertThat(dao.findForm("DOC404")).isEmpty();
    }

    @Test
    @DisplayName("findForm skips blank ids without touching the pool")
    void findForm_WithBlankId_ReturnsEmpty() {
        assertThat(dao.findForm("  ")).isEmpty();
        assertThat(connection.count("prepareStatement")).isZero();
    }

    @Test
    @DisplayName("findForm wraps SQL failures")
    void findForm_OnSqlFailure_Wraps() {
        connection.failWith("prepareStatement", new SQLException("boom"));

        assertThatThrownBy(() -> dao.findForm("DOC1"))
                .isInstanceOf(DataAccessException.class);
    }

    private List<String> preparedSql() {
        return connection.calls("prepareStatement").stream()
                .map(arguments -> (String) arguments[0])
                .toList();
    }

    private static DocumentForm bookForm() {
        DocumentForm form = new DocumentForm();
        form.setTitle("Lập trình Java");
        form.setDocType("BOOK");
        form.setCategoryId("CNTT");
        form.setPublisherId("P1");
        form.setPublishYear("2020");
        form.setPrice("150000");
        form.setLoanPolicyId("LP1");
        form.setDescription("Giáo trình");
        form.setIsbn("978-1");
        form.setPageCount("320");
        return form;
    }
}
