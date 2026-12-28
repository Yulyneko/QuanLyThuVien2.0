package quanlythuvien.dao;

import quanlythuvien.model.CategoryRef;
import quanlythuvien.model.CopyLocation;
import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.Document;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link DocumentDao} backed by MySQL.
 * <p>
 * Every value reaches the statement through a placeholder; only the static
 * ORDER BY / LIMIT / OFFSET fragments are concatenated. User input used with
 * {@code LIKE} is escaped for {@code %}, {@code _} and {@code \} and matched
 * with {@code ESCAPE '\\'}. The keyword is matched against the title, the
 * category's Dewey/LoC code and the book ISBN, so a reader can type any of the
 * three.
 * </p>
 * <p>
 * Availability is counted from {@code document_copy} (BR-04): schema.sql keeps
 * no total/available columns on {@code document_item}; the same count is used
 * by the list/detail queries and their shared filter clauses.
 * </p>
 */
public final class JdbcDocumentDao implements DocumentDao {

    private static final String SELECT_DOCUMENT =
            "SELECT d.id, d.title, c.name AS category_name, p.name AS publisher_name, "
                    + "d.publish_year, c.classification_code, b.isbn, "
                    + "GROUP_CONCAT(DISTINCT a.full_name ORDER BY a.full_name SEPARATOR ', ') AS authors, "
                    + "COUNT(DISTINCT cp.id) AS total_copies, "
                    + "COUNT(DISTINCT CASE WHEN cp.status = 'AVAILABLE' THEN cp.id END) AS available_copies, "
                    + "e.download_link AS ebook_link, d.doc_type, d.description "
                    + "FROM document_item d "
                    + "LEFT JOIN category c ON c.id = d.category_id "
                    + "LEFT JOIN publisher p ON p.id = d.publisher_id "
                    + "LEFT JOIN ebook_detail e ON e.document_id = d.id "
                    + "LEFT JOIN book_detail b ON b.document_id = d.id "
                    + "LEFT JOIN document_author da ON da.document_id = d.id "
                    + "LEFT JOIN author a ON a.id = da.author_id "
                    + "LEFT JOIN document_copy cp ON cp.document_id = d.id ";

    private static final String GROUP_BY =
            "GROUP BY d.id, d.title, c.name, p.name, d.publish_year, "
                    + "c.classification_code, b.isbn, e.download_link, d.doc_type, d.description ";

    private static final String SEARCH_FILTER =
            "WHERE (? IS NULL OR d.title LIKE ? ESCAPE '\\\\' "
                    + "OR c.classification_code LIKE ? ESCAPE '\\\\' "
                    + "OR b.isbn LIKE ? ESCAPE '\\\\') "
                    + "AND (? IS NULL OR d.category_id = ?) "
                    + "AND (? IS NULL OR d.doc_type = ?) "
                    + "AND (? = 0 OR EXISTS (SELECT 1 FROM document_copy av "
                    + "WHERE av.document_id = d.id AND av.status = 'AVAILABLE')) ";

    private static final String ORDER_TITLE = " ORDER BY d.title, d.id LIMIT ? OFFSET ?";
    private static final String ORDER_NEWEST =
            " ORDER BY d.publish_year DESC, d.title, d.id LIMIT ? OFFSET ?";
    private static final String ORDER_AVAILABLE =
            " ORDER BY available_copies DESC, d.title, d.id LIMIT ? OFFSET ?";
    private static final String SORT_NEWEST = "newest";
    private static final String SORT_AVAILABLE = "available";

    private static final String SEARCH_SQL_TITLE =
            SELECT_DOCUMENT + SEARCH_FILTER + GROUP_BY + ORDER_TITLE;
    private static final String SEARCH_SQL_NEWEST =
            SELECT_DOCUMENT + SEARCH_FILTER + GROUP_BY + ORDER_NEWEST;
    private static final String SEARCH_SQL_AVAILABLE =
            SELECT_DOCUMENT + SEARCH_FILTER + GROUP_BY + ORDER_AVAILABLE;

    private static final String COUNT_SQL =
            "SELECT COUNT(*) FROM document_item d "
                    + "LEFT JOIN category c ON c.id = d.category_id "
                    + "LEFT JOIN book_detail b ON b.document_id = d.id " + SEARCH_FILTER;

    private static final String FIND_SQL =
            SELECT_DOCUMENT + "WHERE d.id = ? " + GROUP_BY;

    private static final String AVAILABLE_COPIES_SQL =
            "SELECT COUNT(*) FROM document_copy WHERE document_id = ? AND status = ?";

    private static final String LOCATIONS_SQL =
            "SELECT barcode, status, location_label FROM v_copy_location "
                    + "WHERE document_id = ? ORDER BY barcode";

    private static final String CATEGORIES_SQL =
            "SELECT id, name FROM category ORDER BY name";

    private static final String COUNT_DOCUMENTS_SQL = "SELECT COUNT(*) FROM document_item";
    private static final String COUNT_COPIES_SQL = "SELECT COUNT(*) FROM document_copy";
    private static final String COUNT_CATEGORIES_SQL = "SELECT COUNT(*) FROM category";

