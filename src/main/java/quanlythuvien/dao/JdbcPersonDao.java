package quanlythuvien.dao;

import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC implementation of {@link PersonDao} backed by MySQL.
 * <p>
 * Only rows with a {@code reader_detail} record are returned, so librarians
 * and admins (who have no reader row) never appear on the reader pages. Every
 * value reaches the statement through a placeholder; the keyword is escaped for
 * {@code %}, {@code _} and {@code \} and matched with {@code ESCAPE '\\'}.
 * </p>
 */
public final class JdbcPersonDao implements PersonDao {

    private static final String PROFILE_COLUMNS =
            "p.id, p.username, p.full_name, p.email, p.phone, p.address, "
                    + "rd.card_number, rd.reader_type, rd.membership_date, rd.active, "
                    + "rd.max_books_allowed, p.locked_until";

    private static final String FROM_READERS =
            "FROM person p JOIN reader_detail rd ON rd.person_id = p.id ";

    private static final String KEYWORD_FILTER =
            "WHERE (? IS NULL OR p.full_name LIKE ? ESCAPE '\\\\' "
                    + "OR rd.card_number LIKE ? ESCAPE '\\\\' "
                    + "OR p.username LIKE ? ESCAPE '\\\\') ";

    private static final String FIND_SQL =
            "SELECT " + PROFILE_COLUMNS + " " + FROM_READERS + "WHERE p.id = ?";

    private static final String SEARCH_SQL =
            "SELECT " + PROFILE_COLUMNS + " " + FROM_READERS + KEYWORD_FILTER
                    + "ORDER BY p.full_name, p.id LIMIT ? OFFSET ?";

    private static final String COUNT_SQL =
            "SELECT COUNT(*) " + FROM_READERS + KEYWORD_FILTER;

    private static final String READ_FAILED = "Không đọc được danh sách độc giả";
    private static final String READ_ONE_FAILED = "Không đọc được hồ sơ độc giả";

    private final ConnectionProvider connectionProvider;

    /**
     * Creates the DAO.
     *
     * @param connectionProvider source of pooled connections
     */
    public JdbcPersonDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public Optional<ReaderProfile> find(String personId) {
        if (personId == null || personId.isBlank()) {
            return Optional.empty();
        }
        try (Connection connection = connectionProvider.getConnection()) {
            return find(connection, personId);
        } catch (SQLException e) {
            throw new DataAccessException(READ_ONE_FAILED, e);
        }
    }

    @Override
    public Optional<ReaderProfile> find(Connection connection, String personId) throws SQLException {
        if (personId == null || personId.isBlank()) {
            return Optional.empty();
        }
        try (PreparedStatement statement = connection.prepareStatement(FIND_SQL)) {
            statement.setString(1, personId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapProfile(resultSet)) : Optional.empty();
            }
        }
    }

    @Override
    public List<ReaderProfile> search(String keyword, int page, int size) {
        String pattern = JdbcDocumentDao.likePattern(keyword);
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.max(size, 1);
        long offset = (long) (pageNumber - 1) * pageSize;
        List<ReaderProfile> readers = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SEARCH_SQL)) {
            bindPattern(statement, pattern);
            statement.setInt(5, pageSize);
            statement.setLong(6, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    readers.add(mapProfile(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
        return readers;
    }

    @Override
    public long count(String keyword) {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_SQL)) {
            bindPattern(statement, JdbcDocumentDao.likePattern(keyword));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException(READ_FAILED, e);
        }
    }

    private static void bindPattern(PreparedStatement statement, String pattern) throws SQLException {
        statement.setString(1, pattern);
        statement.setString(2, pattern);
        statement.setString(3, pattern);
        statement.setString(4, pattern);
    }

    private static ReaderProfile mapProfile(ResultSet resultSet) throws SQLException {
        String readerType = resultSet.getString("reader_type");
        LocalDate membershipDate = resultSet.getObject("membership_date", LocalDate.class);
        LocalDateTime lockedUntil = resultSet.getObject("locked_until", LocalDateTime.class);
        return new ReaderProfile(
                resultSet.getString("id"),
                resultSet.getString("username"),
                resultSet.getString("full_name"),
                resultSet.getString("email"),
                resultSet.getString("phone"),
                resultSet.getString("address"),
                resultSet.getString("card_number"),
                readerType == null ? null : ReaderType.valueOf(readerType),
                membershipDate,
                resultSet.getBoolean("active"),
                lockedUntil,
                resultSet.getInt("max_books_allowed"));
    }
}
