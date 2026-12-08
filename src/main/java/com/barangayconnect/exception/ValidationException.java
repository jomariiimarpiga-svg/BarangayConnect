package com.barangayconnect.exception;

/**
 * Thrown when user input or a business rule is not satisfied
 * (for example, a missing required field, a duplicate username,
 * or an invalid status change).
 *
 * <p>The message is written for end users and is shown directly in the UI.</p>
 */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
