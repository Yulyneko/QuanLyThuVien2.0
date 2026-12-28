package quanlythuvien.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.error.LibraryException;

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
        assertThat(statement.count("executeUpdate")).isEqualTo(3);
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
    @DisplayName("creating a magazine writes document_item and magazine_detail, no book detail")
    void create_WithMagazine_WritesNoBookDetail() {
        DocumentForm form = bookForm();
        form.setDocType("MAGAZINE");
        form.setIssueNumber("12");
        form.setFrequency("Hàng tháng");
        statement.sequence("executeUpdate", 1);

        dao.create(form);

        assertThat(statement.count("executeUpdate")).isEqualTo(3);
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("INTO book_detail")
                || sql.contains("FROM book_detail"));
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("INSERT INTO magazine_detail"));
        assertThat(connection.count("commit")).isEqualTo(1);
    }

    @Test
    @DisplayName("creating an ebook and a research report writes their detail tables")
    void create_WithEbookAndReport_WritesTheirDetailTables() {
        DocumentForm ebook = bookForm();
        ebook.setDocType("EBOOK");
        ebook.setFileFormat("PDF");
        ebook.setFileSizeMb("12.5");
        ebook.setDownloadLink("https://example.test/book.pdf");
        statement.sequence("executeUpdate", 1);

        dao.create(ebook);

        assertThat(preparedSql()).anyMatch(sql -> sql.contains("INSERT INTO ebook_detail"));
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("INTO book_detail")
                || sql.contains("FROM book_detail"));

        DocumentForm report = bookForm();
        report.setDocType("RESEARCH_REPORT");
        report.setInstitution("Đại học Đà Nẵng");
        report.setResearchField("Công nghệ thông tin");
        statement = FakeJdbc.create();
        connection.on("prepareStatement", args -> statement.proxy(PreparedStatement.class));

        dao.create(report);

        assertThat(preparedSql()).anyMatch(sql -> sql.contains("INSERT INTO research_report_detail"));
        assertThat(statement.calls("setString")).anyMatch(args -> args.length == 2
                && "Đại học Đà Nẵng".equals(args[1]));
    }

    @Test
    @DisplayName("creating a document reuses existing authors and inserts new ones")
    void create_WithAuthors_WritesDocumentAuthorRows() {
        DocumentForm form = bookForm();
        form.setAuthors("Nguyễn Văn A, Trần B, Nguyễn Văn A");
        resultSet.sequence("next", false, true, false);
        resultSet.sequence("getString", "AU001");
        statement.sequence("executeUpdate", 1);

        dao.create(form);

        assertThat(statement.count("executeUpdate")).isEqualTo(6);
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("SELECT id FROM author"));
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("INSERT INTO author"));
        assertThat(preparedSql().stream().filter(sql -> sql.contains("INSERT INTO document_author")).count())
                .isEqualTo(2);
        assertThat(statement.calls("setString")).anyMatch(args -> args.length == 2
                && "Nguyễn Văn A".equals(args[1]));
        assertThat(statement.calls("setString")).anyMatch(args -> args.length == 2
                && "AU001".equals(args[1]));
    }

    @Test
    @DisplayName("updating a book writes both tables and refreshes author links")
    void update_WithBook_WritesBothTables() {
        statement.sequence("executeUpdate", 1);

        dao.update("DOC1", bookForm());

        assertThat(statement.count("executeUpdate")).isEqualTo(6);
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("DELETE FROM document_author"));
        assertThat(preparedSql()).noneMatch(sql -> sql.contains("DELETE FROM book_detail"));
        assertThat(connection.count("commit")).isEqualTo(1);
    }

    @Test
    @DisplayName("authorNamesOf maps rows in query order")
    void authorNamesOf_WithRows_ReturnsNames() {
        resultSet.sequence("next", true, true, false);
        resultSet.sequence("getString", "Nguyễn Văn A", "Trần B");

        assertThat(dao.authorNamesOf("DOC1")).containsExactly("Nguyễn Văn A", "Trần B");
        assertThat(statement.calls("setString").get(0)).containsExactly(1, "DOC1");
    }

    @Test
    @DisplayName("authorNamesOf skips blank ids without touching the pool")
    void authorNamesOf_WithBlankId_ReturnsEmpty() {
        assertThat(dao.authorNamesOf("  ")).isEmpty();
        assertThat(connection.count("prepareStatement")).isZero();
    }

    @Test
    @DisplayName("updating to a non-book removes stale book detail")
    void update_WithMagazine_DeletesBookDetail() {
        DocumentForm form = bookForm();
        form.setDocType("MAGAZINE");
        statement.sequence("executeUpdate", 1);

        dao.update("DOC1", form);

        assertThat(preparedSql()).anyMatch(sql -> sql.contains("DELETE FROM book_detail"));
        assertThat(preparedSql()).anyMatch(sql -> sql.contains("INSERT INTO magazine_detail"));
    }

    @Test
    @DisplayName("changing doc_type is rejected when the document already has copies")
    void update_ChangingTypeWithCopies_Rejected() {
        resultSet.sequence("next", true, true);
        resultSet.on("getString", args -> "BOOK");
        resultSet.on("getInt", args -> 1);
        DocumentForm form = bookForm();
        form.setDocType("EBOOK");

        assertThatThrownBy(() -> dao.update("DOC1", form))
                .isInstanceOf(LibraryException.class)
                .hasMessage("Không thể đổi loại tài liệu khi đã có bản sao");
        assertThat(connection.count("rollback")).isEqualTo(1);
        assertThat(connection.count("commit")).isZero();
        assertThat(preparedSql()).noneMatch(sql -> sql.startsWith("UPDATE document_item"));
    }

    @Test
    @DisplayName("changing doc_type is allowed when the document has no copies")
    void update_ChangingTypeWithoutCopies_Allowed() {
        resultSet.sequence("next", true, true);
        resultSet.on("getString", args -> "BOOK");
        resultSet.on("getInt", args -> 0);
        statement.sequence("executeUpdate", 1);
        DocumentForm form = bookForm();
        form.setDocType("EBOOK");

        dao.update("DOC1", form);

        assertThat(preparedSql()).anyMatch(sql -> sql.startsWith("UPDATE document_item"));
        assertThat(connection.count("commit")).isEqualTo(1);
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
                case "edition" -> "2";
                default -> null;
            };
        });
        resultSet.on("getInt", args -> "publish_year".equals(args[0]) ? 2020 : 320);
        resultSet.on("getBigDecimal", args -> "price".equals(args[0])
                ? new BigDecimal("150000.00") : null);
        resultSet.result("wasNull", false);

        Optional<DocumentForm> form = dao.findForm("DOC1");

        assertThat(form).isPresent();
        assertThat(form.get().getDocumentId()).isEqualTo("DOC1");
        assertThat(form.get().getTitle()).isEqualTo("Java");
        assertThat(form.get().getPublishYear()).isEqualTo("2020");
        assertThat(form.get().getPrice()).isEqualTo("150000.00");
        assertThat(form.get().getPageCount()).isEqualTo("320");
        assertThat(form.get().getEdition()).isEqualTo("2");
        assertThat(form.get().getIssueNumber()).isNull();
        assertThat(form.get().getFileSizeMb()).isNull();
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
