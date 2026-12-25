package quanlythuvien.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Shared availability count so loan and reservation transactions read
 * {@code AVAILABLE} copies with the same locking statement.
 */
final class CopyAvailability {

    private static final String COUNT_AVAILABLE =
            "SELECT COUNT(*) FROM document_copy "
                    + "WHERE document_id = ? AND status = 'AVAILABLE' LOCK IN SHARE MODE";

    private CopyAvailability() {
    }

    /**
     * Counts copies of a document currently {@code AVAILABLE}, locking the
     * counted rows in share mode until the transaction ends.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return available copy count
     * @throws SQLException when the query fails
     */
    static int countAvailable(Connection connection, String documentId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_AVAILABLE)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }
}
