package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Announcement;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.AppointmentSlot;
import com.barangayconnect.model.AppointmentStatus;
import com.barangayconnect.model.CommunityEvent;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.EmergencyStatus;
import com.barangayconnect.model.EventStatus;
import com.barangayconnect.model.Feedback;
import com.barangayconnect.model.FeedbackStatus;
import com.barangayconnect.model.LostFoundReport;
import com.barangayconnect.model.LostFoundStatus;
import com.barangayconnect.model.PublicationStatus;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.ServiceType;
import com.barangayconnect.model.Transaction;
import com.barangayconnect.model.User;
import com.barangayconnect.reporting.Report;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Admin and Resident workflows of every module added in version 3: each test checks that a
 * resident submission reaches the Admin, that the Admin's action changes the record, that the
 * resident is notified and that invalid changes are refused.
 */
class ModuleWorkflowTest {

    private AppContext context;
    private User admin;
    private User juan;
    private User maria;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        admin = TestDatabase.createAdmin(context, "admin");
        juan = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        maria = TestDatabase.registerAndLogin(context, "maria", "Maria", "Clara");
    }

    private void sql(String statement) {
        try (Connection conn = context.getConnectionProvider().getConnection(); Statement st = conn.createStatement()) {
            st.execute(statement);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private int unread(User user) {
        return context.getNotificationService().countUnread(user);
    }

    // ------------------------------------------------------------------ service requests

    @Test
    void serviceCatalogueAndRequestWorkflow() {
        ServiceRequestService requests = context.getServiceRequestService();
        assertEquals(7, requests.listAvailableServices(juan).size());
        ServiceType permit = requests.saveService(admin, new ServiceType(0, "Barangay Permit", "For events",
                "Valid ID; letter", new BigDecimal("100.00"), 2, true));
        assertThrows(ValidationException.class, () -> requests.saveService(admin,
                new ServiceType(0, "Barangay Permit", null, null, null, null, true)));
        assertThrows(AuthorizationException.class, () -> requests.saveService(juan, permit));

        ServiceRequest input = new ServiceRequest();
        input.setRequestType("Barangay Permit");
        input.setPurpose("Birthday party");
        ServiceRequest saved = requests.submit(juan, input, List.of(AdminResidentIntegrationTest.png("id.png")));
        assertEquals(RequestStatus.PENDING, saved.getStatus());
        assertEquals(1, requests.getDocuments(admin, saved.getId()).size());
        assertThrows(AuthorizationException.class, () -> requests.getDocuments(maria, saved.getId()));

        // A deactivated service can no longer be requested.
        requests.saveService(admin, new ServiceType(permit.id(), permit.name(), permit.description(),
                permit.requirements(), permit.fee(), permit.processingDays(), false));
        assertThrows(ValidationException.class, () -> requests.submit(juan, input));

        int before = unread(juan);
        assertEquals(saved.getId(), requests.acceptNextRequest(admin).orElseThrow().getId());
        requests.updateStatus(admin, saved.getId(), RequestStatus.APPROVED, null);
        requests.updateStatus(admin, saved.getId(), RequestStatus.PROCESSING, null);
        requests.updateStatus(admin, saved.getId(), RequestStatus.READY_FOR_RELEASE, null);
        assertThrows(ValidationException.class,
                () -> requests.updateStatus(admin, saved.getId(), RequestStatus.REJECTED, "late"));
        requests.updateStatus(admin, saved.getId(), RequestStatus.COMPLETED, "Released");
        assertEquals(before + 5, unread(juan));
        assertEquals("Completed", context.getTransactionService()
                .listMine(juan, Transaction.Kind.SERVICE_REQUEST, null, null, null).get(0).status());
    }

    // ------------------------------------------------------------------ appointments

    @Test
    void appointmentBookingCapacityAndDoubleBooking() {
        AppointmentService appointments = context.getAppointmentService();
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        AppointmentSlot slot = appointments.createSlot(admin, tomorrow, LocalTime.of(9, 0), LocalTime.of(10, 0), 1, null);
        AppointmentSlot other = appointments.createSlot(admin, tomorrow, LocalTime.of(10, 0), LocalTime.of(11, 0), 2, null);
        assertThrows(ValidationException.class, () -> appointments.createSlot(admin, tomorrow, LocalTime.of(9, 0),
                LocalTime.of(9, 30), 1, null));
        assertThrows(ValidationException.class, () -> appointments.createSlot(admin, LocalDate.now().minusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 1, null));
        assertThrows(AuthorizationException.class, () -> appointments.createSlot(juan, tomorrow,
                LocalTime.of(13, 0), LocalTime.of(14, 0), 1, null));

        Appointment booked = appointments.book(juan, slot.id(), AppointmentService.PURPOSES.get(0), null);
        assertEquals(AppointmentStatus.PENDING, booked.status());
        assertThrows(ValidationException.class,   // full
                () -> appointments.book(maria, slot.id(), AppointmentService.PURPOSES.get(0), null));
        assertThrows(ValidationException.class,   // double booking
                () -> appointments.book(juan, slot.id(), AppointmentService.PURPOSES.get(0), null));
        assertEquals(1, appointments.listAvailableSlots(maria).size());
        assertThrows(ValidationException.class, () -> appointments.updateSlot(admin, slot.id(), 0, null, true));

        appointments.updateStatus(admin, booked.id(), AppointmentStatus.APPROVED, null);
        Appointment moved = appointments.reschedule(admin, booked.id(), other.id(), "Captain unavailable");
        assertEquals(other.id(), moved.slotId());
        assertEquals(1, appointments.listAvailableSlots(maria).stream().filter(s -> s.id() == slot.id()).count());
        assertThrows(ValidationException.class,   // cannot complete before the time
                () -> appointments.updateStatus(admin, booked.id(), AppointmentStatus.COMPLETED, null));
        assertEquals(1, context.getDashboardService().getResidentOverview(juan).upcomingAppointments());
        assertEquals(1, appointments.listUpcoming(admin).size());

        // Maria books and cancels her own appointment; she cannot cancel Juan's.
        Appointment hers = appointments.book(maria, slot.id(), "Others", "Ask about scholarship");
        assertThrows(AuthorizationException.class, () -> appointments.cancelOwn(maria, booked.id(), null));
        assertEquals(AppointmentStatus.CANCELLED, appointments.cancelOwn(maria, hers.id(), "Not needed").status());
        assertThrows(ValidationException.class, () -> appointments.book(maria, slot.id(), "Others", null));

        // After the appointment time the Admin records the outcome.
        sql("UPDATE appointment_slots SET slot_date = CURDATE() - INTERVAL 1 DAY WHERE id = " + other.id());
        assertEquals(AppointmentStatus.COMPLETED,
                appointments.updateStatus(admin, booked.id(), AppointmentStatus.COMPLETED, null).status());
        assertTrue(appointments.getHistory(juan, booked.id()).stream()
                .anyMatch(log -> "APPOINTMENT_RESCHEDULE".equals(log.getAction())));
    }

    @Test
    void simultaneousBookingsNeverExceedCapacity() throws Exception {
        AppointmentSlot slot = context.getAppointmentService().createSlot(admin, LocalDate.now().plusDays(2),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 3, null);
        List<User> people = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            people.add(TestDatabase.registerAndLogin(context, "booker" + i, "Booker", "Number" + (char) ('A' + i)));
        }
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (User person : people) {
                tasks.add(() -> {
                    try {
                        context.getAppointmentService().book(person, slot.id(), AppointmentService.PURPOSES.get(0), null);
                        return true;
                    } catch (ValidationException full) {
                        return false;
                    }
                });
            }
            int ok = 0;
            for (Future<Boolean> f : pool.invokeAll(tasks)) {
                ok += f.get() ? 1 : 0;
            }
            assertEquals(3, ok);
        } finally {
            pool.shutdownNow();
        }
    }

    // ------------------------------------------------------------------ emergency reports

    @Test
    void emergencyReportWorkflow() {
        EmergencyReportService emergencies = context.getEmergencyReportService();
        LocalDateTime now = LocalDateTime.now().minusMinutes(10);
        assertThrows(ValidationException.class, () -> emergencies.submit(juan, "Fire", "Smoke", "Purok 3", now,
                "", null));
        int adminUnread = unread(admin);
        EmergencyReport report = emergencies.submit(juan, "Fire", "Smoke from a house", "Purok 3", now,
                "09171234567", null);
        assertEquals(EmergencyStatus.NEW, report.status());
        assertEquals(adminUnread + 1, unread(admin));
        assertEquals(1, context.getDashboardService().getAdminOverview(admin).activeEmergencies());
        assertThrows(AuthorizationException.class, () -> emergencies.getById(maria, report.id()));

        emergencies.updateStatus(admin, report.id(), EmergencyStatus.ACKNOWLEDGED, "Tanod dispatched", null);
        emergencies.updateStatus(admin, report.id(), EmergencyStatus.RESPONDING, null, null);
        assertThrows(ValidationException.class,
                () -> emergencies.updateStatus(admin, report.id(), EmergencyStatus.RESOLVED, null, null));
        EmergencyReport resolved = emergencies.updateStatus(admin, report.id(), EmergencyStatus.RESOLVED, null,
                "Fire put out by BFP");
        assertEquals("Tanod dispatched", resolved.responseNotes());
        assertNotNull(resolved.closedAt());
        assertThrows(ValidationException.class,
                () -> emergencies.updateStatus(admin, report.id(), EmergencyStatus.NEW, null, null));
        assertEquals(0, context.getDashboardService().getAdminOverview(admin).activeEmergencies());
        assertEquals("Resolved", context.getTransactionService()
                .listMine(juan, Transaction.Kind.EMERGENCY, null, null, null).get(0).status());
    }

    // ------------------------------------------------------------------ announcements

    @Test
    void announcementPublishingAndVisibility() {
        AnnouncementService announcements = context.getAnnouncementService();
        context.getAuthenticationService().setNotifyAnnouncements(maria, false);
        Announcement draft = announcements.save(admin, 0, "Clean-up drive", "General",
                "Join us on Saturday.", true, null, null);
        assertEquals(PublicationStatus.DRAFT, draft.status());
        assertTrue(announcements.listPublished(juan, null, null, 10).isEmpty());
        assertThrows(ValidationException.class, () -> announcements.getById(juan, draft.id()));

        int juanBefore = unread(juan);
        int mariaBefore = unread(maria);
        announcements.changeStatus(admin, draft.id(), PublicationStatus.PUBLISHED, null);
        assertEquals(1, announcements.listPublished(juan, null, "clean", 10).size());
        assertEquals(juanBefore + 1, unread(juan));
        assertEquals(mariaBefore, unread(maria), "Maria turned announcement notifications off");
        assertThrows(ValidationException.class, () -> announcements.delete(admin, draft.id()));

        Announcement later = announcements.save(admin, 0, "Next month", "Advisory", "Water interruption.", false,
                null, null);
        announcements.changeStatus(admin, later.id(), PublicationStatus.PUBLISHED, LocalDateTime.now().plusDays(3));
        assertEquals(1, announcements.listPublished(juan, null, null, 10).size(), "scheduled one is not visible yet");
        assertEquals(juanBefore + 1, unread(juan), "its notification appears only from the publication date");

        announcements.changeStatus(admin, draft.id(), PublicationStatus.UNPUBLISHED, null);
        assertTrue(announcements.listPublished(juan, null, null, 10).isEmpty());
        announcements.changeStatus(admin, draft.id(), PublicationStatus.ARCHIVED, null);
        assertThrows(ValidationException.class, () -> announcements.save(admin, draft.id(), "x", "General", "y",
                false, null, null));
        Announcement scrap = announcements.save(admin, 0, "Typo", "General", "Oops", false, null, null);
        announcements.delete(admin, scrap.id());
        assertThrows(AuthorizationException.class, () -> announcements.listAll(juan, null, null));
    }

    // ------------------------------------------------------------------ events

    @Test
    void eventsPublishUpdateAndCancel() {
        EventService events = context.getEventService();
        LocalDate nextWeek = LocalDate.now().plusDays(7);
        CommunityEvent draft = events.save(admin, 0, "Barangay assembly", "Quarterly assembly", nextWeek,
                LocalTime.of(14, 0), LocalTime.of(16, 0), "Covered court", null);
        assertTrue(events.listForResidents(juan, true, null).isEmpty());
        int before = unread(juan);
        events.changeStatus(admin, draft.id(), EventStatus.PUBLISHED, null);
        assertEquals(1, events.listForResidents(juan, true, null).size());
        assertEquals("Upcoming", events.listForResidents(juan, true, null).get(0).timing());
        assertEquals(before + 1, unread(juan));
        events.save(admin, draft.id(), "Barangay assembly", "Quarterly assembly", nextWeek.plusDays(1),
                LocalTime.of(14, 0), null, "Covered court", null);
        assertEquals(before + 2, unread(juan), "a schedule change of a published event is announced");
        assertThrows(ValidationException.class, () -> events.changeStatus(admin, draft.id(), EventStatus.CANCELLED, null));
        events.changeStatus(admin, draft.id(), EventStatus.CANCELLED, "Typhoon signal no. 2");
        assertEquals("Cancelled", events.listForResidents(juan, true, null).get(0).timing());
        assertEquals(before + 3, unread(juan));
        assertEquals(0, context.getDashboardService().getAdminOverview(admin).upcomingEvents());
    }

    // ------------------------------------------------------------------ lost and found

    @Test
    void lostAndFoundWorkflow() {
        LostFoundService lostFound = context.getLostFoundService();
        LostFoundReport report = lostFound.submit(juan, LostFoundReport.Type.LOST, "Black wallet", "Wallet or Money",
                "Leather, with IDs", LocalDate.now(), "Plaza", "09171234567",
                List.of(AdminResidentIntegrationTest.png("wallet.png")));
        assertEquals(LostFoundStatus.OPEN, report.status());
        assertThrows(AuthorizationException.class, () -> lostFound.getById(maria, report.id()));
        assertTrue(lostFound.listMine(maria, null, null).isEmpty());
        assertThrows(ValidationException.class, () -> lostFound.submit(juan, LostFoundReport.Type.FOUND, "Phone",
                "Mobile Phone or Gadget", "x", LocalDate.now().plusDays(1), "x", "x", null));
        assertThrows(ValidationException.class,   // photos only
                () -> lostFound.submit(juan, LostFoundReport.Type.FOUND, "Phone", "Mobile Phone or Gadget", "x",
                        LocalDate.now(), "x", "x", List.of(new com.barangayconnect.model.PendingFile("a.pdf",
                                "%PDF-1".getBytes()))));
        assertEquals(1, context.getDashboardService().getAdminOverview(admin).unresolvedLostFound());
        assertThrows(ValidationException.class,
                () -> lostFound.updateStatus(admin, report.id(), LostFoundStatus.RETURNED, null));
        lostFound.updateStatus(admin, report.id(), LostFoundStatus.RETURNED, "Returned to Juan Luna, 3 Dec");
        lostFound.updateStatus(admin, report.id(), LostFoundStatus.ARCHIVED, null);
        assertEquals("Returned to Juan Luna, 3 Dec", lostFound.getById(juan, report.id()).adminNotes());
        assertEquals(0, context.getDashboardService().getAdminOverview(admin).unresolvedLostFound());
    }

    // ------------------------------------------------------------------ feedback

    @Test
    void feedbackInternalNotesStayWithAdmin() {
        FeedbackService feedback = context.getFeedbackService();
        assertThrows(ValidationException.class,
                () -> feedback.submit(juan, Feedback.Type.SERVICE_EXPERIENCE, "Clearance", "Fast", null));
        Feedback saved = feedback.submit(juan, Feedback.Type.SERVICE_EXPERIENCE, "Clearance", "Fast service", 5);
        feedback.updateHandling(admin, saved.id(), FeedbackStatus.IN_REVIEW, "Barangay Services", "Thank the staff");
        assertEquals("Thank the staff", feedback.getById(admin, saved.id()).internalNotes());
        assertNull(feedback.getById(juan, saved.id()).internalNotes());
        assertNull(feedback.listMine(juan, null, null).get(0).internalNotes());
        assertThrows(AuthorizationException.class, () -> feedback.getById(maria, saved.id()));
        assertThrows(ValidationException.class, () -> feedback.updateHandling(admin, saved.id(), FeedbackStatus.NEW,
                null, null));
        assertEquals(1, context.getDashboardService().getAdminOverview(admin).pendingFeedback());
    }

    // ------------------------------------------------------------------ notifications

    @Test
    void notificationInboxAndBroadcast() {
        int sent = context.getNotificationService().broadcast(admin, "Water interruption", "No water 8 AM - 5 PM.");
        assertEquals(2, sent);
        assertEquals(1, unread(juan));
        context.getNotificationService().sendToResident(admin,
                context.getResidentService().getOwnProfile(juan).getId(), "Your clearance", "Please pick it up.");
        assertEquals(2, unread(juan));
        long first = context.getNotificationService().listMine(juan, false, null).get(0).id();
        assertTrue(context.getNotificationService().markRead(juan, first));
        assertEquals(1, unread(juan));
        assertEquals(1, context.getNotificationService().markAllRead(juan));
        assertEquals(0, unread(juan));
        assertEquals(1, unread(maria));
        assertEquals(3, context.getNotificationService().listAllSent(admin, null, null, null).size());
        assertThrows(AuthorizationException.class,
                () -> context.getNotificationService().listAllSent(juan, null, null, null));
    }

    // ------------------------------------------------------------------ reports

    @Test
    void everyReportGeneratesFromRealRecords() {
        context.getFeedbackService().submit(juan, Feedback.Type.SUGGESTION, "More lights", "Purok 3 is dark", null);
        context.getLostFoundService().submit(juan, LostFoundReport.Type.FOUND, "Umbrella", "Other", "Blue",
                LocalDate.now(), "Chapel", "09171234567", null);
        for (Report.Type type : Report.Type.values()) {
            Report report = context.getReportService().generate(admin, type, null, null);
            assertNotNull(report.getColumns());
            assertFalse(report.getSummaryLines().isEmpty(), type + " has a summary");
        }
        Report feedback = context.getReportService().generate(admin, Report.Type.FEEDBACK, null, null);
        assertEquals(1, feedback.getRows().size());
        assertEquals(1, context.getReportService().generate(admin, Report.Type.FEEDBACK, null, null, "New")
                .getRows().size());
        assertEquals(0, context.getReportService().generate(admin, Report.Type.FEEDBACK, null, null, "Closed")
                .getRows().size());
        assertThrows(AuthorizationException.class,
                () -> context.getReportService().generate(juan, Report.Type.FEEDBACK, null, null));
    }

    @Test
    void transactionsCombineEveryModuleWithoutDuplicates() {
        context.getFeedbackService().submit(juan, Feedback.Type.FEEDBACK, "Thanks", "Good job", null);
        context.getEmergencyReportService().submit(juan, "Flood", "Knee-deep", "Purok 3",
                LocalDateTime.now().minusMinutes(5), "09171234567", null);
        context.getFeedbackService().submit(maria, Feedback.Type.FEEDBACK, "Hers", "Not Juan's", null);
        List<Transaction> all = context.getTransactionService().listMine(juan, null, null, null,
                TransactionService.Sort.NEWEST);
        assertEquals(2, all.size());
        assertEquals(2, all.stream().map(Transaction::code).distinct().count());
        assertEquals(1, context.getTransactionService().listMine(juan, Transaction.Kind.FEEDBACK, null, null, null).size());
        assertEquals(2, context.getTransactionService().listMine(juan, null, "New", null, null).size());
        assertEquals(1, context.getTransactionService().listMine(juan, null, null, "flood", null).size());
        assertThrows(AuthorizationException.class,
                () -> context.getTransactionService().listMine(admin, null, null, null, null));
    }
}
