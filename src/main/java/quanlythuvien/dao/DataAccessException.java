package quanlythuvien.dao;

/**
 * Unchecked wrapper for JDBC failures, so the web layer does not depend on
 * {@link java.sql.SQLException} signatures.
 */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Wraps a SQL failure.
     *
     * @param message human-readable context
     * @param cause   original exception
     */
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
