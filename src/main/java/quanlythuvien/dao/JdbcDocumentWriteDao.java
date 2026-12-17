package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.DocumentForm;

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

/**
 * JDBC implementation of {@link DocumentWriteDao}.
 * <p>
 * Creating or updating a book touches {@code document_item},
 * {@code book_detail} and {@code document_author}, so all statements share one
 * transaction. User values are always bound through placeholders.
 * </p>
 */
public final class JdbcDocumentWriteDao implements DocumentWriteDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcDocumentWriteDao.class);

    private static final String DOC_TYPE_BOOK = "BOOK";

    private static final String INSERT_DOCUMENT =
            "INSERT INTO document_item (id, doc_type, title, category_id, publisher_id, "
                    + "publish_year, price, loan_policy_id, description) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_DOCUMENT =
            "UPDATE document_item SET doc_type = ?, title = ?, category_id = ?, publisher_id = ?, "
                    + "publish_year = ?, price = ?, loan_policy_id = ?, description = ? "
                    + "WHERE id = ?";

    private static final String UPSERT_BOOK_DETAIL =
            "INSERT INTO book_detail (document_id, isbn, page_count) VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE isbn = VALUES(isbn), page_count = VALUES(page_count)";

    private static final String DELETE_BOOK_DETAIL =
            "DELETE FROM book_detail WHERE document_id = ?";

    private static final String DELETE_AUTHORS =
            "DELETE FROM document_author WHERE document_id = ?";

    private static final String INSERT_AUTHOR =
            "INSERT INTO document_author (document_id, author_id) VALUES (?, ?)";

    private static final String SELECT_AUTHOR_IDS =
            "SELECT author_id FROM document_author WHERE document_id = ? ORDER BY author_id";

    private static final String FIND_FORM_SQL =
            "SELECT d.id, d.doc_type, d.title, d.category_id, d.publisher_id, d.publish_year, "
                    + "d.price, d.loan_policy_id, d.description, b.isbn, b.page_count "
                    + "FROM document_item d "
                    + "LEFT JOIN book_detail b ON b.document_id = d.id "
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
            saveBookDetail(connection, documentId, form);
            saveAuthors(connection, documentId, form);
            return documentId;
        });
    }

    @Override
    public void update(String documentId, DocumentForm form) {
        Objects.requireNonNull(form, "form");
        inTransaction(SAVE_FAILED, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(UPDATE_DOCUMENT)) {
                bindDocument(statement, form, 1);
                statement.setString(9, documentId);
                if (statement.executeUpdate() == 0) {
                    throw new DocumentMissingException(documentId);
                }
            }
            if (isBook(form)) {
                upsertBookDetail(connection, documentId, form);
            } else {
                deleteBookDetail(connection, documentId);
            }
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
    public List<String> authorIdsOf(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_AUTHOR_IDS)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    ids.add(resultSet.getString("author_id"));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return ids;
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

    private static void saveBookDetail(Connection connection, String documentId, DocumentForm form)
            throws SQLException {
        if (isBook(form)) {
            upsertBookDetail(connection, documentId, form);
        }
    }

    private static void upsertBookDetail(Connection connection, String documentId, DocumentForm form)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_BOOK_DETAIL)) {
            statement.setString(1, documentId);
            statement.setString(2, form.getIsbn());
            setNullableInt(statement, 3, form.pageCountValue());
            statement.executeUpdate();
        }
    }

    private static void deleteBookDetail(Connection connection, String documentId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DELETE_BOOK_DETAIL)) {
            statement.setString(1, documentId);
            statement.executeUpdate();
        }
    }

    private static void saveAuthors(Connection connection, String documentId, DocumentForm form)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DELETE_AUTHORS)) {
            statement.setString(1, documentId);
            statement.executeUpdate();
        }
        for (String authorId : new LinkedHashSet<>(form.getAuthorIds())) {
            if (authorId == null || authorId.isBlank()) {
                continue;
            }
            try (PreparedStatement statement = connection.prepareStatement(INSERT_AUTHOR)) {
                statement.setString(1, documentId);
                statement.setString(2, authorId.trim());
                statement.executeUpdate();
            }
        }
    }

    private static void setNullableInt(PreparedStatement statement, int index, Integer value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static boolean isBook(DocumentForm form) {
        return DOC_TYPE_BOOK.equalsIgnoreCase(form.getDocType());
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
        form.setPageCount(nullableInt(resultSet, "page_count"));
        return form;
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
