package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.model.DocumentForm;
import quanlythuvien.service.doctype.DocumentType;
import quanlythuvien.service.doctype.DocumentTypes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Validates and normalizes the librarian document form.
 * <p>
 * Kept out of {@link CatalogAdminService} so each class stays small; every
 * failure is a {@link LibraryException} with a message safe to show to the
 * user.
 * </p>
 */
final class DocumentFormValidator {

    static final int MIN_PUBLISH_YEAR = 1500;

    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_AUTHOR_NAME_LENGTH = 150;
    private static final int MAX_PRICE_SCALE = 2;
    private static final int MAX_AUTHORS = 20;
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999.99");

    private DocumentFormValidator() {
    }

    /**
     * Latest plausible publish year, computed per call.
     *
     * @return current year + 1
     */
    static int maxPublishYear() {
        return java.time.Year.now().getValue() + 1;
    }

    /**
     * Validates the form and normalizes it in place.
     *
     * @param form raw form values
     * @throws LibraryException when a field is missing or out of range
     */
    static void validate(DocumentForm form) {
        Objects.requireNonNull(form, "form");
        String title = requiredText(form.getTitle(), "Tên tài liệu không được để trống");
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new LibraryException("Tên tài liệu tối đa " + MAX_TITLE_LENGTH + " ký tự");
        }
        form.setTitle(title);
        DocumentType type = DocumentTypes.of(form.getDocType());
        form.setDocType(type.getCode());
        form.setPrice(normalizePrice(form.getPrice()));
        form.setPublishYear(normalizePublishYear(form.getPublishYear()));
        form.setLoanPolicyId(requiredText(form.getLoanPolicyId(),
                "Chính sách mượn không được để trống"));
        form.setCategoryId(optionalText(form.getCategoryId()));
        form.setPublisherId(optionalText(form.getPublisherId()));
        form.setDescription(optionalText(form.getDescription()));
        DocumentDetailsValidator.normalize(form, type);
        form.setAuthors(normalizeAuthors(form.getAuthors()));
    }

    /**
     * Trims a required value.
     *
     * @param value   raw value
     * @param message failure message when blank
     * @return the trimmed value
     * @throws LibraryException when the value is blank
     */
    static String requiredText(String value, String message) {
        String text = optionalText(value);
        if (text == null) {
            throw new LibraryException(message);
        }
        return text;
    }

    /**
     * Trims a value, turning blank into {@code null}.
     *
     * @param value raw value
     * @return trimmed value or {@code null}
     */
    static String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizePrice(String rawPrice) {
        BigDecimal price = parsePrice(rawPrice);
        if (price.signum() <= 0) {
            throw new LibraryException("Giá phải lớn hơn 0");
        }
        checkPriceScale(price);
        checkPriceRange(price);
        return price.toPlainString();
    }

    private static BigDecimal parsePrice(String rawPrice) {
        if (rawPrice == null || rawPrice.isBlank()) {
            throw new LibraryException("Giá phải lớn hơn 0");
        }
        try {
            return new BigDecimal(rawPrice.trim());
        } catch (NumberFormatException e) {
            throw new LibraryException("Giá không hợp lệ", e);
        }
    }

    private static void checkPriceScale(BigDecimal price) {
        if (price.scale() > MAX_PRICE_SCALE) {
            throw new LibraryException("Giá tối đa " + MAX_PRICE_SCALE + " chữ số thập phân");
        }
    }

    private static void checkPriceRange(BigDecimal price) {
        if (price.compareTo(MAX_PRICE) > 0) {
            throw new LibraryException("Giá không được vượt quá " + MAX_PRICE.toPlainString());
        }
    }

    private static String normalizePublishYear(String rawYear) {
        if (rawYear == null || rawYear.isBlank()) {
            return null;
        }
        int year;
        try {
            year = Integer.parseInt(rawYear.trim());
        } catch (NumberFormatException e) {
            throw new LibraryException("Năm xuất bản không hợp lệ", e);
        }
        int maxYear = maxPublishYear();
        if (year < MIN_PUBLISH_YEAR || year > maxYear) {
            throw new LibraryException("Năm xuất bản phải nằm trong khoảng "
                    + MIN_PUBLISH_YEAR + " đến " + maxYear);
        }
        return String.valueOf(year);
    }

    private static String normalizeAuthors(String rawAuthors) {
        String text = optionalText(rawAuthors);
        if (text == null) {
            return null;
        }
        List<String> names = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String rawName : text.split(",")) {
            String name = rawName.trim().replaceAll("\\s+", " ");
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > MAX_AUTHOR_NAME_LENGTH) {
                throw new LibraryException("Tên tác giả tối đa " + MAX_AUTHOR_NAME_LENGTH + " ký tự");
            }
            if (seen.add(name.toLowerCase(Locale.ROOT))) {
                names.add(name);
            }
        }
        if (names.size() > MAX_AUTHORS) {
            throw new LibraryException("Tối đa " + MAX_AUTHORS + " tác giả");
        }
        return names.isEmpty() ? null : String.join(", ", names);
    }
}
