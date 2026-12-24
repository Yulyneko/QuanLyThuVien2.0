package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.model.ReaderForm;
import quanlythuvien.model.ReaderType;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Validates and normalizes the reader form.
 * <p>
 * Kept out of {@link ReaderService} so each class stays small; every failure
 * is a {@link LibraryException} with a message safe to show to the user.
 * </p>
 */
final class ReaderFormValidator {

    private static final int MIN_MEMBERSHIP_YEAR = 1900;
    private static final int MAX_USERNAME_LENGTH = 50;
    private static final int MAX_FULL_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 100;
    private static final int MAX_PHONE_LENGTH = 20;
    private static final int MAX_ADDRESS_LENGTH = 255;
    private static final int MAX_CARD_LENGTH = 20;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private ReaderFormValidator() {
    }

    /**
     * Validates the form and normalizes it in place.
     *
     * @param form     raw form values
     * @param creating true when creating a reader, so the username is checked
     * @param clock    clock used for the membership date check
     * @throws LibraryException when a field is missing or invalid
     */
    static void validate(ReaderForm form, boolean creating, ClockProvider clock) {
        Objects.requireNonNull(form, "form");
        form.setFullName(requiredText(form.getFullName(), "Họ tên không được để trống"));
        if (form.getFullName().length() > MAX_FULL_NAME_LENGTH) {
            throw new LibraryException("Họ tên tối đa " + MAX_FULL_NAME_LENGTH + " ký tự");
        }
        if (creating) {
            form.setUsername(requiredText(form.getUsername(),
                    "Tên đăng nhập không được để trống"));
            if (form.getUsername().length() > MAX_USERNAME_LENGTH) {
                throw new LibraryException("Tên đăng nhập tối đa " + MAX_USERNAME_LENGTH + " ký tự");
            }
        }
        form.setCardNumber(requiredText(form.getCardNumber(), "Mã thẻ không được để trống"));
        if (form.getCardNumber().length() > MAX_CARD_LENGTH) {
            throw new LibraryException("Mã thẻ tối đa " + MAX_CARD_LENGTH + " ký tự");
        }
        form.setEmail(normalizeEmail(form.getEmail()));
        form.setPhone(limitedText(form.getPhone(), MAX_PHONE_LENGTH, "Số điện thoại"));
        form.setAddress(limitedText(form.getAddress(), MAX_ADDRESS_LENGTH, "Địa chỉ"));
        form.setReaderType(requiredText(form.getReaderType(),
                "Loại độc giả không được để trống").toUpperCase(Locale.ROOT));
        requireKnownType(form.getReaderType());
        form.setMembershipDate(normalizeMembershipDate(form.getMembershipDate(), clock));
    }

    private static void requireKnownType(String readerType) {
        try {
            ReaderType.valueOf(readerType);
        } catch (IllegalArgumentException e) {
            throw new LibraryException("Loại độc giả không hợp lệ", e);
        }
    }

    private static String normalizeEmail(String rawEmail) {
        String email = optionalText(rawEmail);
        if (email == null) {
            return null;
        }
        String normalized = email.toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new LibraryException("Email không hợp lệ");
        }
        return normalized;
    }

    private static String normalizeMembershipDate(String rawDate, ClockProvider clock) {
        String value = requiredText(rawDate, "Ngày cấp thẻ không được để trống");
        LocalDate date;
        try {
            date = LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new LibraryException("Ngày cấp thẻ không hợp lệ", e);
        }
        if (date.isAfter(clock.today())) {
            throw new LibraryException("Ngày cấp thẻ không được ở tương lai");
        }
        if (date.getYear() < MIN_MEMBERSHIP_YEAR) {
            throw new LibraryException("Ngày cấp thẻ không hợp lệ");
        }
        return date.toString();
    }

    private static String limitedText(String value, int maxLength, String fieldName) {
        String text = optionalText(value);
        if (text != null && text.length() > maxLength) {
            throw new LibraryException(fieldName + " tối đa " + maxLength + " ký tự");
        }
        return text;
    }

    private static String requiredText(String value, String message) {
        String text = optionalText(value);
        if (text == null) {
            throw new LibraryException(message);
        }
        return text;
    }

    private static String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
