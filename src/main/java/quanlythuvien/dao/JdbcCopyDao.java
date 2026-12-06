package quanlythuvien.dao;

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
 * The database trigger {@code trg_slot_capacity_ins} remains the last line of
 * defence against a race; the service checks capacity first so the user gets a
 * readable message.
 * </p>
 */
public final class JdbcCopyDao implements CopyDao {

    private static final String INSERT_COPY =
            "INSERT INTO document_copy (id, barcode, document_id, slot_id) VALUES (?, ?, ?, ?)";

    private static final String COUNT_IN_SLOT =
            "SELECT COUNT(*) FROM document_copy WHERE slot_id = ? AND status <> ?";

    private static final String SLOT_CAPACITY =
            "SELECT capacity FROM slot WHERE id = ?";

    private static final String SLOTS_SQL =
            "SELECT s.id, CONCAT(s.id, ' - ', sh.name) AS label "
                    + "FROM slot s JOIN shelf sh ON sh.id = s.shelf_id "
                    + "ORDER BY s.id";

    private static final String DISCARDED = "DISCARDED";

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
        String copyId = GeneratedIds.copyId();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_COPY)) {
            statement.setString(1, copyId);
            statement.setString(2, barcode);
            statement.setString(3, documentId);
            statement.setString(4, slotId);
            statement.executeUpdate();
            return copyId;
        } catch (SQLException e) {
            throw new DataAccessException("Không thêm được bản sao", e);
        }
    }

    @Override
    public int countActiveInSlot(String slotId) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_IN_SLOT)) {
            statement.setString(1, slotId);
            statement.setString(2, DISCARDED);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đếm được bản sao trong ô kệ", e);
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
}
