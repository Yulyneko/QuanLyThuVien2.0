package quanlythuvien.service;

import quanlythuvien.dao.DataAccessException;
import quanlythuvien.dao.PersonDao;
import quanlythuvien.dao.ReaderDao;
import quanlythuvien.model.LoanHistory;
import quanlythuvien.model.Page;
import quanlythuvien.model.ReaderForm;
import quanlythuvien.model.ReaderProfile;
import quanlythuvien.model.ReaderType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reader quota, lock and profile rules.
 * <p>
 * Quota comes from the {@link ReaderType} policy: STUDENT 3, LECTURER 10,
 * STAFF 5. The schema column {@code reader_detail.max_books_allowed} mirrors
 * that number and is written back on create/update.
 * </p>
 * <p>
 * {@code reader_detail.active} is the card flag: {@link #lock(String, boolean)}
 * with {@code true} stores {@code active = false}.
 * </p>
 */
public final class ReaderService {

    /** Default rows per page for reader lists and history. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    private static final int FIRST_PAGE = 1;
    private static final int MIN_MEMBERSHIP_YEAR = 1900;
    private static final int MAX_USERNAME_LENGTH = 50;
    private static final int MAX_FULL_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 100;
    private static final int MAX_PHONE_LENGTH = 20;
    private static final int MAX_ADDRESS_LENGTH = 255;
    private static final int MAX_CARD_LENGTH = 20;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final PersonDao personDao;
    private final ReaderDao readerDao;
    private final ClockProvider clock;
    private final ReaderPasswordPolicy passwords = new ReaderPasswordPolicy();

    /**
     * @param personDao read side
     * @param readerDao write and loan side
     * @param clock     clock used for lock and date checks
     */
    public ReaderService(PersonDao personDao, ReaderDao readerDao, ClockProvider clock) {
        this.personDao = Objects.requireNonNull(personDao, "personDao");
        this.readerDao = Objects.requireNonNull(readerDao, "readerDao");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Counts loans still out: status {@code BORROWED} or {@code OVERDUE}.
     *
     * @param readerId person primary key
     * @return active loan count
     */
    public int currentLoans(String readerId) {
        if (readerId == null || readerId.isBlank()) {
            return 0;
        }
        return readerDao.activeLoanCount(readerId.trim());
    }

    /**
     * Books the reader may still borrow.
     *
     * @param readerId person primary key
     * @return policy quota minus active loans, never below zero
     */
    public int remainingQuota(String readerId) {
        Optional<ReaderProfile> profile = profile(readerId);
        if (profile.isEmpty()) {
            return 0;
        }
        int quota = quotaOf(profile.get());
        return Math.max(quota - currentLoans(readerId), 0);
    }

    /**
     * Tells whether the reader may borrow right now.
     *
     * @param readerId person primary key
     * @return false when the reader is unknown, the card is locked, the account
     *         is temporarily locked or the quota is exhausted
     */
    public boolean canBorrow(String readerId) {
        Optional<ReaderProfile> profile = profile(readerId);
        if (profile.isEmpty()) {
            return false;
        }
        ReaderProfile reader = profile.get();
        return reader.isActive()
                && !isAccountLocked(reader)
                && remainingQuota(readerId) > 0;
    }

    /**
     * Locks or unlocks a reader card.
     *
     * @param personId person primary key
     * @param locked   true stores {@code reader_detail.active = false}
     * @throws LibraryException when the reader does not exist
     */
    public void lock(String personId, boolean locked) {
        String id = requiredText(personId, "Mã độc giả không được để trống");
        personDao.find(id).orElseThrow(() -> new LibraryException("Không tìm thấy độc giả"));
        readerDao.setActive(id, !locked);
    }

    /**
     * One page of readers filtered by name, card code or username.
     *
     * @param keyword fragment, may be {@code null}
     * @param page    1-based page number
     * @param size    requested page size
     * @return page of profiles
     */
    public Page<ReaderProfile> page(String keyword, int page, int size) {
        int pageNumber = clampPage(page);
        int pageSize = Math.max(size, FIRST_PAGE);
        String filter = optionalText(keyword);
        List<ReaderProfile> items = personDao.search(filter, pageNumber, pageSize);
        long total = personDao.count(filter);
        return new Page<>(items, pageNumber, pageSize, total);
    }

    /**
     * Loads one reader profile.
     *
     * @param personId person primary key
     * @return the profile, or empty when the id is blank or unknown
     */
    public Optional<ReaderProfile> profile(String personId) {
        if (personId == null || personId.isBlank()) {
            return Optional.empty();
        }
        return personDao.find(personId.trim());
    }

    /**
     * One page of the reader's loan history.
     *
     * @param readerId person primary key
     * @param page     1-based page number
     * @param size     requested page size
     * @return page of loans, newest first
     */
    public Page<LoanHistory> history(String readerId, int page, int size) {
        int pageNumber = clampPage(page);
        int pageSize = Math.max(size, FIRST_PAGE);
        String id = requiredText(readerId, "Mã độc giả không được để trống");
        List<LoanHistory> items = readerDao.history(id, pageNumber, pageSize);
        long total = readerDao.countHistory(id);
        return new Page<>(items, pageNumber, pageSize, total);
    }

    private static int clampPage(int page) {
        return Math.min(Math.max(page, FIRST_PAGE), CatalogService.MAX_PAGE);
    }

    /**
     * Creates a reader after validating the form.
     *
     * @param form raw form values
     * @return the generated person id
     * @throws LibraryException when a field is invalid or a unique key is taken
     */
    public String create(ReaderForm form) {
        validate(form, true);
        form.setPasswordHash(passwords.apply(form.getPassword(), true));
        try {
            return readerDao.create(form, quotaOf(form));
        } catch (DataAccessException e) {
            throw SqlFailureTranslator.readerFailure(e).orElseThrow(() -> e);
        }
    }

    /**
     * Updates a reader after validating the form. The username is immutable.
     *
     * @param personId person primary key
     * @param form     raw form values
     * @throws LibraryException when a field is invalid or a unique key is taken
     */
    public void update(String personId, ReaderForm form) {
        String id = requiredText(personId, "Mã độc giả không được để trống");
        form.setPersonId(id);
        validate(form, false);
        form.setPasswordHash(passwords.apply(form.getPassword(), false));
        if (!form.isActivePresent()) {
            personDao.find(id).ifPresent(current -> form.setActive(current.isActive()));
        }
        try {
            readerDao.update(form, quotaOf(form));
        } catch (DataAccessException e) {
            throw SqlFailureTranslator.readerFailure(e).orElseThrow(() -> e);
        }
    }

    private int quotaOf(ReaderProfile profile) {
        ReaderType type = profile.getReaderType();
        return type == null ? 0 : type.policy().maxBooks();
    }

    private int quotaOf(ReaderForm form) {
        return ReaderType.valueOf(form.getReaderType()).policy().maxBooks();
    }

    private boolean isAccountLocked(ReaderProfile profile) {
        LocalDateTime lockedUntil = profile.getLockedUntil();
        return lockedUntil != null && lockedUntil.isAfter(clock.localDateTime());
    }

    private void validate(ReaderForm form, boolean creating) {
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
        form.setMembershipDate(normalizeMembershipDate(form.getMembershipDate()));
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

    private String normalizeMembershipDate(String rawDate) {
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
