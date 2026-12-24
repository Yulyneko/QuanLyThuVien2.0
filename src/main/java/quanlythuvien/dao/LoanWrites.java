package quanlythuvien.dao;

import quanlythuvien.model.CopyStatus;
import quanlythuvien.model.LoanStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Write-side SQL helpers for {@link JdbcLoanDao}: closing an inspected loan and
 * moving its copy to the target status.
 */
final class LoanWrites {

    private static final String CLOSE_LOAN =
            "UPDATE loan SET status = ?, return_date = ?, inspected_by = ?, "
                    + "inspected_at = ? WHERE id = ?";

    private static final String SET_COPY_STATUS =
            "UPDATE document_copy SET status = ? WHERE id = ?";

    private LoanWrites() {
    }

    static void closeLoan(Connection connection, LoanDao.Inspection inspection)
            throws SQLException {
        LoanStatus target = inspection.copyStatus() == CopyStatus.LOST
                ? LoanStatus.LOST : LoanStatus.RETURNED;
        try (PreparedStatement statement = connection.prepareStatement(CLOSE_LOAN)) {
            statement.setString(1, target.name());
            statement.setObject(2, inspection.returnDate());
            statement.setString(3, inspection.inspectorId());
            statement.setObject(4, inspection.inspectedAt());
            statement.setString(5, inspection.loanId());
            statement.executeUpdate();
        }
    }

    static void setCopyStatus(Connection connection, String copyId, CopyStatus status)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_COPY_STATUS)) {
            statement.setString(1, status.name());
            statement.setString(2, copyId);
            statement.executeUpdate();
        }
    }
}
