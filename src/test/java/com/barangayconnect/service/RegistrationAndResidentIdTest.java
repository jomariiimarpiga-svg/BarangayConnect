package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for Phase 1 + 2: "Create Your Account" (username and password only),
 * Resident ID generation (RES-001 .. RES-700) and role-checked login.
 */
class RegistrationAndResidentIdTest {

    private static final String PASSWORD = "Secret123";

    private AppContext context;
    private AuthenticationService auth;
    private ResidentService residents;
    private User admin;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        auth = context.getAuthenticationService();
        residents = context.getResidentService();
        admin = TestDatabase.createAdmin(context, "admin");
    }

    private void sql(String statement) {
        try (Connection conn = context.getConnectionProvider().getConnection();
             Statement st = conn.createStatement()) {
            st.execute(statement);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------
    // Create Your Account
    // ------------------------------------------------------------------

    @Test
    void accountOnlyRegistrationCreatesResidentWithFirstId() {
        Resident saved = auth.registerAccount("juan_01", PASSWORD, PASSWORD);

        assertEquals("RES-001", saved.getResidentCode());
        assertFalse(saved.isProfileCompleted());
        assertNull(saved.getFirstName());
        assertNotNull(saved.getUserId());

        User user = auth.login("juan_01", PASSWORD);
        assertEquals(UserRole.RESIDENT, user.getRole());
        Resident own = residents.getOwnProfile(user);
        assertEquals("RES-001", own.getResidentCode());
        assertFalse(own.isProfileCompleted());
        assertEquals(Resident.INCOMPLETE_NAME, own.getFullName());
    }

    @Test
    void registrationAlwaysCreatesResidentRoleNeverAdmin() {
        auth.registerAccount("admin2", PASSWORD, PASSWORD);
        User user = auth.login("admin2", PASSWORD);
        assertEquals(UserRole.RESIDENT, user.getRole());
        assertFalse(user.isAdmin());
    }

    @Test
    void passwordIsStoredAsBcryptHashNotPlainText() {
        auth.registerAccount("maria", PASSWORD, PASSWORD);
        try (Connection conn = context.getConnectionProvider().getConnection();
             Statement st = conn.createStatement();
             var rs = st.executeQuery("SELECT password_hash FROM users WHERE username = 'maria'")) {
            assertTrue(rs.next());
            String hash = rs.getString(1);
            assertNotEquals(PASSWORD, hash);
            assertTrue(hash.startsWith("$2a$"));
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void requiredFieldsAreValidated() {
        assertThrows(ValidationException.class, () -> auth.registerAccount("", PASSWORD, PASSWORD));
        assertThrows(ValidationException.class, () -> auth.registerAccount("  ", PASSWORD, PASSWORD));
        assertThrows(ValidationException.class, () -> auth.registerAccount("pedro", "", ""));
        assertThrows(ValidationException.class, () -> auth.registerAccount("pedro", PASSWORD, ""));
        assertThrows(ValidationException.class, () -> auth.registerAccount("pedro", PASSWORD, null));
    }

    @Test
    void mismatchedConfirmationIsRejected() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> auth.registerAccount("pedro", PASSWORD, "Secret124"));
        assertEquals("The passwords do not match.", e.getMessage());
    }

    @Test
    void weakPasswordIsRejected() {
        assertThrows(ValidationException.class, () -> auth.registerAccount("pedro", "short", "short"));
        assertThrows(ValidationException.class, () -> auth.registerAccount("pedro", "lettersonly", "lettersonly"));
    }

    @Test
    void duplicateUsernameIsRejectedEvenWithDifferentCase() {
        auth.registerAccount("pedro", PASSWORD, PASSWORD);
        assertThrows(ValidationException.class, () -> auth.registerAccount("pedro", PASSWORD, PASSWORD));
        assertThrows(ValidationException.class, () -> auth.registerAccount("PEDRO", PASSWORD, PASSWORD));
        // The failed attempts did not use up a Resident ID.
        assertEquals("RES-002", auth.registerAccount("pablo", PASSWORD, PASSWORD).getResidentCode());
    }

    @Test
    void registrationIsRecordedInAuditTrail() {
        Resident saved = auth.registerAccount("rosa", PASSWORD, PASSWORD);
        boolean found = context.getAuditService().getHistory("RESIDENT", saved.getResidentCode()).stream()
                .anyMatch(log -> "REGISTER".equals(log.getAction())
                        && saved.getResidentCode().equals(log.getEntityRef()));
        assertTrue(found);
    }

    // ------------------------------------------------------------------
    // Resident ID generation
    // ------------------------------------------------------------------

    @Test
    void idsAreSequentialAndSharedWithAdminAddedResidents() {
        assertEquals("RES-001", auth.registerAccount("first", PASSWORD, PASSWORD).getResidentCode());
        Resident walkIn = residents.addResident(admin, TestDatabase.residentDetails("Walk", "In"), "", "");
        assertEquals("RES-002", walkIn.getResidentCode());
        assertEquals("RES-003", auth.registerAccount("three", PASSWORD, PASSWORD).getResidentCode());
    }

    @Test
    void deletedResidentIdIsNeverReused() {
        Resident first = residents.addResident(admin, TestDatabase.residentDetails("First", "Person"), "", "");
        assertEquals("RES-001", first.getResidentCode());
        residents.deleteResident(admin, first.getId());

        Resident next = auth.registerAccount("next_one", PASSWORD, PASSWORD);
        assertEquals("RES-002", next.getResidentCode());
        assertTrue(residents.findByCode(admin, "RES-001").isEmpty());
    }

    @Test
    void registrationStopsWhenCapacityIsReached() {
        // Simulate a nearly full barangay: only 2 IDs left (699 and 700).
        sql("UPDATE id_sequences SET next_value = 699 WHERE name = 'RESIDENT'");

        assertEquals("RES-699", auth.registerAccount("near_full1", PASSWORD, PASSWORD).getResidentCode());
        assertEquals("RES-700", auth.registerAccount("near_full2", PASSWORD, PASSWORD).getResidentCode());

        ValidationException e = assertThrows(ValidationException.class,
                () -> auth.registerAccount("too_many", PASSWORD, PASSWORD));
        assertTrue(e.getMessage().contains("700"));
        // The refused registration left no account behind.
        assertThrows(ValidationException.class, () -> auth.login("too_many", PASSWORD));
        // The Admin cannot exceed the capacity either.
        assertThrows(ValidationException.class,
                () -> residents.addResident(admin, TestDatabase.residentDetails("Over", "Limit"), "", ""));
    }

    @Test
    void simultaneousRegistrationsNeverGetTheSameId() throws Exception {
        int people = 12;
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Callable<String>> tasks = new ArrayList<>();
            for (int i = 0; i < people; i++) {
                String username = "parallel" + i;
                tasks.add(() -> auth.registerAccount(username, PASSWORD, PASSWORD).getResidentCode());
            }
            Set<String> codes = new HashSet<>();
            for (Future<String> f : pool.invokeAll(tasks)) {
                codes.add(f.get());
            }
            assertEquals(people, codes.size(), "every registration must receive a different ID");
            for (int i = 1; i <= people; i++) {
                assertTrue(codes.contains(String.format("RES-%03d", i)));
            }
        } finally {
            pool.shutdownNow();
        }
    }

    // ------------------------------------------------------------------
    // Login page: role selection
    // ------------------------------------------------------------------

    @Test
    void roleCheckedLoginAcceptsMatchingRole() {
        auth.registerAccount("lito", PASSWORD, PASSWORD);
        assertEquals(UserRole.RESIDENT, auth.login("lito", PASSWORD, UserRole.RESIDENT).getRole());
        assertEquals(UserRole.ADMIN, auth.login("admin", TestDatabase.ADMIN_PASSWORD, UserRole.ADMIN).getRole());
    }

    @Test
    void roleCheckedLoginRefusesTheOtherRole() {
        auth.registerAccount("lito", PASSWORD, PASSWORD);
        assertThrows(ValidationException.class, () -> auth.login("lito", PASSWORD, UserRole.ADMIN));
        assertThrows(ValidationException.class,
                () -> auth.login("admin", TestDatabase.ADMIN_PASSWORD, UserRole.RESIDENT));
        // A wrong password still gives the generic message, without revealing the role.
        ValidationException wrong = assertThrows(ValidationException.class,
                () -> auth.login("admin", "WrongPass1", UserRole.RESIDENT));
        assertEquals(AuthenticationService.INVALID_LOGIN, wrong.getMessage());
    }

    // ------------------------------------------------------------------
    // Incomplete profiles
    // ------------------------------------------------------------------

    @Test
    void incompleteProfileCannotSubmitUntilCompleted() {
        auth.registerAccount("newbie", PASSWORD, PASSWORD);
        User newbie = auth.login("newbie", PASSWORD);

        Complaint input = new Complaint();
        input.setCategory(ComplaintService.CATEGORIES.get(0));
        input.setSubject("Loud karaoke");
        input.setDescription("Every night until 2 AM.");
        input.setLocation("Purok 2");
        input.setIncidentDate(LocalDate.now().minusDays(1));

        ValidationException e = assertThrows(ValidationException.class,
                () -> context.getComplaintService().submit(newbie, input));
        assertEquals(ResidentService.PROFILE_REQUIRED, e.getMessage());

        // The Admin completes the profile (Phase 3 will let the resident do this).
        Resident record = residents.getOwnProfile(newbie);
        Resident details = TestDatabase.residentDetails("Nora", "Bago");
        details.setId(record.getId());
        Resident completed = residents.updateResident(admin, details);
        assertTrue(completed.isProfileCompleted());
        assertEquals("RES-001", completed.getResidentCode());

        assertNotNull(context.getComplaintService().submit(newbie, input).getComplaintCode());
    }

    @Test
    void incompleteResidentsAreListedSafelyForAdmin() {
        auth.registerAccount("zeta", PASSWORD, PASSWORD);
        residents.addResident(admin, TestDatabase.residentDetails("Ana", "Abad"), "", "");
        List<Resident> byName = residents.listAll(admin, ResidentService.SortOption.NAME);
        assertEquals(2, byName.size());
        assertEquals("Abad, Ana", byName.get(0).getFullName());
        assertEquals(Resident.INCOMPLETE_NAME, byName.get(1).getFullName());
        assertEquals(1, residents.search(admin, "RES-001", ResidentService.SortOption.CODE).size());
    }
}
