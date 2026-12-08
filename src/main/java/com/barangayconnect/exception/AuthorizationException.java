package com.barangayconnect.exception;

/**
 * Thrown when the logged-in user tries to perform an operation
 * that their role or ownership does not allow.
 *
 * <p>Services throw this even if the UI already hides the related button,
 * so security never depends on the UI alone.</p>
 */
public class AuthorizationException extends RuntimeException {

    public AuthorizationException(String message) {
        super(message);
    }
}
