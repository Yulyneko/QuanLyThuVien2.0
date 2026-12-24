package quanlythuvien.service;

import quanlythuvien.error.LibraryException;
import quanlythuvien.dao.ReaderCodeDao;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Persistent 8-character reader code used at the service desk.
 * <p>
 * Each reader account owns one code shown in the profile. The reader may
 * replace it once per calendar day; the old code stops resolving immediately.
 * The code is never stored in a URL by this service and is not logged.
 * </p>
 */
public class ReaderCodeService {

    /** Alphabet without ambiguous characters (I, O, 0, 1) for manual entry. */
    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    /** Fixed length of a reader code. */
    static final int CODE_LENGTH = 8;
    private static final int MAX_ATTEMPTS = 5;
    private static final String ALREADY_CHANGED =
            "Hôm nay bạn đã đổi mã độc giả rồi, ngày mai có thể đổi tiếp";

    private final ReaderCodeDao dao;
    private final ClockProvider clock;
    private final SecureRandom random = new SecureRandom();

    /**
     * Creates the service.
     *
     * @param dao   reader code store
     * @param clock clock used for the daily change limit
     */
    public ReaderCodeService(ReaderCodeDao dao, ClockProvider clock) {
        this.dao = Objects.requireNonNull(dao, "dao");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Returns the reader's current code, creating one on first use.
     *
     * @param personId reader primary key
     * @return 8-character code
     * @throws LibraryException when the code cannot be created
     */
    public String getOrCreate(String personId) {
        String id = requiredText(personId, "Mã độc giả không được để trống");
        Optional<String> existing = dao.codeOf(id);
        if (existing.isPresent()) {
            return existing.get();
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            if (dao.insert(id, generateCode())) {
                return dao.codeOf(id).orElseThrow(() -> new LibraryException(
                        "Không đọc được mã độc giả vừa tạo"));
            }
            Optional<String> raced = dao.codeOf(id);
            if (raced.isPresent()) {
                return raced.get();
            }
        }
        throw new LibraryException("Không tạo được mã độc giả, vui lòng thử lại");
    }

    /**
     * Replaces the reader's code once per calendar day.
     *
     * @param personId reader primary key
     * @return the new code
     * @throws LibraryException when the code was already changed today or
     *                          cannot be generated
     */
    public String change(String personId) {
        String id = requiredText(personId, "Mã độc giả không được để trống");
        String current = getOrCreate(id);
        LocalDate today = clock.today();
        if (changedToday(id, today)) {
            throw new LibraryException(ALREADY_CHANGED);
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String next = generateCode();
            if (next.equals(current)) {
                continue;
            }
            if (dao.updateCode(id, next, today)) {
                return next;
            }
            if (changedToday(id, today)) {
                throw new LibraryException(ALREADY_CHANGED);
            }
        }
        throw new LibraryException("Không đổi được mã độc giả, vui lòng thử lại");
    }

    /**
     * Resolves a code typed at the desk to its reader account.
     *
     * @param rawCode raw input, case and surrounding spaces are ignored
     * @return reader primary key, or empty when blank or unknown
     */
    public Optional<String> resolve(String rawCode) {
        String code = normalize(rawCode);
        if (code == null) {
            return Optional.empty();
        }
        return dao.personOf(code);
    }

    /**
     * Normalizes desk input for lookup.
     *
     * @param rawCode raw input
     * @return trimmed upper-case code, or null when blank or not 8 characters
     */
    static String normalize(String rawCode) {
        if (rawCode == null) {
            return null;
        }
        String trimmed = rawCode.trim().toUpperCase(Locale.ROOT);
        return trimmed.length() == CODE_LENGTH ? trimmed : null;
    }

    /**
     * Generates a random 8-character code.
     * Package-private for testing.
     *
     * @return code drawn from {@link #ALPHABET}
     */
    String generateCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int index = 0; index < CODE_LENGTH; index++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    private boolean changedToday(String personId, LocalDate today) {
        Optional<LocalDate> last = dao.changedOn(personId);
        return last.isPresent() && !last.get().isBefore(today);
    }

    private static String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new LibraryException(message);
        }
        return value.trim();
    }
}
