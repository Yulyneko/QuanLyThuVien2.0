package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import quanlythuvien.dao.DataAccessException;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Constraint-to-message translation for reader saves.
 */
@DisplayName("SqlFailureTranslator - reader constraint messages")
class SqlFailureTranslatorTest {

    @Test
    @DisplayName("a duplicate card number becomes the card message")
    void readerFailure_WithDuplicateCard_Translates() {
        Optional<LibraryException> translated = SqlFailureTranslator.readerFailure(
                integrity("Duplicate entry 'CARD-1' for key 'reader_detail.uq_reader_card'"));

        assertThat(translated).isPresent();
        assertThat(translated.get()).hasMessage("Mã thẻ đã tồn tại");
    }

    @Test
    @DisplayName("a duplicate username becomes the username message")
    void readerFailure_WithDuplicateUsername_Translates() {
        Optional<LibraryException> translated = SqlFailureTranslator.readerFailure(
                integrity("Duplicate entry 'sv01' for key 'uq_person_username'"));

        assertThat(translated).isPresent();
        assertThat(translated.get()).hasMessage("Tên đăng nhập đã tồn tại");
    }

    @Test
    @DisplayName("a duplicate email becomes the email message")
    void readerFailure_WithDuplicateEmail_Translates() {
        Optional<LibraryException> translated = SqlFailureTranslator.readerFailure(
                integrity("Duplicate entry 'a@example.com' for key 'uq_person_email'"));

        assertThat(translated).isPresent();
        assertThat(translated.get()).hasMessage("Email đã tồn tại");
    }

    @Test
    @DisplayName("a message mentioning email under another constraint keeps the generic message")
    void readerFailure_WithEmailWordButOtherConstraint_TranslatesGeneric() {
        Optional<LibraryException> translated = SqlFailureTranslator.readerFailure(
                integrity("Duplicate entry 'a@example.com' for key 'uq_person_phone'"));

        assertThat(translated).isPresent();
        assertThat(translated.get())
                .hasMessage("Thông tin độc giả không hợp lệ hoặc bị trùng dữ liệu");
    }

    @Test
    @DisplayName("an unknown integrity failure keeps a generic reader message")
    void readerFailure_WithUnknownConstraint_TranslatesGeneric() {
        Optional<LibraryException> translated = SqlFailureTranslator.readerFailure(
                integrity("Column 'reader_type' cannot be null"));

        assertThat(translated).isPresent();
        assertThat(translated.get())
                .hasMessage("Thông tin độc giả không hợp lệ hoặc bị trùng dữ liệu");
    }

    @Test
    @DisplayName("a non-constraint failure stays untranslated")
    void readerFailure_WithNonIntegrity_StaysEmpty() {
        Optional<LibraryException> translated = SqlFailureTranslator.readerFailure(
                new DataAccessException("save", new SQLException("connection reset")));

        assertThat(translated).isEmpty();
    }

    @Test
    @DisplayName("a failure without an SQL cause stays untranslated")
    void readerFailure_WithoutSqlCause_StaysEmpty() {
        Optional<LibraryException> translated = SqlFailureTranslator.readerFailure(
                new DataAccessException("save", null));

        assertThat(translated).isEmpty();
    }

    private static DataAccessException integrity(String message) {
        return new DataAccessException("save", new SQLIntegrityConstraintViolationException(message));
    }
}
