package quanlythuvien.service;

/**
 * Unchecked failure carrying a message safe to show to the user.
 */
public class LibraryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with a user-facing Vietnamese message.
     *
     * @param message message shown to the user
     */
    public LibraryException(String message) {
        super(message);
    }

    /**
     * Creates an exception that keeps the original cause for logging.
     *
     * @param message message shown to the user
     * @param cause   underlying failure
     */
    public LibraryException(String message, Throwable cause) {
        super(message, cause);
    }
}
