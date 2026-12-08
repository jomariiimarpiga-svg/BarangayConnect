package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Integration tests: resident management, hash-table lookup and role restrictions. */
class ResidentServiceTest {

    private AppContext context;
    private ResidentService residents;
    private User admin;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        residents = context.getResidentService();
        admin = TestDatabase.createAdmin(context, "admin");
    }

    @Test
    void adminCanAddResidentWithoutAccount() {
        Resident saved = residents.addResident(admin, TestDatabase.residentDetails("Lito", "Lapid"), "", "");
        assertEquals("RES-001", saved.getResidentCode());
        assertFalse(saved.hasAccount());
    }

    @Test
    void adminCanAddResidentWithAccount() {
        Resident saved = residents.addResident(admin, TestDatabase.residentDetails("Lito", "Lapid"),
                "lito", "Lapid1234");
        assertTrue(saved.hasAccount());
        assertNotNull(context.getAuthenticationService().login("lito", "Lapid1234"));
    }

    @Test
    void findByCodeUsesHashTableAndFindsNewRecords() {
        for (int i = 0; i < 25; i++) {
            residents.addResident(admin, TestDatabase.residentDetails("Person", "Number" + (char) ('A' + i)), "", "");
        }
        assertEquals("NumberJ", residents.findByCode(admin, "RES-010").orElseThrow().getLastName());
        // Lower-case input is normalised to the stored code format.
        assertTrue(residents.findByCode(admin, "res-025").isPresent());
        // An old five-digit ID (from before the RES-001 format) still finds the resident.
        assertEquals("RES-025", residents.findByCode(admin, "RES-00025").orElseThrow().getResidentCode());
        assertTrue(residents.findByCode(admin, "RES-99999").isEmpty());
        assertEquals(25, residents.getIndexForInspection(admin).size());
    }

    @Test
    void searchByExactCodeOrPartialName() {
        residents.addResident(admin, TestDatabase.residentDetails("Maria", "Clara"), "", "");
        residents.addResident(admin, TestDatabase.residentDetails("Jose", "Rizal"), "", "");

        assertEquals(1, residents.search(admin, "RES-002", ResidentService.SortOption.CODE).size());
        assertEquals("Clara", residents.search(admin, "clar", ResidentService.SortOption.NAME).get(0).getLastName());
        assertEquals(2, residents.search(admin, "", ResidentService.SortOption.CODE).size());
    }

    @Test
    void listIsSortedWithRequestedOrder() {
        residents.addResident(admin, TestDatabase.residentDetails("Zed", "Zamora"), "", "");
        residents.addResident(admin, TestDatabase.residentDetails("Amy", "Abad"), "", "");
        List<Resident> byName = residents.listAll(admin, ResidentService.SortOption.NAME);
        assertEquals("Abad", byName.get(0).getLastName());
        List<Resident> newest = residents.listAll(admin, ResidentService.SortOption.NEWEST);
        assertEquals("Abad", newest.get(0).getLastName());
    }

    @Test
    void updateKeepsAccountNameInSync() {
        Resident saved = residents.addResident(admin, TestDatabase.residentDetails("Lito", "Lapid"),
                "lito", "Lapid1234");
        saved.setFirstName("Manuel");
        residents.updateResident(admin, saved);

        User user = context.getAuthenticationService().login("lito", "Lapid1234");
        assertEquals("Manuel Lapid", user.getFullName());
    }

    @Test
    void invalidInputIsRejected() {
        Resident future = TestDatabase.residentDetails("Baby", "Future");
        future.setBirthDate(LocalDate.now().plusDays(1));
        assertThrows(ValidationException.class, () -> residents.addResident(admin, future, "", ""));

        Resident badEmail = TestDatabase.residentDetails("Bad", "Email");
        badEmail.setEmail("not-an-email");
        assertThrows(ValidationException.class, () -> residents.addResident(admin, badEmail, "", ""));

        Resident noAddress = TestDatabase.residentDetails("No", "Address");
        noAddress.setAddress("  ");
        assertThrows(ValidationException.class, () -> residents.addResident(admin, noAddress, "", ""));
    }

    @Test
    void residentCannotUseAdminOperations() {
        User resident = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        assertThrows(AuthorizationException.class,
                () -> residents.listAll(resident, ResidentService.SortOption.CODE));
        assertThrows(AuthorizationException.class, () -> residents.findByCode(resident, "RES-001"));
        assertThrows(AuthorizationException.class,
                () -> residents.addResident(resident, TestDatabase.residentDetails("X", "Y"), "", ""));
    }

    @Test
    void residentCannotReadAnotherResidentsRecord() {
        Resident other = residents.addResident(admin, TestDatabase.residentDetails("Other", "Person"), "", "");
        User resident = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        assertThrows(AuthorizationException.class, () -> residents.getById(resident, other.getId()));
        assertEquals("Luna", residents.getOwnProfile(resident).getLastName());
    }

    @Test
    void residentCanUpdateOnlyOwnContactDetails() {
        User resident = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        Resident updated = residents.updateOwnProfile(resident, "99 New St.", "09998887777", "", "Married");
        assertEquals("99 New St.", updated.getAddress());
        assertNull(updated.getEmail());
        assertEquals("Luna", updated.getLastName());
    }

    @Test
    void deactivationBlocksLoginAndActivationRestoresIt() {
        User resident = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        int residentId = residents.getOwnProfile(resident).getId();

        residents.setActive(admin, residentId, false);
        ValidationException e = assertThrows(ValidationException.class,
                () -> context.getAuthenticationService().login("juan", "Resident123"));
        assertTrue(e.getMessage().contains("deactivated"));

        residents.setActive(admin, residentId, true);
        assertNotNull(context.getAuthenticationService().login("juan", "Resident123"));
    }

    @Test
    void residentWithSubmissionsCannotBeDeleted() {
        User resident = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        Complaint complaint = new Complaint();
        complaint.setCategory("Public Safety");
        complaint.setSubject("Dark street");
        complaint.setDescription("Light is broken");
        complaint.setLocation("Mabini St.");
        complaint.setIncidentDate(LocalDate.now());
        context.getComplaintService().submit(resident, complaint);

        int residentId = residents.getOwnProfile(resident).getId();
        assertThrows(ValidationException.class, () -> residents.deleteResident(admin, residentId));
    }

    @Test
    void residentWithoutSubmissionsCanBeDeletedWithAccount() {
        Resident saved = residents.addResident(admin, TestDatabase.residentDetails("Temp", "Person"),
                "temp", "Temp12345");
        residents.deleteResident(admin, saved.getId());
        assertTrue(residents.findByCode(admin, saved.getResidentCode()).isEmpty());
        assertThrows(ValidationException.class,
                () -> context.getAuthenticationService().login("temp", "Temp12345"));
    }
}
