package quanlythuvien.service;

import quanlythuvien.dao.DataAccessException;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Locale;
import java.util.Optional;

/**
 * Translates database constraint failures into Vietnamese messages.
 * <p>
 * Raw SQL text never reaches the browser; only these messages do. Non-constraint
 * failures return empty so the caller can keep the original
 * {@link DataAccessException} for logging.
 * </p>
 */
final class SqlFailureTranslator {

    private static final String SQL_STATE_INTEGRITY = "23000";
    private static final String SQL_STATE_SIGNAL = "45000";
    private static final String TRIGGER_SLOT_FULL = "o ke da day";
    private static final String TRIGGER_SLOT_MISSING = "khong tim thay o ke";
    private SqlFailureTranslator() {
    }

    /**
     * Translates a failure while saving {@code document_item}.
     *
     * @param failure DAO failure
     * @return a user-facing exception, or empty when the failure is not a
     *         constraint violation
     */
    static Optional<LibraryException> documentFailure(DataAccessException failure) {
        SQLException sql = sqlCause(failure);
        if (sql == null || !isIntegrityViolation(sql)) {
            return Optional.empty();
        }
        String message = lowerCase(sql.getMessage());
        if (message.contains("isbn")) {
            return Optional.of(new LibraryException("ISBN đã tồn tại", failure));
        }
        if (message.contains("fk_document_category")) {
            return Optional.of(new LibraryException("Thể loại không tồn tại", failure));
        }
        if (message.contains("fk_document_publisher")) {
            return Optional.of(new LibraryException("Nhà xuất bản không tồn tại", failure));
        }
        if (message.contains("fk_document_policy")) {
            return Optional.of(new LibraryException("Chính sách mượn không tồn tại", failure));
        }
        return Optional.of(new LibraryException(
                "Tài liệu không hợp lệ hoặc bị trùng dữ liệu", failure));
    }

    /**
     * Translates a failure while inserting {@code document_copy}.
     *
     * @param failure DAO failure
     * @return a user-facing exception, or empty when the failure is not a
     *         constraint or slot-trigger failure
     */
    static Optional<LibraryException> copyFailure(DataAccessException failure) {
        SQLException sql = sqlCause(failure);
        if (sql == null) {
            return Optional.empty();
        }
        String message = lowerCase(sql.getMessage());
        if (isIntegrityViolation(sql)) {
            return Optional.of(translateCopyConstraint(message, failure));
        }
        if (SQL_STATE_SIGNAL.equals(sql.getSQLState())) {
            if (message.contains(TRIGGER_SLOT_FULL)) {
                return Optional.of(new LibraryException("Ô kệ đã đầy", failure));
            }
            if (message.contains(TRIGGER_SLOT_MISSING)) {
                return Optional.of(new LibraryException("Không tìm thấy ô kệ", failure));
            }
        }
        return Optional.empty();
    }

    /**
     * Translates a failure while saving a reader ({@code person} +
     * {@code reader_detail}).
     *
     * @param failure DAO failure
     * @return a user-facing exception, or empty when the failure is not a
     *         constraint violation
     */
    static Optional<LibraryException> readerFailure(DataAccessException failure) {
        SQLException sql = sqlCause(failure);
        if (sql == null || !isIntegrityViolation(sql)) {
            return Optional.empty();
        }
        String message = lowerCase(sql.getMessage());
        if (message.contains("uq_reader_card") || message.contains("card_number")) {
            return Optional.of(new LibraryException("Mã thẻ đã tồn tại", failure));
        }
        if (message.contains("uq_person_username") || message.contains("username")) {
            return Optional.of(new LibraryException("Tên đăng nhập đã tồn tại", failure));
        }
        if (message.contains("uq_person_email") || message.contains("email")) {
            return Optional.of(new LibraryException("Email đã tồn tại", failure));
        }
        if (message.contains("fk_reader_person")) {
            return Optional.of(new LibraryException("Không tìm thấy độc giả", failure));
        }
        return Optional.of(new LibraryException(
                "Thông tin độc giả không hợp lệ hoặc bị trùng dữ liệu", failure));
    }

    private static LibraryException translateCopyConstraint(String message, DataAccessException failure) {
        if (message.contains("barcode")) {
            return new LibraryException("Mã vạch đã tồn tại", failure);
        }
        if (message.contains("fk_copy_document")) {
            return new LibraryException("Không tìm thấy tài liệu", failure);
        }
        if (message.contains("fk_copy_slot")) {
            return new LibraryException("Không tìm thấy ô kệ", failure);
        }
        return new LibraryException("Bản sao không hợp lệ hoặc bị trùng dữ liệu", failure);
    }

    /**
     * Translates a checkout, return or inspection failure raised by the schema
     * triggers ({@code SIGNAL SQLSTATE '45000'}) into a user-facing message.
     *
     * @param failure DAO failure
     * @return a user-facing exception, or empty when the failure is not a
     *         trigger rejection
     */
    static Optional<LibraryException> loanFailure(DataAccessException failure) {
        SQLException sql = sqlCause(failure);
        if (sql == null || !SQL_STATE_SIGNAL.equals(sql.getSQLState())) {
            return Optional.empty();
        }
        String message = lowerCase(sql.getMessage());
        if (message.contains("khong tim thay ban sao")) {
            return Optional.of(new LibraryException("Không tìm thấy bản sao", failure));
        }
        if (message.contains("ban sao khong available")) {
            return Optional.of(new LibraryException("Bản sao không sẵn sàng để mượn", failure));
        }
        if (message.contains("the doc gia khong hop le")) {
            return Optional.of(new LibraryException("Thẻ độc giả không hợp lệ hoặc đã bị khoá", failure));
        }
        if (message.contains("vuot han muc")) {
            return Optional.of(new LibraryException("Độc giả đã hết hạn mức mượn", failure));
        }
        if (message.contains("dang muon tai lieu nay")) {
            return Optional.of(new LibraryException("Độc giả đang mượn tài liệu này", failure));
        }
        if (message.contains("con phat chua tra")) {
            return Optional.of(new LibraryException("Độc giả còn phạt chưa trả", failure));
        }
        if (message.contains("phieu da dong")) {
            return Optional.of(new LibraryException("Phiếu mượn đã đóng, không thể gửi trả", failure));
        }
        if (message.contains("chuyen trang thai ban sao")) {
            return Optional.of(new LibraryException("Chuyển trạng thái bản sao không hợp lệ", failure));
        }
        return Optional.of(new LibraryException("Không thể hoàn tất nghiệp vụ mượn trả", failure));
    }

    private static boolean isIntegrityViolation(SQLException sql) {
        return sql instanceof SQLIntegrityConstraintViolationException
                || SQL_STATE_INTEGRITY.equals(sql.getSQLState());
    }

    private static SQLException sqlCause(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof SQLException) {
                return (SQLException) current;
            }
            current = current.getCause();
        }
        return null;
    }

    private static String lowerCase(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }
}
