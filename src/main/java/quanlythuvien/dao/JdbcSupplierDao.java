package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;
import quanlythuvien.model.Supplier;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link SupplierDao}.
 */
public final class JdbcSupplierDao implements SupplierDao {

    private static final String OPTIONS_SQL =
            "SELECT id, name FROM supplier ORDER BY name, id";

    private static final String FIND_ALL_SQL =
            "SELECT id, name, contact, address, email FROM supplier ORDER BY name, id";

    private static final String FIND_BY_ID_SQL =
            "SELECT id, name, contact, address, email FROM supplier WHERE id = ?";

    private static final String INSERT_SQL =
            "INSERT INTO supplier (id, name, contact, address, email) VALUES (?, ?, ?, ?, ?)";

    private static final String UPDATE_SQL =
            "UPDATE supplier SET name = ?, contact = ?, address = ?, email = ? WHERE id = ?";

    private static final String DELETE_SQL = "DELETE FROM supplier WHERE id = ?";

    private static final String COUNT_ORDERS_SQL =
            "SELECT COUNT(*) FROM purchase_order WHERE supplier_id = ?";

    private static final String READ_FAILED = "Không đọc được danh sách nhà cung cấp";
    private static final String FIND_FAILED = "Không đọc được nhà cung cấp";
    private static final String SAVE_FAILED = "Không lưu được nhà cung cấp";
    private static final String DELETE_FAILED = "Không xoá được nhà cung cấp";
    private static final String COUNT_FAILED = "Không đếm được đơn mua của nhà cung cấp";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcSupplierDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public List<OptionRef> options() {
        List<OptionRef> suppliers = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(OPTIONS_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                suppliers.add(new OptionRef(resultSet.getString("id"),
                        resultSet.getString("name")));
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return suppliers;
    }

    @Override
    public List<Supplier> findAll() {
        List<Supplier> suppliers = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                suppliers.add(mapSupplier(resultSet));
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return suppliers;
    }

    @Override
    public Optional<Supplier> findById(String id) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_ID_SQL)) {
            statement.setString(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapSupplier(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(FIND_FAILED, e);
        }
    }

    @Override
    public String insert(Supplier supplier) {
        Objects.requireNonNull(supplier, "supplier");
        String id = GeneratedIds.supplierId();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            statement.setString(1, id);
            statement.setString(2, supplier.name());
            statement.setString(3, supplier.contact());
            statement.setString(4, supplier.address());
            statement.setString(5, supplier.email());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(SAVE_FAILED, e);
        }
        return id;
    }

    @Override
    public void update(Supplier supplier) {
        Objects.requireNonNull(supplier, "supplier");
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {
            statement.setString(1, supplier.name());
            statement.setString(2, supplier.contact());
            statement.setString(3, supplier.address());
            statement.setString(4, supplier.email());
            statement.setString(5, supplier.id());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(SAVE_FAILED, e);
        }
    }

    @Override
    public void delete(String id) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {
            statement.setString(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(DELETE_FAILED, e);
        }
    }

    @Override
    public int countOrders(String supplierId) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_ORDERS_SQL)) {
            statement.setString(1, supplierId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException(COUNT_FAILED, e);
        }
    }

    private static Supplier mapSupplier(ResultSet resultSet) throws SQLException {
        return new Supplier(
                resultSet.getString("id"),
                resultSet.getString("name"),
                resultSet.getString("contact"),
                resultSet.getString("address"),
                resultSet.getString("email"));
    }
}
