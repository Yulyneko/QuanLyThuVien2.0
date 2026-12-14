package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.FineFilter;
import quanlythuvien.model.FineSummary;
import quanlythuvien.model.FineType;
import quanlythuvien.model.Page;
import quanlythuvien.model.Role;
import quanlythuvien.service.LibraryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link FineDao}.
 * <p>
 * The fine list joins the loan, the reader and the card so one query feeds the
 * librarian table. Filters are appended as fixed fragments and every value is
 * bound through a placeholder.
 * </p>
 */
public final class JdbcFineDao implements FineDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcFineDao.class);

    private static final String TRANSACTION_FAILED = "Không hoàn tất được giao dịch phạt";
    private static final String READ_FAILED = "Không đọc được danh sách phạt";
    private static final String LOOKUP_FAILED = "Không đọc được phiếu phạt";

    private static final String LOAN_FOR_FINE =
            "SELECT l.id, l.due_date, d.price "
                    + "FROM loan l "
                    + "JOIN document_copy c ON c.id = l.copy_id "
                    + "JOIN document_item d ON d.id = c.document_id "
                    + "WHERE l.id = ?";

    private static final String COUNT_FINE_TYPE =
            "SELECT COUNT(*) FROM fine_record WHERE loan_id = ? AND fine_type = ?";

    private static final String LOCK_LOAN =
            "SELECT id FROM loan WHERE id = ? FOR UPDATE";

    private static final String SKIP_TRIGGERS = "SET @skip_loan_triggers = 1";

    private static final String RESTORE_TRIGGERS = "SET @skip_loan_triggers = 0";

    private static final String INSERT_FINE =
            "INSERT INTO fine_record (id, loan_id, fine_type, damage_level, base_price, "
                    + "days_late, amount) VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String LOCK_FINE =
            "SELECT id, loan_id, paid, waived_by FROM fine_record WHERE id = ? FOR UPDATE";

    private static final String MARK_PAID =
            "UPDATE fine_record SET paid = TRUE, payment_date = ?, collected_by = ? WHERE id = ?";

    private static final String MARK_WAIVED =
            "UPDATE fine_record SET waived_reason = ?, waived_by = ?, waived_at = ? WHERE id = ?";

    private static final String ACTOR_ROLE = "SELECT `role` FROM person WHERE id = ?";

    private static final String SUMMARY_SELECT =
            "SELECT f.id, f.loan_id, l.reader_id, p.full_name, rd.card_number, f.fine_type, "
                    + "f.damage_level, f.base_price, f.days_late, f.amount, f.paid, "
                    + "f.payment_date, f.waived_reason, f.waived_by "
                    + "FROM fine_record f "
                    + "JOIN loan l ON l.id = f.loan_id "
                    + "JOIN person p ON p.id = l.reader_id "
                    + "JOIN reader_detail rd ON rd.person_id = l.reader_id";

    private static final String ORDER_BY = " ORDER BY f.created_at DESC, f.id DESC";

    private static final String FILTER_WHERE =
            " WHERE (? IS NULL OR f.paid = ?)"
                    + " AND (? IS NULL OR f.fine_type = ?)"
                    + " AND (? IS NULL OR l.reader_id = ?)";

    private static final int FILTER_BIND_COUNT = 6;

    private static final String COUNT_SQL = "SELECT COUNT(*) "
            + "FROM fine_record f JOIN loan l ON l.id = f.loan_id" + FILTER_WHERE;

    private static final String PAGE_SQL =
            SUMMARY_SELECT + FILTER_WHERE + ORDER_BY + " LIMIT ? OFFSET ?";

    private static final String BY_READER = SUMMARY_SELECT + " WHERE l.reader_id = ?" + ORDER_BY;

    private static final String BY_LOAN = SUMMARY_SELECT + " WHERE f.loan_id = ?" + ORDER_BY;

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcFineDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public <T> T inTransaction(Work<T> work) {
        Objects.requireNonNull(work, "work");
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
                    TransactionSupport.rollback(connection, e);
                    rolledBack = true;
                    throw new DataAccessException(TRANSACTION_FAILED, e);
                } catch (RuntimeException e) {
                    TransactionSupport.rollback(connection, e);
                    rolledBack = true;
                    throw e;
                }
            } finally {
                if (!committed && !rolledBack) {
                    TransactionSupport.rollbackQuietly(connection);
                }
                TransactionSupport.resetAutoCommit(connection);
            }
        } catch (SQLException e) {
            throw new DataAccessException(TRANSACTION_FAILED, e);
        }
    }

    @Override
    public Optional<LoanFine> loanForFine(Connection connection, String loanId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOAN_FOR_FINE)) {
            statement.setString(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new LoanFine(resultSet.getString("id"),
                        resultSet.getObject("due_date", LocalDate.class),
                        resultSet.getBigDecimal("price")));
            }
        }
    }

    @Override
    public boolean exists(Connection connection, String loanId, FineType fineType)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_FINE_TYPE)) {
            statement.setString(1, loanId);
            statement.setString(2, fineType.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getLong(1) > 0L;
            }
        }
    }

    @Override
    public void lockLoan(Connection connection, String loanId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_LOAN)) {
            statement.setString(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new LibraryException("Không tìm thấy phiếu mượn");
                }
            }
        }
    }

    @Override
    public void suppressTriggers(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SKIP_TRIGGERS)) {
            statement.executeUpdate();
        }
    }

    @Override
    public void restoreTriggers(Connection connection) {
        try (PreparedStatement statement = connection.prepareStatement(RESTORE_TRIGGERS)) {
            statement.executeUpdate();
        } catch (SQLException e) {
            log.warn("Could not restore the trigger flag; closing the poisoned connection", e);
            abortQuietly(connection);
        }
    }

    private static void abortQuietly(Connection connection) {
        try {
            connection.abort(Runnable::run);
        } catch (SQLException abortFailure) {
            log.warn("Could not abort the poisoned connection", abortFailure);
        }
    }

    @Override
    public String insert(Connection connection, FineInsert fine) throws SQLException {
        String fineId = GeneratedIds.fineId();
        try (PreparedStatement statement = connection.prepareStatement(INSERT_FINE)) {
            statement.setString(1, fineId);
            statement.setString(2, fine.loanId());
            statement.setString(3, fine.fineType().name());
            statement.setString(4, fine.damageLevel() == null ? null : fine.damageLevel().name());
            statement.setBigDecimal(5, fine.basePrice());
            statement.setInt(6, fine.daysLate());
            statement.setBigDecimal(7, fine.amount());
            statement.executeUpdate();
        }
        return fineId;
    }

    @Override
    public Optional<FineRow> lockFine(Connection connection, String fineId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_FINE)) {
            statement.setString(1, fineId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new FineRow(
                        resultSet.getString("id"),
                        resultSet.getString("loan_id"),
                        resultSet.getBoolean("paid"),
                        resultSet.getString("waived_by")));
            }
        }
    }

    @Override
    public void markPaid(Connection connection, String fineId, LocalDate paymentDate,
                         String collectorId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(MARK_PAID)) {
            statement.setObject(1, paymentDate);
            statement.setString(2, collectorId);
            statement.setString(3, fineId);
            statement.executeUpdate();
        }
    }

    @Override
    public void markWaived(Connection connection, String fineId, String reason, String adminId,
                           LocalDateTime waivedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(MARK_WAIVED)) {
            statement.setString(1, reason);
            statement.setString(2, adminId);
            statement.setObject(3, waivedAt);
            statement.setString(4, fineId);
            statement.executeUpdate();
        }
    }

    @Override
    public Optional<Role> actorRole(Connection connection, String personId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(ACTOR_ROLE)) {
            statement.setString(1, personId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(Role.valueOf(resultSet.getString("role")))
                        : Optional.empty();
            }
        }
    }

    @Override
    public Page<FineSummary> page(FineFilter filter, int page, int size) {
        FineFilter effective = filter == null ? FineFilter.all() : filter;
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        long offset = (long) (pageNumber - 1) * pageSize;
        try (Connection connection = connectionProvider.getConnection()) {
            long total = count(connection, effective);
            List<FineSummary> fines = readPage(connection, effective, pageSize, offset);
            return new Page<>(fines, pageNumber, pageSize, total);
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    @Override
    public List<FineSummary> byReader(String readerId) {
        return byCondition(BY_READER, readerId);
    }

    @Override
    public List<FineSummary> byLoan(String loanId) {
        return byCondition(BY_LOAN, loanId);
    }

    @Override
    public Optional<FineSummary> find(String fineId) {
        if (fineId == null || fineId.isBlank()) {
            return Optional.empty();
        }
        String sql = SUMMARY_SELECT + " WHERE f.id = ?";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, fineId.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(FineSummaryMapper.map(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(LOOKUP_FAILED, e);
        }
    }

    private List<FineSummary> byCondition(String sql, String value) {
        List<FineSummary> fines = new ArrayList<>();
        if (value == null || value.isBlank()) {
            return fines;
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    fines.add(FineSummaryMapper.map(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return fines;
    }

    private static int bindFilters(PreparedStatement statement, FineFilter filter, int start)
            throws SQLException {
        String type = filter.type() == null ? null : filter.type().name();
        bindNullableBoolean(statement, start, filter.paid());
        bindNullableBoolean(statement, start + 1, filter.paid());
        bindNullableString(statement, start + 2, type);
        bindNullableString(statement, start + 3, type);
        bindNullableString(statement, start + 4, filter.readerId());
        bindNullableString(statement, start + 5, filter.readerId());
        return start + FILTER_BIND_COUNT;
    }

    private static void bindNullableBoolean(PreparedStatement statement, int index, Boolean value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.BOOLEAN);
            return;
        }
        statement.setBoolean(index, value);
    }

    private static void bindNullableString(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.VARCHAR);
            return;
        }
        statement.setString(index, value);
    }

    private static long count(Connection connection, FineFilter filter) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_SQL)) {
            bindFilters(statement, filter, 1);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        }
    }

    private static List<FineSummary> readPage(Connection connection, FineFilter filter,
                                              int size, long offset) throws SQLException {
        List<FineSummary> fines = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(PAGE_SQL)) {
            int next = bindFilters(statement, filter, 1);
            statement.setInt(next, size);
            statement.setLong(next + 1, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    fines.add(FineSummaryMapper.map(resultSet));
                }
            }
        }
        return fines;
    }

}
