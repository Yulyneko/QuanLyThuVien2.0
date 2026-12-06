package quanlythuvien.service;

import quanlythuvien.model.DocumentForm;

import java.math.BigDecimal;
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
    private static final int MAX_ISBN_LENGTH = 20;
    private static final int MAX_PRICE_SCALE = 2;
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999.99");
    private static final String DOC_TYPE_BOOK = "BOOK";
    private static final Set<String> DOC_TYPES =
            Set.of(DOC_TYPE_BOOK, "MAGAZINE", "EBOOK", "RESEARCH_REPORT");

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
        form.setDocType(normalizeDocType(form.getDocType()));
        form.setPrice(normalizePrice(form.getPrice()));
        form.setPublishYear(normalizePublishYear(form.getPublishYear()));
        form.setLoanPolicyId(requiredText(form.getLoanPolicyId(),
                "Chính sách mượn không được để trống"));
        form.setCategoryId(optionalText(form.getCategoryId()));
        form.setPublisherId(optionalText(form.getPublisherId()));
        form.setDescription(optionalText(form.getDescription()));
        if (DOC_TYPE_BOOK.equals(form.getDocType())) {
            form.setIsbn(normalizeIsbn(form.getIsbn()));
            form.setPageCount(normalizePageCount(form.getPageCount()));
        } else {
            form.setIsbn(null);
            form.setPageCount(null);
        }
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

    private static String normalizeDocType(String rawType) {
        String type = optionalText(rawType);
        if (type == null) {
            throw new LibraryException("Loại tài liệu không hợp lệ");
        }
        String upper = type.toUpperCase(Locale.ROOT);
        if (!DOC_TYPES.contains(upper)) {
            throw new LibraryException("Loại tài liệu không hợp lệ");
        }
        return upper;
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

    private static String normalizeIsbn(String rawIsbn) {
        String isbn = optionalText(rawIsbn);
        if (isbn != null && isbn.length() > MAX_ISBN_LENGTH) {
            throw new LibraryException("ISBN tối đa " + MAX_ISBN_LENGTH + " ký tự");
        }
        return isbn;
    }

    private static String normalizePageCount(String rawPageCount) {
        if (rawPageCount == null || rawPageCount.isBlank()) {
            return null;
        }
        int pageCount;
        try {
            pageCount = Integer.parseInt(rawPageCount.trim());
        } catch (NumberFormatException e) {
            throw new LibraryException("Số trang không hợp lệ", e);
        }
        if (pageCount <= 0) {
            throw new LibraryException("Số trang phải lớn hơn 0");
        }
        return String.valueOf(pageCount);
    }
}
