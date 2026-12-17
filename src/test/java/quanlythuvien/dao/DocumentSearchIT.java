package quanlythuvien.dao;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import quanlythuvien.model.Document;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Real-database proof that the catalog keyword covers title, Dewey/LoC code
 * and ISBN (Y7 of the assignment asks for search and classification).
 * <p>
 * Runs only when {@code DB_IT_URL} is set. Rows carry an {@code ITS} prefix and
 * are removed around every test.
 * </p>
 */
@Tag("integration")
@DisplayName("DocumentSearchIT - tim theo tieu de, ma phan loai va ISBN tren DB that")
class DocumentSearchIT {

    private static final String POLICY_ID = "ITSP1";
    private static final String CATEGORY_ID = "ITSC1";
    private static final String DEWEY_CODE = "005.133";
    private static final String ISBN = "978-ITS-0001";
    private static final String BOOK_ID = "ITSDOC1";
    private static final String BOOK_TITLE = "ITS Java programming";
    private static final String MAGAZINE_ID = "ITSDOC2";
    private static final String MAGAZINE_TITLE = "ITS Tin hoc va doi song";
    private static final int PAGE_SIZE = 20;

    private static HikariDataSource dataSource;
    private JdbcDocumentDao dao;

    @BeforeAll
    static void openPool() {
        String url = System.getenv("DB_IT_URL");
        assumeTrue(url != null && !url.isBlank(),
                "DB_IT_URL is not set, skipping the real-database test");
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(System.getenv().getOrDefault("DB_IT_USER", "root"));
        config.setPassword(System.getenv().getOrDefault("DB_IT_PASSWORD", ""));
        config.setMaximumPoolSize(4);
        dataSource = new HikariDataSource(config);
    }

    @AfterAll
    static void closePool() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @BeforeEach
    void seed() throws SQLException {
        clean();
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "INSERT IGNORE INTO loan_policy (id, name, loan_days, max_renewals) "
                    + "VALUES (?, 'ITS policy', 14, 1)", POLICY_ID);
            execute(connection, "INSERT IGNORE INTO category (id, name, classification_code) "
                    + "VALUES (?, 'ITS Computer science', ?)", CATEGORY_ID, DEWEY_CODE);
            execute(connection, "INSERT IGNORE INTO document_item "
                    + "(id, doc_type, title, category_id, price, loan_policy_id) "
                    + "VALUES (?, 'BOOK', ?, ?, 100000.00, ?)",
                    BOOK_ID, BOOK_TITLE, CATEGORY_ID, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO book_detail (document_id, isbn, page_count) "
                    + "VALUES (?, ?, 320)", BOOK_ID, ISBN);
            execute(connection, "INSERT IGNORE INTO document_item "
                    + "(id, doc_type, title, price, loan_policy_id) "
                    + "VALUES (?, 'MAGAZINE', ?, 50000.00, ?)",
                    MAGAZINE_ID, MAGAZINE_TITLE, POLICY_ID);
            execute(connection, "INSERT IGNORE INTO author (id, full_name) VALUES (?, ?), (?, ?)",
                    "ITSAU1", "ITS Author B", "ITSAU2", "ITS Author A");
            execute(connection, "INSERT IGNORE INTO document_author (document_id, author_id) "
                    + "VALUES (?, ?), (?, ?)", BOOK_ID, "ITSAU1", BOOK_ID, "ITSAU2");
        }
        dao = new JdbcDocumentDao(dataSource::getConnection);
    }

    @AfterEach
    void cleanUp() throws SQLException {
        clean();
    }

    @Test
    @DisplayName("tu khoa khop ma Dewey cua the loai")
    void search_ByClassificationCode_FindsDocument() {
        List<Document> rows = dao.search(DEWEY_CODE, null, 1, PAGE_SIZE);

        assertThat(ids(rows)).contains(BOOK_ID).doesNotContain(MAGAZINE_ID);
    }

    @Test
    @DisplayName("tu khoa khop ISBN trong book_detail")
    void search_ByIsbn_FindsDocument() {
        List<Document> rows = dao.search(ISBN, null, 1, PAGE_SIZE);

        assertThat(ids(rows)).containsExactly(BOOK_ID);
    }

    @Test
    @DisplayName("tu khoa khop tieu de, va count() khop so dong tra ve")
    void search_ByTitle_AndCountAgree() {
        List<Document> rows = dao.search("Java programming", null, 1, PAGE_SIZE);

        assertThat(ids(rows)).contains(BOOK_ID);
        assertThat(dao.count("Java programming", null)).isEqualTo(rows.size());
    }

    @Test
    @DisplayName("loc theo the loai van chay khi tu khoa trong")
    void search_WithCategoryOnly_StaysInsideCategory() {
        List<Document> rows = dao.search(null, CATEGORY_ID, 1, PAGE_SIZE);

        assertThat(ids(rows)).containsExactly(BOOK_ID);
        assertThat(dao.count(null, CATEGORY_ID)).isEqualTo(1L);
    }

    @Test
    @DisplayName("nhieu tac gia duoc gop thanh mot dong va giu nguyen so ban sao")
    void search_WithTwoAuthors_JoinsNamesAndKeepsOneRow() {
        List<Document> rows = dao.search(ISBN, null, 1, PAGE_SIZE);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getAuthors()).isEqualTo("ITS Author A, ITS Author B");
        assertThat(rows.get(0).getTotalCopies()).isZero();
    }

    private static List<String> ids(List<Document> rows) {
        return rows.stream().map(Document::getId).toList();
    }

    private void clean() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            execute(connection, "DELETE FROM document_item WHERE id LIKE 'ITS%'");
            execute(connection, "DELETE FROM author WHERE id LIKE 'ITS%'");
            execute(connection, "DELETE FROM category WHERE id LIKE 'ITS%'");
            execute(connection, "DELETE FROM loan_policy WHERE id LIKE 'ITS%'");
        }
    }

    private static void execute(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) {
                statement.setObject(index + 1, values[index]);
            }
            statement.executeUpdate();
        }
    }
}
