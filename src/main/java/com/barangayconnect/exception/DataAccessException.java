package com.barangayconnect.exception;

/**
 * Thrown when a database operation fails (connection problems, SQL errors).
 *
 * <p>It is unchecked so that DAO and service methods stay readable. The UI
 * catches it and shows {@link #getMessage()} as a friendly error message,
 * while the original {@link java.sql.SQLException} is kept as the cause
 * for logging and debugging.</p>
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public DataAccessException(String message) {
        super(message);
    }
}
