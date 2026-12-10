package quanlythuvien.dao;

import quanlythuvien.model.OptionRef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * JDBC implementation of {@link SupplierDao}.
 */
public final class JdbcSupplierDao implements SupplierDao {

    private static final String OPTIONS_SQL =
            "SELECT id, name FROM supplier ORDER BY name, id";

    private static final String READ_FAILED = "Không đọc được danh sách nhà cung cấp";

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
}