    private static final String LIKE_ESCAPE = "\\";
    private static final String LIKE_ESCAPED_ESCAPE = "\\\\";
    private static final String LIKE_PERCENT = "%";
    private static final String LIKE_ESCAPED_PERCENT = "\\%";
    private static final String LIKE_UNDERSCORE = "_";
    private static final String LIKE_ESCAPED_UNDERSCORE = "\\_";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcDocumentDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public List<Document> search(DocumentSearch filter, int page, int size) {
        String pattern = likePattern(filter.keyword());
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        long offset = (long) (pageNumber - 1) * pageSize;
        List<Document> documents = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = prepareSearch(connection, filter.sort())) {
            int index = bindSearchFilters(statement, pattern, filter.categoryId(),
                    filter.docType(), filter.availableOnly());
            statement.setInt(index, pageSize);
            statement.setLong(index + 1, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    documents.add(mapRow(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không truy vấn được danh mục tài liệu", e);
        }
        return documents;
    }

    @Override
    public long count(DocumentSearch filter) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_SQL)) {
            bindSearchFilters(statement, likePattern(filter.keyword()), filter.categoryId(),
                    filter.docType(), filter.availableOnly());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đếm được tài liệu phù hợp", e);
        }
    }

    private static PreparedStatement prepareSearch(Connection connection, String sort)
            throws SQLException {
        if (SORT_NEWEST.equals(sort)) {
            return connection.prepareStatement(SEARCH_SQL_NEWEST);
        }
        if (SORT_AVAILABLE.equals(sort)) {
            return connection.prepareStatement(SEARCH_SQL_AVAILABLE);
        }
        return connection.prepareStatement(SEARCH_SQL_TITLE);
    }

    @Override
    public Optional<Document> find(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return Optional.empty();
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_SQL)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapRow(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đọc được tài liệu " + documentId, e);
        }
    }

    @Override
    public List<CopyLocation> locations(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return List.of();
        }
        List<CopyLocation> rows = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(LOCATIONS_SQL)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(new CopyLocation(resultSet.getString("barcode"),
                            resultSet.getString("status"),
                            resultSet.getString("location_label")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đọc được vị trí bản sao của " + documentId, e);
        }
        return rows;
    }

    @Override
    public int availableCopies(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return 0;
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(AVAILABLE_COPIES_SQL)) {
            statement.setString(1, documentId);
            statement.setString(2, CopyStatus.AVAILABLE.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đếm được bản sao khả dụng", e);
        }
    }

    @Override
    public long countDocuments() {
        return countRows(COUNT_DOCUMENTS_SQL, "Không đếm được số tài liệu");
    }

    @Override
    public long countCopies() {
        return countRows(COUNT_COPIES_SQL, "Không đếm được số bản sao");
    }

    @Override
    public long countCategories() {
        return countRows(COUNT_CATEGORIES_SQL, "Không đếm được số thể loại");
    }

    @Override
    public List<CategoryRef> categories() {
        List<CategoryRef> categories = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(CATEGORIES_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                categories.add(new CategoryRef(resultSet.getString("id"), resultSet.getString("name")));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đọc được danh sách thể loại", e);
        }
        return categories;
    }

    /**
     * Turns a raw keyword into a LIKE pattern, escaping wildcards. Blank input
     * yields {@code null} so the SQL filter is skipped.
     *
     * @param keyword raw user input
     * @return escaped {@code %...%} pattern, or {@code null}
     */
    static String likePattern(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String escaped = trimmed
                .replace(LIKE_ESCAPE, LIKE_ESCAPED_ESCAPE)
                .replace(LIKE_PERCENT, LIKE_ESCAPED_PERCENT)
                .replace(LIKE_UNDERSCORE, LIKE_ESCAPED_UNDERSCORE);
        return LIKE_PERCENT + escaped + LIKE_PERCENT;
    }

    private static int bindSearchFilters(PreparedStatement statement, String pattern,
                                         String categoryId, String docType, boolean availableOnly)
            throws SQLException {
        statement.setString(1, pattern);
        statement.setString(2, pattern);
        statement.setString(3, pattern);
        statement.setString(4, pattern);
        statement.setString(5, categoryId);
        statement.setString(6, categoryId);
        statement.setString(7, docType);
        statement.setString(8, docType);
        statement.setInt(9, availableOnly ? 1 : 0);
        return 10;
    }

    private long countRows(String sql, String errorMessage) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? resultSet.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new DataAccessException(errorMessage, e);
        }
    }

    private static Document mapRow(ResultSet resultSet) throws SQLException {
        int publishYear = resultSet.getInt("publish_year");
        Integer year = resultSet.wasNull() ? null : publishYear;
        return new Document(
                resultSet.getString("id"),
                resultSet.getString("title"),
                resultSet.getString("category_name"),
                resultSet.getString("publisher_name"),
                year,
                resultSet.getString("classification_code"),
                resultSet.getString("isbn"),
                resultSet.getInt("available_copies"),
                resultSet.getInt("total_copies"),
                resultSet.getString("ebook_link"),
                resultSet.getString("doc_type"),
                resultSet.getString("authors"),
                resultSet.getString("description"));
    }
}
