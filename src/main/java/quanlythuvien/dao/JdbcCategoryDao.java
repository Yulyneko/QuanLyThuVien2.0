package quanlythuvien.dao;

import quanlythuvien.model.CategoryRef;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * JDBC implementation of {@link CategoryDao}.
 */
public final class JdbcCategoryDao implements CategoryDao {

    private static final String SELECT_CATEGORIES =
            "SELECT id, name FROM category ORDER BY name";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcCategoryDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public List<CategoryRef> findAll() {
        List<CategoryRef> categories = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_CATEGORIES);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                categories.add(new CategoryRef(resultSet.getString("id"), resultSet.getString("name")));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Không đọc được danh sách thể loại", e);
        }
        return categories;
    }
}
