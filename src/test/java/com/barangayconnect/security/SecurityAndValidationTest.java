package com.barangayconnect.security;

import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.validation.InputValidator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for password hashing, role checks and input validation (no database needed). */
class SecurityAndValidationTest {

    private static User user(int id, UserRole role) {
        User user = new User("u" + id, "hash", role, "Test");
        user.setId(id);
        return user;
    }

    @Test
    void hashIsSaltedAndVerifiable() {
        String first = PasswordHasher.hash("Secret123");
        String second = PasswordHasher.hash("Secret123");
        assertNotEquals(first, second, "Each hash must use a different random salt");
        assertTrue(PasswordHasher.matches("Secret123", first));
        assertFalse(PasswordHasher.matches("secret123", first));
    }

    @Test
    void invalidStoredHashNeverMatches() {
        assertFalse(PasswordHasher.matches("Secret123", "not-a-bcrypt-hash"));
        assertFalse(PasswordHasher.matches(null, PasswordHasher.hash("x1234567")));
    }

    @Test
    void adminChecks() {
        assertDoesNotThrow(() -> AccessGuard.requireAdmin(user(1, UserRole.ADMIN)));
        assertThrows(AuthorizationException.class, () -> AccessGuard.requireAdmin(user(2, UserRole.RESIDENT)));
        assertThrows(AuthorizationException.class, () -> AccessGuard.requireAdmin(null));
    }

    @Test
    void inactiveUserIsTreatedAsLoggedOut() {
        User inactive = user(3, UserRole.ADMIN);
        inactive.setActive(false);
        assertThrows(AuthorizationException.class, () -> AccessGuard.requireLoggedIn(inactive));
    }

    @Test
    void ownerOrAdminCheck() {
        User resident = user(5, UserRole.RESIDENT);
        assertDoesNotThrow(() -> AccessGuard.requireOwnerOrAdmin(resident, 5));
        assertThrows(AuthorizationException.class, () -> AccessGuard.requireOwnerOrAdmin(resident, 6));
        assertThrows(AuthorizationException.class, () -> AccessGuard.requireOwnerOrAdmin(resident, null));
        assertDoesNotThrow(() -> AccessGuard.requireOwnerOrAdmin(user(1, UserRole.ADMIN), 6));
    }

    @Test
    void usernameRules() {
        assertEquals("juan.dc", InputValidator.requireUsername("  juan.dc "));
        assertThrows(ValidationException.class, () -> InputValidator.requireUsername("ab"));
        assertThrows(ValidationException.class, () -> InputValidator.requireUsername("juan dc"));
        assertThrows(ValidationException.class, () -> InputValidator.requireUsername("juan;drop"));
    }

    @Test
    void passwordRules() {
        assertDoesNotThrow(() -> InputValidator.requireStrongPassword("Barangay1"));
        assertThrows(ValidationException.class, () -> InputValidator.requireStrongPassword("short1"));
        assertThrows(ValidationException.class, () -> InputValidator.requireStrongPassword("onlyletters"));
        assertThrows(ValidationException.class, () -> InputValidator.requireStrongPassword("12345678"));
    }

    @Test
    void contactAndEmailRules() {
        assertEquals("09171234567", InputValidator.optionalMobile("0917-123-4567"));
        assertNull(InputValidator.optionalMobile("  "));
        assertThrows(ValidationException.class, () -> InputValidator.optionalMobile("1234"));
        assertEquals("a@b.com", InputValidator.optionalEmail(" a@b.com "));
        assertThrows(ValidationException.class, () -> InputValidator.optionalEmail("a@b"));
    }

    @Test
    void nameAndDateRules() {
        assertEquals("Peña-O'Neil", InputValidator.requireName("Peña-O'Neil", "Last name"));
        assertThrows(ValidationException.class, () -> InputValidator.requireName("R2D2", "First name"));
        assertEquals(LocalDate.of(2026, 1, 31), InputValidator.requireDate("2026-01-31", "Date"));
        assertThrows(ValidationException.class, () -> InputValidator.requireDate("31/01/2026", "Date"));
        assertThrows(ValidationException.class,
                () -> InputValidator.requireNotFuture(LocalDate.now().plusDays(1), "Date"));
        assertThrows(ValidationException.class,
                () -> InputValidator.requireDateRange(LocalDate.now(), LocalDate.now().minusDays(1)));
    }

    @Test
    void textLengthLimits() {
        assertEquals("abc", InputValidator.requireText(" abc ", "Field", 3));
        assertThrows(ValidationException.class, () -> InputValidator.requireText("abcd", "Field", 3));
        assertThrows(ValidationException.class, () -> InputValidator.requireText(null, "Field", 3));
    }
}
