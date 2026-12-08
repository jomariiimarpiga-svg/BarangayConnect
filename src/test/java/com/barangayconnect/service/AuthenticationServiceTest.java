package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Integration tests: login, registration and password changes against MySQL. */
class AuthenticationServiceTest {

    private AppContext context;
    private AuthenticationService auth;
    private User admin;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        auth = context.getAuthenticationService();
        admin = TestDatabase.createAdmin(context, "admin");
    }

    @Test
    void validAdminLoginSucceeds() {
        User user = auth.login("admin", TestDatabase.ADMIN_PASSWORD);
        assertEquals(UserRole.ADMIN, user.getRole());
        assertTrue(user.isAdmin());
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSameMessage() {
        ValidationException wrongPassword = assertThrows(ValidationException.class,
                () -> auth.login("admin", "WrongPass1"));
        ValidationException unknownUser = assertThrows(ValidationException.class,
                () -> auth.login("nobody", "WrongPass1"));
        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
    }

    @Test
    void blankCredentialsAreRejected() {
        assertThrows(ValidationException.class, () -> auth.login("", "x"));
        assertThrows(ValidationException.class, () -> auth.login("admin", ""));
    }

    @Test
    void registrationCreatesLinkedAccountAndResidentRecord() {
        Resident saved = auth.registerResident(
                TestDatabase.residentDetails("Ana", "Reyes"), "ana.reyes", "Secret123", "Secret123");

        assertNotNull(saved.getResidentCode());
        assertTrue(saved.getResidentCode().matches("RES-\\d{3}"));
        assertNotNull(saved.getUserId());

        User user = auth.login("ana.reyes", "Secret123");
        assertEquals(UserRole.RESIDENT, user.getRole());
        assertEquals(saved.getUserId().intValue(), user.getId());
        assertEquals("Ana Reyes", user.getFullName());
    }

    @Test
    void passwordIsStoredAsBcryptHashNotPlainText() throws Exception {
        auth.registerResident(TestDatabase.residentDetails("Ben", "Cruz"), "ben.cruz", "Secret123", "Secret123");
        try (var conn = context.getConnectionProvider().getConnection();
             var rs = conn.createStatement().executeQuery(
                     "SELECT password_hash FROM users WHERE username = 'ben.cruz'")) {
            rs.next();
            String hash = rs.getString(1);
            assertNotEquals("Secret123", hash);
            assertTrue(hash.startsWith("$2a$"), "Expected a BCrypt hash");
        }
    }

    @Test
    void duplicateUsernameIsRejected() {
        auth.registerResident(TestDatabase.residentDetails("Ana", "Reyes"), "ana.r", "Secret123", "Secret123");
        ValidationException e = assertThrows(ValidationException.class, () -> auth.registerResident(
                TestDatabase.residentDetails("Carla", "Santos"), "ana.r", "Secret123", "Secret123"));
        assertTrue(e.getMessage().contains("already taken"));
    }

    @Test
    void duplicatePersonIsRejected() {
        auth.registerResident(TestDatabase.residentDetails("Ana", "Reyes"), "ana1", "Secret123", "Secret123");
        assertThrows(ValidationException.class, () -> auth.registerResident(
                TestDatabase.residentDetails("Ana", "Reyes"), "ana2", "Secret123", "Secret123"));
    }

    @Test
    void failedRegistrationLeavesNoOrphanAccount() {
        Resident invalid = TestDatabase.residentDetails("Ana", "Reyes");
        invalid.setContactNumber("12345"); // invalid mobile number
        assertThrows(ValidationException.class,
                () -> auth.registerResident(invalid, "orphan", "Secret123", "Secret123"));
        assertThrows(ValidationException.class, () -> auth.login("orphan", "Secret123"));
    }

    @Test
    void weakOrMismatchedPasswordsAreRejected() {
        assertThrows(ValidationException.class, () -> auth.registerResident(
                TestDatabase.residentDetails("A", "B"), "user1", "short1", "short1"));
        assertThrows(ValidationException.class, () -> auth.registerResident(
                TestDatabase.residentDetails("A", "B"), "user1", "lettersonly", "lettersonly"));
        assertThrows(ValidationException.class, () -> auth.registerResident(
                TestDatabase.residentDetails("A", "B"), "user1", "Secret123", "Secret124"));
    }

    @Test
    void changePasswordRequiresCurrentPassword() {
        User loggedIn = auth.login("admin", TestDatabase.ADMIN_PASSWORD);
        assertThrows(ValidationException.class,
                () -> auth.changePassword(loggedIn, "wrong", "NewPass123", "NewPass123"));

        auth.changePassword(loggedIn, TestDatabase.ADMIN_PASSWORD, "NewPass123", "NewPass123");
        assertThrows(ValidationException.class, () -> auth.login("admin", TestDatabase.ADMIN_PASSWORD));
        assertNotNull(auth.login("admin", "NewPass123"));
    }

    @Test
    void loginAndFailedLoginAreAudited() {
        auth.login("admin", TestDatabase.ADMIN_PASSWORD);
        assertThrows(ValidationException.class, () -> auth.login("admin", "bad-password1"));

        List<AuditLog> logs = context.getAuditService().getRecent(admin, 10);
        assertTrue(logs.stream().anyMatch(l -> l.getAction().equals("LOGIN")));
        assertTrue(logs.stream().anyMatch(l -> l.getAction().equals("LOGIN_FAILED")));
    }
}
