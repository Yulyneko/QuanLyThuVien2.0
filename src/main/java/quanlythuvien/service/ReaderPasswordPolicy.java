package quanlythuvien.service;

/**
 * Password rule for reader accounts: required and at least
 * {@value #MIN_LENGTH} characters on create, optional on update (a blank
 * value means "keep the stored hash"), always stored as a PBKDF2 hash.
 */
final class ReaderPasswordPolicy {

    /** Minimum raw password length enforced on create and on change. */
    static final int MIN_LENGTH = 8;

    private final AuthService auth = new AuthService();

    /**
     * Validates the raw password and returns the hash to store.
     *
     * @param rawPassword password as typed; may be null or blank on update
     * @param creating    true when the reader is being created
     * @return the PBKDF2 hash, or {@code null} when updating with a blank password
     * @throws LibraryException when creating without a password or the password
     *                          is shorter than {@value #MIN_LENGTH} characters
     */
    String apply(String rawPassword, boolean creating) {
        if (rawPassword == null || rawPassword.isBlank()) {
            if (creating) {
                throw new LibraryException("Mật khẩu không được để trống");
            }
            return null;
        }
        if (rawPassword.length() < MIN_LENGTH) {
            throw new LibraryException(
                    "Mật khẩu phải có ít nhất " + MIN_LENGTH + " ký tự");
        }
        return auth.hashPassword(rawPassword);
    }
}
