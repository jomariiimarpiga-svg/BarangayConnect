package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.Notification;
import com.barangayconnect.model.PendingFile;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.Transaction;
import com.barangayconnect.model.User;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end business flows across the Resident and the Admin side, through the same services
 * the screens use: registration, profile completion, complaint with evidence, Admin review,
 * notification, dashboard, My Transactions and persistence after a "restart".
 */
class AdminResidentIntegrationTest {

    private static final String PASSWORD = "Secret123";

    private AppContext context;
    private User admin;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        admin = TestDatabase.createAdmin(context, "admin");
    }

    static PendingFile png(String name) {
        try {
            BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return new PendingFile(name, out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Resident profile(String first, String last) {
        Resident r = TestDatabase.residentDetails(first, last);
        r.setPurok("Purok 5");
        return r;
    }

    private User registerAndComplete(String username, String first, String last) {
        context.getAuthenticationService().registerAccount(username, PASSWORD, PASSWORD);
        User user = context.getAuthenticationService().login(username, PASSWORD);
        context.getResidentService().saveOwnProfile(user, profile(first, last));
        return user;
    }

    private static Complaint complaint(String subject) {
        Complaint c = new Complaint();
        c.setCategory("Noise Complaint");
        c.setSubject(subject);
        c.setDescription("Videoke until 2 AM every night.");
        c.setLocation("Mabini St., Purok 5");
        c.setIncidentDate(LocalDate.now().minusDays(1));
        return c;
    }

    @Test
    void completeComplaintFlowFromRegistrationToRestart() {
        // 1-2. Register and complete the profile without Admin help.
        context.getAuthenticationService().registerAccount("rosa.dc", PASSWORD, PASSWORD);
        User rosa = context.getAuthenticationService().login("rosa.dc", PASSWORD);
        assertFalse(context.getResidentService().isOwnProfileComplete(rosa));
        Resident saved = context.getResidentService().saveOwnProfile(rosa, profile("Rosa", "Dela Cruz"));
        assertTrue(saved.isProfileCompleted());
        assertEquals("Purok 5", saved.getPurok());
        assertEquals("Filipino", saved.getNationality());
        assertEquals("RES-001", saved.getResidentCode());
        assertEquals("Rosa Dela Cruz", context.getAuthenticationService().getAccount(rosa).getFullName());

        // 3. Submit a confidential complaint with evidence.
        Complaint input = complaint("Loud videoke");
        input.setConfidential(true);
        Complaint filed = context.getComplaintService().submit(rosa, input, List.of(png("photo.png")));
        assertEquals(ComplaintStatus.PENDING, filed.getStatus());

        // 4. The Admin sees it; confidential details stay hidden until opened, and opening is audited.
        Complaint listed = context.getComplaintService().listAll(admin, null, null, null, null, null, null).get(0);
        assertEquals(filed.getComplaintCode(), listed.getComplaintCode());
        assertTrue(listed.isConfidential());
        assertEquals(ComplaintService.CONFIDENTIAL_TEXT, listed.getDescription());
        assertTrue(context.getComplaintService().getEvidence(admin, filed.getId(), false).isEmpty());
        Complaint opened = context.getComplaintService().getDetails(admin, filed.getId(), true);
        assertEquals("Videoke until 2 AM every night.", opened.getDescription());
        List<Attachment> evidence = context.getComplaintService().getEvidence(admin, filed.getId(), true);
        assertEquals(1, evidence.size());
        assertNotNull(context.getAttachmentService().open(admin, evidence.get(0).id()));
        assertTrue(context.getComplaintService().getHistory(admin, filed.getId()).stream()
                .anyMatch(log -> "CONFIDENTIAL_VIEW".equals(log.getAction())));

        // The Admin assigns and updates the status (5-6).
        context.getComplaintService().assign(admin, filed.getId(), admin.getId());
        int unreadBefore = context.getNotificationService().countUnread(rosa);
        context.getComplaintService().updateStatus(admin, filed.getId(), ComplaintStatus.UNDER_REVIEW, "Checking");
        assertEquals(ComplaintStatus.UNDER_REVIEW, context.getComplaintService().getById(rosa, filed.getId()).getStatus());

        // 7. The resident is notified.
        assertEquals(unreadBefore + 1, context.getNotificationService().countUnread(rosa));
        Notification latest = context.getNotificationService().listMine(rosa, true, null).get(0);
        assertTrue(latest.message().contains("Under Review"));
        assertEquals(filed.getComplaintCode(), latest.recordRef());

        // 8. Dashboard and 9. My Transactions show the new status.
        assertEquals(0, context.getDashboardService().getResidentOverview(rosa).pendingComplaints());
        assertEquals(1, context.getDashboardService().getResidentOverview(rosa).openComplaints());
        List<Transaction> mine = context.getTransactionService().listMine(rosa, null, null, null, null);
        assertEquals(1, mine.size());
        assertEquals("Under Review", mine.get(0).status());

        // Audit trail keeps the previous and the new value.
        AuditLog change = context.getComplaintService().getHistory(admin, filed.getId()).stream()
                .filter(log -> "COMPLAINT_STATUS".equals(log.getAction())).findFirst().orElseThrow();
        assertEquals("Pending", change.getOldValue());
        assertEquals("Under Review", change.getNewValue());

        // 10. "Restart": a new application context reads the same data from MySQL.
        AppContext restarted = new AppContext(context.getConfig());
        User rosaAgain = restarted.getAuthenticationService().login("rosa.dc", PASSWORD);
        Complaint reloaded = restarted.getComplaintService().listMine(rosaAgain, null, null, null).get(0);
        assertEquals(ComplaintStatus.UNDER_REVIEW, reloaded.getStatus());
        assertNotNull(reloaded.getAssignedAdminName());
        assertEquals(1, restarted.getComplaintService().getEvidence(rosaAgain, reloaded.getId(), false).size());
        assertTrue(restarted.getResidentService().getOwnProfile(rosaAgain).isProfileCompleted());
    }

    @Test
    void residentsAreIsolatedFromEachOther() {
        User rosa = registerAndComplete("rosa.dc", "Rosa", "Dela Cruz");
        User ben = registerAndComplete("ben.cruz", "Ben", "Cruz");
        Complaint filed = context.getComplaintService().submit(rosa, complaint("Mine"), List.of(png("e.png")));
        int evidenceId = context.getComplaintService().getEvidence(rosa, filed.getId(), false).get(0).id();

        assertThrows(AuthorizationException.class, () -> context.getComplaintService().getById(ben, filed.getId()));
        assertThrows(AuthorizationException.class, () -> context.getAttachmentService().open(ben, evidenceId));
        assertTrue(context.getComplaintService().listMine(ben, null, null, null).isEmpty());
        assertTrue(context.getTransactionService().listMine(ben, null, null, null, null).isEmpty());
        // Residents cannot use Admin functions (enforced in the services, not only by hiding buttons).
        assertThrows(AuthorizationException.class, () -> context.getComplaintService()
                .updateStatus(rosa, filed.getId(), ComplaintStatus.RESOLVED, "self-approved"));
        assertThrows(AuthorizationException.class, () -> context.getComplaintService().assign(rosa, filed.getId(), null));
        assertThrows(AuthorizationException.class, () -> context.getNotificationService().broadcast(rosa, "x", "y"));
        assertThrows(AuthorizationException.class, () -> context.getResidentService().listResidentAccounts(rosa, null, null));
        // A notification of another user is never marked read.
        long rosaNotification = context.getNotificationService().listMine(rosa, false, null).get(0).id();
        assertFalse(context.getNotificationService().markRead(ben, rosaNotification));
    }

    @Test
    void profileRulesAndPhoto() {
        context.getAuthenticationService().registerAccount("nora", PASSWORD, PASSWORD);
        User nora = context.getAuthenticationService().login("nora", PASSWORD);

        Resident badPurok = profile("Nora", "Bago");
        badPurok.setPurok("Purok 8");
        assertThrows(ValidationException.class, () -> context.getResidentService().saveOwnProfile(nora, badPurok));
        Resident noNationality = profile("Nora", "Bago");
        noNationality.setNationality(" ");
        assertThrows(ValidationException.class, () -> context.getResidentService().saveOwnProfile(nora, noNationality));
        Resident future = profile("Nora", "Bago");
        future.setBirthDate(LocalDate.now().plusDays(1));
        assertThrows(ValidationException.class, () -> context.getResidentService().saveOwnProfile(nora, future));

        Resident saved = context.getResidentService().saveOwnProfile(nora, profile("Nora", "Bago"));
        assertEquals(LocalDate.now().getYear() - 1995 - (LocalDate.now().isBefore(LocalDate.of(LocalDate.now().getYear(), 5, 20)) ? 1 : 0),
                saved.getAge());

        // Photo: a text file renamed to .jpg is refused; a real PNG is stored.
        assertThrows(ValidationException.class, () -> context.getResidentService()
                .setOwnProfilePhoto(nora, new PendingFile("me.jpg", "not an image".getBytes())));
        assertThrows(ValidationException.class, () -> context.getResidentService()
                .setOwnProfilePhoto(nora, new PendingFile("me.pdf", "%PDF-1.4".getBytes())));
        Resident withPhoto = context.getResidentService().setOwnProfilePhoto(nora, png("me.png"));
        assertNotNull(context.getResidentService().getProfilePhoto(nora, withPhoto));
        User ben = registerAndComplete("ben.cruz", "Ben", "Cruz");
        assertThrows(AuthorizationException.class,
                () -> context.getResidentService().getProfilePhoto(ben, withPhoto));
        assertNotNull(context.getResidentService().getProfilePhoto(admin, withPhoto));
    }

    @Test
    void fileValidation() {
        User rosa = registerAndComplete("rosa.dc", "Rosa", "Dela Cruz");
        ComplaintService complaints = context.getComplaintService();
        assertThrows(ValidationException.class, () -> complaints.submit(rosa, complaint("a"),
                List.of(new PendingFile("virus.exe", new byte[]{'M', 'Z', 0, 0}))));
        assertThrows(ValidationException.class, () -> complaints.submit(rosa, complaint("b"),
                List.of(new PendingFile("big.png", new byte[AttachmentService.MAX_BYTES + 1]))));
        assertThrows(ValidationException.class, () -> complaints.submit(rosa, complaint("c"),
                List.of(png("1.png"), png("2.png"), png("3.png"), png("4.png"))));
        // Nothing was saved by the refused submissions.
        assertTrue(complaints.listMine(rosa, null, null, null).isEmpty());
        assertEquals(1, complaints.submit(rosa, complaint("d"), List.of(new PendingFile("doc.pdf",
                "%PDF-1.4 test".getBytes()))).getId());
    }

    @Test
    void complaintCategoriesAndOthers() {
        User rosa = registerAndComplete("rosa.dc", "Rosa", "Dela Cruz");
        assertEquals(15, ComplaintService.CATEGORIES.size());
        Complaint others = complaint("Unclear");
        others.setCategory("Others");
        assertThrows(ValidationException.class, () -> context.getComplaintService().submit(rosa, others));
        others.setCategoryOther("Illegal tarpaulin");
        Complaint saved = context.getComplaintService().submit(rosa, others);
        assertEquals("Others: Illegal tarpaulin", saved.getDisplayCategory());
        Complaint old = complaint("Old category");
        old.setCategory("Streetlight");
        assertThrows(ValidationException.class, () -> context.getComplaintService().submit(rosa, old));
        // Rejection needs a reason, and the reason reaches the resident.
        assertThrows(ValidationException.class, () -> context.getComplaintService()
                .updateStatus(admin, saved.getId(), ComplaintStatus.REJECTED, null));
        context.getComplaintService().updateStatus(admin, saved.getId(), ComplaintStatus.REJECTED, "Not barangay matter");
        assertTrue(context.getNotificationService().listMine(rosa, true, null).get(0).message()
                .contains("Not barangay matter"));
    }

    @Test
    void residentAccountManagementByAdmin() {
        User rosa = registerAndComplete("rosa.dc", "Rosa", "Dela Cruz");
        assertEquals(1, context.getResidentService().listResidentAccounts(admin, "rosa", null).size());
        context.getAuthenticationService().resetResidentPassword(admin, rosa.getId(), "NewPass2026", "NewPass2026");
        assertThrows(ValidationException.class, () -> context.getAuthenticationService().login("rosa.dc", PASSWORD));
        assertNotNull(context.getAuthenticationService().login("rosa.dc", "NewPass2026"));
        context.getAuthenticationService().setResidentAccountActive(admin, rosa.getId(), false);
        assertThrows(ValidationException.class, () -> context.getAuthenticationService().login("rosa.dc", "NewPass2026"));
        assertThrows(ValidationException.class, () -> context.getAuthenticationService()
                .resetResidentPassword(admin, admin.getId(), "NewPass2026", "NewPass2026"));
        int[] counts = context.getResidentService().countRegisteredAndIncomplete(admin);
        assertEquals(1, counts[0]);
        assertEquals(0, counts[1]);
    }

    @Test
    void emptyDatabaseShowsZeroCounters() {
        DashboardService.AdminOverview overview = context.getDashboardService().getAdminOverview(admin);
        assertEquals(0, overview.totalComplaints());
        assertEquals(0, overview.totalRequests());
        assertEquals(0, overview.upcomingAppointments());
        assertEquals(0, overview.activeEmergencies());
        assertEquals(0, overview.publishedAnnouncements());
        assertEquals(0, overview.pendingFeedback());
        User rosa = registerAndComplete("rosa.dc", "Rosa", "Dela Cruz");
        DashboardService.ResidentOverview mine = context.getDashboardService().getResidentOverview(rosa);
        assertEquals(0, mine.pendingComplaints());
        assertEquals(0, mine.activeRequests());
        assertEquals(0, mine.upcomingAppointments());
        assertEquals(0, mine.unreadNotifications());
    }
}
