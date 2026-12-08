package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.User;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Integration tests: complaint submission, priority queue, status rules and data isolation. */
class ComplaintServiceTest {

    private AppContext context;
    private ComplaintService complaints;
    private User admin;
    private User juan;
    private User maria;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        complaints = context.getComplaintService();
        admin = TestDatabase.createAdmin(context, "admin");
        juan = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        maria = TestDatabase.registerAndLogin(context, "maria", "Maria", "Clara");
    }

    private static Complaint input(String subject) {
        Complaint c = new Complaint();
        c.setCategory("Noise Complaint");
        c.setSubject(subject);
        c.setDescription("Details of " + subject);
        c.setLocation("Rizal Ave.");
        c.setIncidentDate(LocalDate.now().minusDays(1));
        return c;
    }

    @Test
    void residentSubmissionIsForcedToOwnRecordAndNormalPriority() {
        Complaint attempt = input("Loud music");
        attempt.setPriority(PriorityLevel.URGENT);   // must be ignored
        attempt.setResidentId(999);                  // must be ignored

        Complaint saved = complaints.submit(juan, attempt);

        assertEquals("CMP-000001", saved.getComplaintCode());
        assertEquals(PriorityLevel.NORMAL, saved.getPriority());
        assertEquals(ComplaintStatus.PENDING, saved.getStatus());
        assertEquals(context.getResidentService().getOwnProfile(juan).getId(), saved.getResidentId());
    }

    @Test
    void residentsOnlySeeTheirOwnComplaints() {
        complaints.submit(juan, input("Juan complaint 1"));
        complaints.submit(juan, input("Juan complaint 2"));
        Complaint mariaComplaint = complaints.submit(maria, input("Maria complaint"));

        assertEquals(2, complaints.listMine(juan, null, null, null).size());
        assertEquals(1, complaints.listMine(maria, null, null, null).size());
        assertThrows(AuthorizationException.class, () -> complaints.getById(juan, mariaComplaint.getId()));
        assertThrows(AuthorizationException.class, () -> complaints.getHistory(juan, mariaComplaint.getId()));
        assertEquals(3, complaints.listAll(admin, null, null, null, null, null, null).size());
    }

    @Test
    void residentCannotChangeStatusOrPriority() {
        Complaint saved = complaints.submit(juan, input("Noise"));
        assertThrows(AuthorizationException.class,
                () -> complaints.updateStatus(juan, saved.getId(), ComplaintStatus.RESOLVED, "done"));
        assertThrows(AuthorizationException.class,
                () -> complaints.setPriority(juan, saved.getId(), PriorityLevel.URGENT));
        assertThrows(AuthorizationException.class, () -> complaints.getTriageOrder(juan));
    }

    @Test
    void statusRulesAreEnforced() {
        Complaint saved = complaints.submit(juan, input("Noise"));

        complaints.updateStatus(admin, saved.getId(), ComplaintStatus.UNDER_REVIEW, null);
        assertThrows(ValidationException.class,   // cannot go back to Pending
                () -> complaints.updateStatus(admin, saved.getId(), ComplaintStatus.PENDING, null));
        assertThrows(ValidationException.class,   // rejection needs remarks
                () -> complaints.updateStatus(admin, saved.getId(), ComplaintStatus.REJECTED, " "));

        Complaint resolved = complaints.updateStatus(admin, saved.getId(), ComplaintStatus.RESOLVED, "Fixed");
        assertNotNull(resolved.getResolvedAt());
        assertThrows(ValidationException.class,   // closed complaints cannot change
                () -> complaints.updateStatus(admin, saved.getId(), ComplaintStatus.IN_PROGRESS, null));
        assertThrows(ValidationException.class,
                () -> complaints.setPriority(admin, saved.getId(), PriorityLevel.HIGH));
    }

    @Test
    void triageOrderFollowsPriorityThenAge() {
        Complaint low = complaints.submit(juan, input("Low one"));
        Complaint normal = complaints.submit(juan, input("Normal one"));
        Complaint urgent = complaints.submit(maria, input("Urgent one"));
        Complaint closed = complaints.submit(maria, input("Already closed"));

        complaints.setPriority(admin, low.getId(), PriorityLevel.LOW);
        complaints.setPriority(admin, urgent.getId(), PriorityLevel.URGENT);
        complaints.setPriority(admin, closed.getId(), PriorityLevel.URGENT);
        complaints.updateStatus(admin, closed.getId(), ComplaintStatus.RESOLVED, "ok");

        List<Complaint> order = complaints.getTriageOrder(admin);
        assertEquals(List.of(urgent.getId(), normal.getId(), low.getId()),
                order.stream().map(Complaint::getId).toList(), "Closed complaints must be excluded");
        assertEquals(urgent.getId(), complaints.peekMostUrgent(admin).getId());
    }

    @Test
    void historyRecordsEveryChange() {
        Complaint saved = complaints.submit(juan, input("Noise"));
        complaints.setPriority(admin, saved.getId(), PriorityLevel.HIGH);
        complaints.updateStatus(admin, saved.getId(), ComplaintStatus.IN_PROGRESS, "Team sent");

        List<AuditLog> history = complaints.getHistory(juan, saved.getId());
        assertEquals(List.of("COMPLAINT_CREATE", "COMPLAINT_PRIORITY", "COMPLAINT_STATUS"),
                history.stream().map(AuditLog::getAction).toList());
    }

    @Test
    void invalidComplaintsAreRejected() {
        Complaint noSubject = input(" ");
        assertThrows(ValidationException.class, () -> complaints.submit(juan, noSubject));

        Complaint badCategory = input("X");
        badCategory.setCategory("Made-up category");
        assertThrows(ValidationException.class, () -> complaints.submit(juan, badCategory));

        Complaint future = input("Future");
        future.setIncidentDate(LocalDate.now().plusDays(2));
        assertThrows(ValidationException.class, () -> complaints.submit(juan, future));
    }

    @Test
    void adminCanFileForResidentWithPriority() {
        int mariaResidentId = context.getResidentService().getOwnProfile(maria).getId();
        Complaint walkIn = input("Walk-in report");
        walkIn.setResidentId(mariaResidentId);
        walkIn.setPriority(PriorityLevel.URGENT);

        Complaint saved = complaints.submit(admin, walkIn);
        assertEquals(PriorityLevel.URGENT, saved.getPriority());
        assertEquals(1, complaints.listMine(maria, null, null, null).size());
    }

    @Test
    void filtersAndSortingWork() {
        complaints.submit(juan, input("First"));
        Complaint second = complaints.submit(juan, input("Second"));
        complaints.setPriority(admin, second.getId(), PriorityLevel.URGENT);

        assertEquals(1, complaints.listAll(admin, null, PriorityLevel.URGENT, null, null, null, null).size());
        assertEquals(1, complaints.listAll(admin, null, null, "Second", null, null, null).size());
        assertEquals("Second", complaints.listAll(admin, null, null, null, null, null,
                ComplaintService.SortOption.PRIORITY).get(0).getSubject());
        assertThrows(ValidationException.class, () -> complaints.listAll(admin, null, null, null,
                LocalDate.now(), LocalDate.now().minusDays(1), null));
    }
}
