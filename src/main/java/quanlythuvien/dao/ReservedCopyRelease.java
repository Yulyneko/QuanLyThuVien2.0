package quanlythuvien.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the invariant {@code RESERVED <= PENDING} per document: whenever more
 * copies are reserved than reservations are pending, the excess copies return
 * to {@code AVAILABLE}.
 */
final class ReservedCopyRelease {

    private static final String COUNT_PENDING_FOR_DOCUMENT =
            "SELECT COUNT(*) FROM reservation WHERE document_id = ? AND status = 'PENDING' "
                    + "LOCK IN SHARE MODE";

    private static final String LOCK_RESERVED_COPIES =
            "SELECT id FROM document_copy WHERE document_id = ? AND status = 'RESERVED' "
                    + "ORDER BY id FOR UPDATE";

    private static final String RELEASE_COPY =
            "UPDATE document_copy SET status = 'AVAILABLE' WHERE id = ? AND status = 'RESERVED'";

    private static final String DOCUMENTS_WITH_RESERVED_COPIES =
            "SELECT DISTINCT document_id FROM document_copy WHERE status = 'RESERVED' "
                    + "ORDER BY document_id";

    private ReservedCopyRelease() {
    }

    /**
     * Releases reserved copies beyond the pending queue of one document.
     *
     * @param connection transaction connection
     * @param documentId document primary key
     * @return number of copies released
     * @throws SQLException when a query or update fails
     */
    static int releaseExcess(Connection connection, String documentId) throws SQLException {
        int pending = countPending(connection, documentId);
        List<String> reserved = readReservedCopyIds(connection, documentId);
        if (reserved.size() <= pending) {
            return 0;
        }
        int released = 0;
        try (PreparedStatement statement = connection.prepareStatement(RELEASE_COPY)) {
            for (int index = pending; index < reserved.size(); index++) {
                statement.setString(1, reserved.get(index));
                released += statement.executeUpdate();
            }
        }
        return released;
    }

    /**
     * Releases excess reserved copies of every document holding at least one.
     *
     * @param connection transaction connection
     * @return number of copies released
     * @throws SQLException when a query or update fails
     */
    static int releaseAllExcess(Connection connection) throws SQLException {
        List<String> documentIds = new ArrayList<>();
        try (PreparedStatement statement =
                     connection.prepareStatement(DOCUMENTS_WITH_RESERVED_COPIES);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                documentIds.add(resultSet.getString(1));
            }
        }
        int released = 0;
        for (String documentId : documentIds) {
            released += releaseExcess(connection, documentId);
        }
        return released;
    }

    private static int countPending(Connection connection, String documentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(COUNT_PENDING_FOR_DOCUMENT)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    private static List<String> readReservedCopyIds(Connection connection, String documentId)
            throws SQLException {
        List<String> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(LOCK_RESERVED_COPIES)) {
            statement.setString(1, documentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    ids.add(resultSet.getString(1));
                }
            }
        }
        return ids;
    }
}
