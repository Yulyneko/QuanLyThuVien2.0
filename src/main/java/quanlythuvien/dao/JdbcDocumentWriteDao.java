package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.error.LibraryException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * JDBC implementation of {@link DocumentWriteDao}.
 * <p>
 * Creating or updating a document touches {@code document_item}, the
 * kind-specific detail table ({@code book_detail}, {@code magazine_detail},
 * {@code ebook_detail} or {@code research_report_detail}) and
 * {@code document_author}, so all statements share one transaction. Changing
 * the kind removes the stale detail rows of the other tables. User values are
 * always bound through placeholders.
 * </p>
 */
public final class JdbcDocumentWriteDao implements DocumentWriteDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcDocumentWriteDao.class);

    private static final String INSERT_DOCUMENT =
            "INSERT INTO document_item (id, doc_type, title, category_id, publisher_id, "
                    + "publish_year, price, loan_policy_id, description) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_DOCUMENT =
            "UPDATE document_item SET doc_type = ?, title = ?, category_id = ?, publisher_id = ?, "
                    + "publish_year = ?, price = ?, loan_policy_id = ?, description = ? "
                    + "WHERE id = ?";

    private static final String DELETE_AUTHORS =
            "DELETE FROM document_author WHERE document_id = ?";

    private static final String INSERT_AUTHOR =
            "INSERT INTO document_author (document_id, author_id) VALUES (?, ?)";

    private static final String SELECT_AUTHOR_NAMES =
            "SELECT a.full_name FROM document_author da "
                    + "JOIN author a ON a.id = da.author_id "
                    + "WHERE da.document_id = ? ORDER BY a.full_name";

    private static final String SELECT_AUTHOR_ID =
            "SELECT id FROM author WHERE full_name = ? LIMIT 1";

    private static final String INSERT_AUTHOR_ROW =
            "INSERT INTO author (id, full_name) VALUES (?, ?)";

    private static final String SELECT_DOCUMENT_TYPE =
            "SELECT doc_type FROM document_item WHERE id = ?";

    private static final String COUNT_DOCUMENT_COPIES =
            "SELECT COUNT(*) FROM document_copy WHERE document_id = ?";

    private static final String FIND_FORM_SQL =
            "SELECT d.id, d.doc_type, d.title, d.category_id, d.publisher_id, d.publish_year, "
                    + "d.price, d.loan_policy_id, d.description, b.isbn, b.edition, b.page_count, "
                    + "m.issue_number, m.frequency, e.file_format, e.file_size_mb, "
                    + "e.download_link, r.institution, r.`field` AS report_field "
                    + "FROM document_item d "
                    + "LEFT JOIN book_detail b ON b.document_id = d.id "
                    + "LEFT JOIN magazine_detail m ON m.document_id = d.id "
                    + "LEFT JOIN ebook_detail e ON e.document_id = d.id "
                    + "LEFT JOIN research_report_detail r ON r.document_id = d.id "
                    + "WHERE d.id = ?";

    private static final String SAVE_FAILED = "Không lưu được tài liệu";
    private static final String READ_FAILED = "Không đọc được tài liệu để sửa";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcDocumentWriteDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public String create(DocumentForm form) {
        Objects.requireNonNull(form, "form");
        return inTransaction(SAVE_FAILED, connection -> {
            String documentId = GeneratedIds.documentId();
            try (PreparedStatement statement = connection.prepareStatement(INSERT_DOCUMENT)) {
                statement.setString(1, documentId);
                bindDocument(statement, form, 2);
                statement.executeUpdate();
            }
            DocumentDetailWriter.save(connection, documentId, form, false);
            saveAuthors(connection, documentId, form);
            return documentId;
        });
    }

    @Override
    public void update(String documentId, DocumentForm form) {
        Objects.requireNonNull(form, "form");
        inTransaction(SAVE_FAILED, connection -> {
            requireTypeChangeAllowed(connection, documentId, form);
            try (PreparedStatement statement = connection.prepareStatement(UPDATE_DOCUMENT)) {
                bindDocument(statement, form, 1);
                statement.setString(9, documentId);
                if (statement.executeUpdate() == 0) {
                    throw new DocumentMissingException(documentId);
                }
            }
            DocumentDetailWriter.save(connection, documentId, form, true);
            saveAuthors(connection, documentId, form);
            return null;
        });
    }

    @Override
    public Optional<DocumentForm> findForm(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return Optional.empty();
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_FORM_SQL)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapForm(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public List<String> authorNamesOf(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_AUTHOR_NAMES)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    names.add(resultSet.getString("full_name"));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return names;
    }

    private static void requireTypeChangeAllowed(Connection connection, String documentId,
                                                 DocumentForm form) throws SQLException {
        String currentType = null;
        try (PreparedStatement statement = connection.prepareStatement(SELECT_DOCUMENT_TYPE)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    currentType = resultSet.getString(1);
                }
            }
        }
        if (currentType == null || currentType.trim().equalsIgnoreCase(form.getDocType())) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement(COUNT_DOCUMENT_COPIES)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next() && resultSet.getInt(1) > 0) {
                    throw new LibraryException("Không thể đổi loại tài liệu khi đã có bản sao");
                }
            }
        }
    }

    /**
     * Binds the shared document columns in their SQL order.
     */
    private static void bindDocument(PreparedStatement statement, DocumentForm form, int startIndex)
            throws SQLException {
        statement.setString(startIndex, form.getDocType());
        statement.setString(startIndex + 1, form.getTitle());
        statement.setString(startIndex + 2, form.getCategoryId());
        statement.setString(startIndex + 3, form.getPublisherId());
        setNullableInt(statement, startIndex + 4, form.publishYearValue());
        BigDecimal price = form.priceValue();
        statement.setBigDecimal(startIndex + 5, price);
        statement.setString(startIndex + 6, form.getLoanPolicyId());
        statement.setString(startIndex + 7, form.getDescription());
    }

    private static void saveAuthors(Connection connection, String documentId, DocumentForm form)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DELETE_AUTHORS)) {
            statement.setString(1, documentId);
            statement.executeUpdate();
        }
        for (String name : splitAuthorNames(form.getAuthors())) {
            String authorId = findOrCreateAuthor(connection, name);
            try (PreparedStatement statement = connection.prepareStatement(INSERT_AUTHOR)) {
                statement.setString(1, documentId);
                statement.setString(2, authorId);
                statement.executeUpdate();
            }
        }
    }

    private static Set<String> splitAuthorNames(String rawAuthors) {
        Set<String> names = new LinkedHashSet<>();
        if (rawAuthors == null) {
            return names;
        }
        for (String rawName : rawAuthors.split(",")) {
            String name = rawName.trim();
            if (!name.isEmpty()) {
                names.add(name);
            }
        }
        return names;
    }

    private static String findOrCreateAuthor(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_AUTHOR_ID)) {
            statement.setString(1, name);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString(1);
                }
            }
        }
        String authorId = GeneratedIds.authorId();
        try (PreparedStatement statement = connection.prepareStatement(INSERT_AUTHOR_ROW)) {
            statement.setString(1, authorId);
            statement.setString(2, name);
            statement.executeUpdate();
        }
        return authorId;
    }

    private static void setNullableInt(PreparedStatement statement, int index, Integer value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static DocumentForm mapForm(ResultSet resultSet) throws SQLException {
        DocumentForm form = new DocumentForm();
        form.setDocumentId(resultSet.getString("id"));
        form.setDocType(resultSet.getString("doc_type"));
        form.setTitle(resultSet.getString("title"));
        form.setCategoryId(resultSet.getString("category_id"));
        form.setPublisherId(resultSet.getString("publisher_id"));
        form.setPublishYear(nullableInt(resultSet, "publish_year"));
        BigDecimal price = resultSet.getBigDecimal("price");
        form.setPrice(price == null ? null : price.toPlainString());
        form.setLoanPolicyId(resultSet.getString("loan_policy_id"));
        form.setDescription(resultSet.getString("description"));
        form.setIsbn(resultSet.getString("isbn"));
        form.setEdition(resultSet.getString("edition"));
        form.setPageCount(nullableInt(resultSet, "page_count"));
        form.setIssueNumber(resultSet.getString("issue_number"));
        form.setFrequency(resultSet.getString("frequency"));
        form.setFileFormat(resultSet.getString("file_format"));
        form.setFileSizeMb(nullableDecimal(resultSet, "file_size_mb"));
        form.setDownloadLink(resultSet.getString("download_link"));
        form.setInstitution(resultSet.getString("institution"));
        form.setResearchField(resultSet.getString("report_field"));
        return form;
    }

    private static String nullableDecimal(ResultSet resultSet, String column) throws SQLException {
        BigDecimal value = resultSet.getBigDecimal(column);
        return value == null ? null : value.toPlainString();
    }

    private static String nullableInt(ResultSet resultSet, String column) throws SQLException {
        int value = resultSet.getInt(column);
        return resultSet.wasNull() ? null : String.valueOf(value);
    }

    private <T> T inTransaction(String failureMessage, SqlWork<T> work) {
        try (Connection connection = connectionProvider.getConnection()) {
            boolean committed = false;
            boolean rolledBack = false;
            try {
                connection.setAutoCommit(false);
                try {
                    T result = work.run(connection);
                    connection.commit();
                    committed = true;
                    return result;
                } catch (SQLException e) {
                    rollback(connection, e);
                    rolledBack = true;
                    throw new DataAccessException(failureMessage, e);
                } catch (RuntimeException e) {
                    rollback(connection, e);
                    rolledBack = true;
                    throw e;
                }
            } finally {
                if (!committed && !rolledBack) {
                    rollbackQuietly(connection);
                }
                resetAutoCommit(connection);
            }
        } catch (SQLException e) {
            throw new DataAccessException(failureMessage, e);
        }
    }

    private static void resetAutoCommit(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            log.warn("Could not restore auto-commit after saving a document", e);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            log.warn("Could not roll back an unfinished document transaction", e);
        }
    }

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
            log.warn("Rollback failed while saving a document", rollbackFailure);
        }
    }

    /**
     * Work unit that may throw a checked SQL exception.
     *
     * @param <T> result type
     */
    @FunctionalInterface
    private interface SqlWork<T> {

        /**
         * Runs the statements.
         *
         * @param connection transaction connection
         * @return result
         * @throws SQLException when a statement fails
         */
        T run(Connection connection) throws SQLException;
    }
}
