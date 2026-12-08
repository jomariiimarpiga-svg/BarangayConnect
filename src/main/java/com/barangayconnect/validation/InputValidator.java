package com.barangayconnect.validation;

import com.barangayconnect.exception.ValidationException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/**
 * Reusable input checks shared by all services.
 *
 * <p>Each method throws a {@link ValidationException} with a message that can be
 * shown directly to the user. Validation happens in the service layer, so the
 * rules apply no matter which screen called the service.</p>
 */
public final class InputValidator {

    /** 4-30 characters: letters, digits, dot or underscore. */
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._]{4,30}$");
    /** Philippine mobile number format, for example 09171234567. */
    private static final Pattern PH_MOBILE = Pattern.compile("^09\\d{9}$");
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern NAME = Pattern.compile("^[\\p{L} .'-]+$");

    public static final int MIN_PASSWORD_LENGTH = 8;

    private InputValidator() {
    }

    /**
     * Ensures a required text field is filled in and not too long.
     *
     * @param value     the text to check
     * @param fieldName the label shown in the error message
     * @param maxLength maximum allowed length (matches the database column)
     * @return the trimmed value
     */
    public static String requireText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ValidationException(fieldName + " must be at most " + maxLength + " characters.");
        }
        return trimmed;
    }

    /**
     * Checks an optional text field. Blank input becomes {@code null}.
     *
     * @return the trimmed value, or {@code null} if blank
     */
    public static String optionalText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return requireText(value, fieldName, maxLength);
    }

    /** Names may contain letters (including ñ), spaces, periods, apostrophes and hyphens. */
    public static String requireName(String value, String fieldName) {
        String name = requireText(value, fieldName, 50);
        if (!NAME.matcher(name).matches()) {
            throw new ValidationException(fieldName + " contains invalid characters.");
        }
        return name;
    }

    public static String requireUsername(String value) {
        String username = requireText(value, "Username", 30);
        if (!USERNAME.matcher(username).matches()) {
            throw new ValidationException(
                    "Username must be 4-30 characters and use only letters, numbers, dots or underscores.");
        }
        return username;
    }

    /**
     * Requires at least 8 characters with at least one letter and one digit.
     *
     * @param password the new password
     */
    public static void requireStrongPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (password.length() > 72) {
            // BCrypt only uses the first 72 bytes of a password.
            throw new ValidationException("Password must be at most 72 characters.");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new ValidationException("Password must contain at least one letter and one number.");
        }
    }

    /** @return the number, or {@code null} if blank */
    public static String optionalMobile(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String digits = value.trim().replace(" ", "").replace("-", "");
        if (!PH_MOBILE.matcher(digits).matches()) {
            throw new ValidationException("Contact number must be an 11-digit mobile number starting with 09.");
        }
        return digits;
    }

    /** @return the email, or {@code null} if blank */
    public static String optionalEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String email = value.trim();
        if (email.length() > 100 || !EMAIL.matcher(email).matches()) {
            throw new ValidationException("Please enter a valid email address.");
        }
        return email;
    }

    /**
     * Parses a date typed as yyyy-MM-dd.
     *
     * @param text      the typed date
     * @param fieldName the label used in error messages
     * @return the parsed date
     */
    public static LocalDate requireDate(String text, String fieldName) {
        String value = requireText(text, fieldName, 10);
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ValidationException(fieldName + " must use the format YYYY-MM-DD (for example 2026-01-31).");
        }
    }

    /** @return the parsed date, or {@code null} if blank */
    public static LocalDate optionalDate(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return requireDate(text, fieldName);
    }

    /** Dates such as birth dates and incident dates cannot be in the future. */
    public static void requireNotFuture(LocalDate date, String fieldName) {
        if (date != null && date.isAfter(LocalDate.now())) {
            throw new ValidationException(fieldName + " cannot be in the future.");
        }
    }

    public static void requireDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("The start date must be on or before the end date.");
        }
    }

    public static <T> T requireSelection(T value, String fieldName) {
        if (value == null) {
            throw new ValidationException("Please select a " + fieldName + ".");
        }
        return value;
    }
}
