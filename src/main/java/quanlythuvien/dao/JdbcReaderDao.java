package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.LoanHistory;
import quanlythuvien.model.LoanStatus;
import quanlythuvien.model.ReaderForm;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * JDBC implementation of {@link ReaderDao} backed by MySQL.
 * <p>
 * Creating or updating a reader touches {@code person} and
 * {@code reader_detail}, so both statements share one transaction. User values
 * always reach the statement through placeholders. New readers get the PBKDF2
 * hash prepared by {@code ReaderService}; an update only rewrites
 * {@code password_hash} when a new hash is supplied, so a blank password keeps
 * the stored hash.
 * </p>
 */
public final class JdbcReaderDao implements ReaderDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcReaderDao.class);

    private static final String INSERT_PERSON =
            "INSERT INTO person (id, person_type, `role`, username, password_hash, "
                    + "full_name, phone, email, address) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String INSERT_READER_DETAIL =
            "INSERT INTO reader_detail (person_id, card_number, reader_type, "
                    + "membership_date, active, max_books_allowed) VALUES (?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_PERSON =
            "UPDATE person SET full_name = ?, phone = ?, email = ?, address = ? WHERE id = ?";

    private static final String UPDATE_PASSWORD_HASH =
            "UPDATE person SET password_hash = ? WHERE id = ?";

    private static final String UPDATE_READER_DETAIL =
            "UPDATE reader_detail SET card_number = ?, reader_type = ?, membership_date = ?, "
                    + "active = ?, max_books_allowed = ? WHERE person_id = ?";

    private static final String SET_ACTIVE =
            "UPDATE reader_detail SET active = ? WHERE person_id = ?";

    private static final String ACTIVE_LOANS_SQL =
            "SELECT COUNT(*) FROM loan WHERE reader_id = ? AND status IN (?, ?, ?)";

    private static final String UNPAID_FINES_SQL =
            "SELECT COUNT(*) FROM fine_record f JOIN loan l ON l.id = f.loan_id "
                    + "WHERE l.reader_id = ? AND f.paid = FALSE AND f.waived_by IS NULL";

    private static final String HISTORY_SQL =
            "SELECT l.id, d.title AS document_title, l.borrow_date, l.due_date, "
                    + "l.return_date, l.status "
                    + "FROM loan l "
                    + "JOIN document_copy cp ON cp.id = l.copy_id "
                    + "JOIN document_item d ON d.id = cp.document_id "
                    + "WHERE l.reader_id = ? "
                    + "ORDER BY l.borrow_date DESC, l.id DESC LIMIT ? OFFSET ?";

    private static final String COUNT_HISTORY_SQL =
            "SELECT COUNT(*) FROM loan WHERE reader_id = ?";

    private static final String PERSON_TYPE_READER = "READER";
    private static final String ROLE_READER = "READER";
    private static final String STATUS_BORROWED = "BORROWED";
    private static final String STATUS_OVERDUE = "OVERDUE";
    private static final String STATUS_PENDING_INSPECTION = "PENDING_INSPECTION";

    private static final String SAVE_FAILED = "Không lưu được thông tin độc giả";
    private static final String LOCK_FAILED = "Không khoá được thẻ độc giả";
    private static final String NO_PASSWORD_HASH_MESSAGE = "Mật khẩu chưa được mã hoá";
    private static final String COUNT_FAILED = "Không đếm được phiếu mượn";
    private static final String HISTORY_FAILED = "Không đọc được lịch sử mượn";
    private static final String PERSON_MISSING = "Không tìm thấy độc giả";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcReaderDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public int activeLoanCount(String readerId) {
        try (Connection connection = connectionProvider.getConnection()) {
            return activeLoanCount(connection, readerId);
        } catch (SQLException e) {
            throw new DataAccessException(COUNT_FAILED, e);
        }
    }

    @Override
    public int activeLoanCount(Connection connection, String readerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(ACTIVE_LOANS_SQL)) {
            statement.setString(1, readerId);
            statement.setString(2, STATUS_BORROWED);
            statement.setString(3, STATUS_OVERDUE);
            statement.setString(4, STATUS_PENDING_INSPECTION);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    @Override
    public long countUnpaidFines(String readerId) {
        try (Connection connection = connectionProvider.getConnection()) {
            return countUnpaidFines(connection, readerId);
        } catch (SQLException e) {
            throw new DataAccessException(COUNT_FAILED, e);
        }
    }

    @Override
    public long countUnpaidFines(Connection connection, String readerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UNPAID_FINES_SQL)) {
            statement.setString(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
    }

    @Override
    public List<LoanHistory> history(String readerId, int page, int size) {
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        long offset = (long) (pageNumber - 1) * pageSize;
        List<LoanHistory> loans = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(HISTORY_SQL)) {
            statement.setString(1, readerId);
            statement.setInt(2, pageSize);
            statement.setLong(3, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    loans.add(mapLoan(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(HISTORY_FAILED, e);
        }
        return loans;
    }

    @Override
    public long countHistory(String readerId) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_HISTORY_SQL)) {
            statement.setString(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException(COUNT_FAILED, e);
        }
    }

    @Override
    public String create(ReaderForm form, int maxBooksAllowed) {
        Objects.requireNonNull(form, "form");
        return inTransaction(connection -> {
            String personId = GeneratedIds.personId();
            insertPerson(connection, personId, form);
            insertReaderDetail(connection, personId, form, maxBooksAllowed);
            return personId;
        });
    }

    @Override
    public void update(ReaderForm form, int maxBooksAllowed, String actorId) {
        Objects.requireNonNull(form, "form");
        inTransaction(connection -> {
            AuditActor.set(connection, actorId);
            try {
                updatePerson(connection, form);
                updateReaderDetail(connection, form, maxBooksAllowed);
            } finally {
                AuditActor.reset(connection);
            }
            return null;
        });
    }

    @Override
    public void setActive(String personId, boolean active, String actorId) {
        try (Connection connection = connectionProvider.getConnection()) {
            AuditActor.set(connection, actorId);
            try (PreparedStatement statement = connection.prepareStatement(SET_ACTIVE)) {
                statement.setBoolean(1, active);
                statement.setString(2, personId);
                if (statement.executeUpdate() == 0) {
                    throw new DataAccessException(PERSON_MISSING, null);
                }
            } finally {
                AuditActor.reset(connection);
            }
        } catch (SQLException e) {
            throw new DataAccessException(LOCK_FAILED, e);
        }
    }

    private static void insertPerson(Connection connection, String personId, ReaderForm form)
            throws SQLException {
        String passwordHash = form.getPasswordHash();
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new DataAccessException(NO_PASSWORD_HASH_MESSAGE, null);
        }
        try (PreparedStatement statement = connection.prepareStatement(INSERT_PERSON)) {
            statement.setString(1, personId);
            statement.setString(2, PERSON_TYPE_READER);
            statement.setString(3, ROLE_READER);
            statement.setString(4, form.getUsername());
            statement.setString(5, passwordHash);
            statement.setString(6, form.getFullName());
            statement.setString(7, form.getPhone());
            statement.setString(8, form.getEmail());
            statement.setString(9, form.getAddress());
            statement.executeUpdate();
        }
    }

    private static void insertReaderDetail(Connection connection, String personId,
                                           ReaderForm form, int maxBooksAllowed)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_READER_DETAIL)) {
            statement.setString(1, personId);
            statement.setString(2, form.getCardNumber());
            statement.setString(3, form.getReaderType());
            statement.setDate(4, Date.valueOf(form.getMembershipDate()));
            statement.setBoolean(5, form.isActive());
            statement.setInt(6, maxBooksAllowed);
            statement.executeUpdate();
        }
    }

    private static void updatePerson(Connection connection, ReaderForm form) throws SQLException {
        updatePersonFields(connection, form);
        if (form.getPasswordHash() != null) {
            updatePasswordHash(connection, form);
        }
    }

    private static void updatePersonFields(Connection connection, ReaderForm form)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_PERSON)) {
            statement.setString(1, form.getFullName());
            statement.setString(2, form.getPhone());
            statement.setString(3, form.getEmail());
            statement.setString(4, form.getAddress());
            statement.setString(5, form.getPersonId());
            if (statement.executeUpdate() == 0) {
                throw new DataAccessException(PERSON_MISSING, null);
            }
        }
    }

    private static void updatePasswordHash(Connection connection, ReaderForm form)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_PASSWORD_HASH)) {
            statement.setString(1, form.getPasswordHash());
            statement.setString(2, form.getPersonId());
            if (statement.executeUpdate() == 0) {
                throw new DataAccessException(PERSON_MISSING, null);
            }
        }
    }

    private static void updateReaderDetail(Connection connection, ReaderForm form,
                                           int maxBooksAllowed) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_READER_DETAIL)) {
            statement.setString(1, form.getCardNumber());
            statement.setString(2, form.getReaderType());
            statement.setDate(3, Date.valueOf(form.getMembershipDate()));
            statement.setBoolean(4, form.isActive());
            statement.setInt(5, maxBooksAllowed);
            statement.setString(6, form.getPersonId());
            if (statement.executeUpdate() == 0) {
                throw new DataAccessException(PERSON_MISSING, null);
            }
        }
    }

    private static LoanHistory mapLoan(ResultSet resultSet) throws SQLException {
        LocalDate borrowDate = resultSet.getObject("borrow_date", LocalDate.class);
        LocalDate dueDate = resultSet.getObject("due_date", LocalDate.class);
        LocalDate returnDate = resultSet.getObject("return_date", LocalDate.class);
        String status = resultSet.getString("status");
        return new LoanHistory(
                resultSet.getString("id"),
                resultSet.getString("document_title"),
                borrowDate,
                dueDate,
                returnDate,
                status == null ? null : LoanStatus.valueOf(status));
    }

    /**
     * Runs the work unit on one connection with auto-commit off, committing on
     * success and rolling back on any failure.
     *
     * @param work statements to run
     * @param <T>  result type
     * @return the work result
     */
    private <T> T inTransaction(SqlWork<T> work) {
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
                    throw new DataAccessException(SAVE_FAILED, e);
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
            throw new DataAccessException(SAVE_FAILED, e);
        }
    }

    private static void resetAutoCommit(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            log.warn("Could not restore auto-commit after saving a reader", e);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            log.warn("Could not roll back an unfinished reader transaction", e);
        }
    }

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
            log.warn("Rollback failed while saving a reader", rollbackFailure);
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
