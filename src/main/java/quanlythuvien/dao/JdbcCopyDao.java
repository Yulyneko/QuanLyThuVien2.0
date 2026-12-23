package quanlythuvien.dao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quanlythuvien.model.OptionRef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * JDBC implementation of {@link CopyDao}.
 * <p>
 * {@link #addCopy(String, String, String)} locks the slot row, counts the
 * copies and inserts in one transaction, so two concurrent requests cannot
 * both take the last free place. The database trigger
 * {@code trg_slot_capacity_ins} remains the last line of defence.
 * </p>
 */
public final class JdbcCopyDao implements CopyDao {

    private static final Logger log = LoggerFactory.getLogger(JdbcCopyDao.class);

    private static final String INSERT_COPY =
            "INSERT INTO document_copy (id, barcode, document_id, slot_id, status) "
                    + "VALUES (?, ?, ?, ?, ?)";

    private static final String COUNT_IN_SLOT =
            "SELECT COUNT(*) FROM document_copy WHERE slot_id = ? AND status <> ?";

    private static final String COUNT_OF_DOCUMENT =
            "SELECT COUNT(*) FROM document_copy WHERE document_id = ?";

    private static final String LOCK_SLOT =
            "SELECT capacity FROM slot WHERE id = ? FOR UPDATE";

    private static final String SLOT_CAPACITY =
            "SELECT capacity FROM slot WHERE id = ?";

    private static final String SLOT_POLICY =
            "SELECT z.loan_policy_id FROM slot s "
                    + "JOIN shelf sh ON sh.id = s.shelf_id "
                    + "JOIN zone z ON z.id = sh.zone_id "
                    + "WHERE s.id = ?";

    private static final String DOCUMENT_POLICY =
            "SELECT loan_policy_id FROM document_item WHERE id = ?";

    private static final String SLOTS_SQL =
            "SELECT s.id, CONCAT(s.id, ' - ', sh.name) AS label "
                    + "FROM slot s JOIN shelf sh ON sh.id = s.shelf_id "
                    + "ORDER BY s.id";

    private static final String DISCARDED = "DISCARDED";
    private static final String AVAILABLE = "AVAILABLE";
    private static final String SAVE_FAILED = "Không thêm được bản sao";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcCopyDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public String addCopy(String documentId, String barcode, String slotId) {
        try (Connection connection = connectionProvider.getConnection()) {
            boolean committed = false;
            boolean rolledBack = false;
            try {
                connection.setAutoCommit(false);
                int capacity = lockCapacity(connection, slotId);
                requirePolicyMatch(connection, documentId, slotId);
                int used = countInSlot(connection, slotId);
                if (used >= capacity) {
                    throw new SlotFullException(slotId, capacity);
                }
                String copyId = GeneratedIds.copyId();
                insertCopy(connection, copyId, barcode, documentId, slotId);
                connection.commit();
                committed = true;
                return copyId;
            } catch (SQLException e) {
                rollback(connection, e);
                rolledBack = true;
                throw new DataAccessException(SAVE_FAILED, e);
            } catch (DataAccessException e) {
                rollback(connection, e);
                rolledBack = true;
                throw e;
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

    @Override
    public String addCopy(Connection connection, String documentId, String barcode, String slotId)
            throws SQLException {
        String copyId = GeneratedIds.copyId();
        insertCopy(connection, copyId, barcode, documentId, slotId);
        return copyId;
    }

    @Override
    public int countActiveInSlot(String slotId) {
        try (Connection connection = connectionProvider.getConnection()) {
            return countInSlot(connection, slotId);
        } catch (SQLException e) {
            throw new DataAccessException("Không đếm được bản sao trong ô kệ", e);
        }
    }

    @Override
    public boolean hasCopies(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return false;
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_OF_DOCUMENT)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đếm được bản sao của tài liệu", e);
        }
    }

    @Override
    public OptionalInt capacityOf(String slotId) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SLOT_CAPACITY)) {
            statement.setString(1, slotId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return OptionalInt.of(resultSet.getInt(1));
                }
                return OptionalInt.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đọc được sức chứa ô kệ", e);
        }
    }

    @Override
    public List<OptionRef> slots() {
        List<OptionRef> slots = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SLOTS_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                slots.add(new OptionRef(resultSet.getString("id"), resultSet.getString("label")));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đọc được danh sách ô kệ", e);
        }
        return slots;
    }

    /**
     * Locks the slot row so concurrent inserts serialise on it.
     *
     * @param connection transaction connection
     * @param slotId     slot primary key
     * @return the locked capacity
     * @throws SQLException        when the lock query fails
     * @throws SlotMissingException when the slot does not exist
     */
    private static int lockCapacity(Connection connection, String slotId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_SLOT)) {
            statement.setString(1, slotId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SlotMissingException(slotId);
                }
                return resultSet.getInt(1);
            }
        }
    }

    /**
     * Rejects a slot whose zone policy differs from the document policy (BR-06).
     * <p>
     * A hold area has no {@code loan_policy_id}: its slots are reservation
     * shelves, not storage, so a copy is never placed there by hand.
     * </p>
     *
     * @param connection transaction connection
     * @param documentId document the copy belongs to
     * @param slotId     slot chosen by the librarian
     * @throws SQLException                when a lookup query fails
     * @throws SlotMissingException        when the slot has no zone in the query
     * @throws SlotPolicyMismatchException when the two policies differ
     */
    private static void requirePolicyMatch(Connection connection, String documentId, String slotId)
            throws SQLException {
        String slotPolicy = slotPolicy(connection, slotId);
        String documentPolicy = documentPolicy(connection, documentId);
        if (!Objects.equals(slotPolicy, documentPolicy)) {
            throw new SlotPolicyMismatchException(slotId, slotPolicy, documentPolicy);
        }
    }

    private static String slotPolicy(Connection connection, String slotId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SLOT_POLICY)) {
            statement.setString(1, slotId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SlotMissingException(slotId);
                }
                return resultSet.getString(1);
            }
        }
    }

    private static String documentPolicy(Connection connection, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DOCUMENT_POLICY)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new DataAccessException("Không tìm thấy tài liệu " + documentId, null);
                }
                return resultSet.getString(1);
            }
        }
    }

    private static int countInSlot(Connection connection, String slotId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_IN_SLOT)) {
            statement.setString(1, slotId);
            statement.setString(2, DISCARDED);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    private static void insertCopy(Connection connection, String copyId, String barcode,
                                   String documentId, String slotId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_COPY)) {
            statement.setString(1, copyId);
            statement.setString(2, barcode);
            statement.setString(3, documentId);
            statement.setString(4, slotId);
            statement.setString(5, AVAILABLE);
            statement.executeUpdate();
        }
    }

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
            log.warn("Rollback failed while adding a copy", rollbackFailure);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            log.warn("Could not roll back an unfinished copy transaction", e);
        }
    }

    private static void resetAutoCommit(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            log.warn("Could not restore auto-commit after adding a copy", e);
        }
    }
}
