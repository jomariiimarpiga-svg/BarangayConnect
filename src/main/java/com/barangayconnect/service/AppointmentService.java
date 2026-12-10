package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.AppointmentDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.AppointmentSlot;
import com.barangayconnect.model.AppointmentStatus;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Appointments: the Admin opens schedules (date, time range, capacity); residents book a
 * schedule for a purpose; the Admin approves, rejects, reschedules, cancels, or marks the
 * appointment Completed or No Show.
 *
 * <p><b>No double booking, no overbooking:</b> booking and rescheduling lock the schedule row
 * ({@code SELECT ... FOR UPDATE}) and count its Pending and Approved bookings inside the same
 * transaction, so two residents cannot take the last place at the same moment, and a resident
 * cannot hold two active bookings for the same schedule.</p>
 */
public class AppointmentService {

    public static final List<String> PURPOSES = List.of(
            "Document request follow-up", "Consultation with the Barangay Captain", "Lupon / mediation hearing",
            "Certification or clearance inquiry", "Social welfare assistance", "Others");

    private final ConnectionProvider db;
    private final AppointmentDAO appointmentDAO;
    private final ResidentService residentService;
    private final AuditService audit;
    private final NotificationService notifications;

    public AppointmentService(ConnectionProvider db, AppointmentDAO appointmentDAO, ResidentService residentService,
                              AuditService audit, NotificationService notifications) {
        this.db = db;
        this.appointmentDAO = appointmentDAO;
        this.residentService = residentService;
        this.audit = audit;
        this.notifications = notifications;
    }

    // ------------------------------------------------------------------
    // Schedules (Admin)
    // ------------------------------------------------------------------

    /** Admin: opens a new schedule. */
    public AppointmentSlot createSlot(User actor, LocalDate date, LocalTime start, LocalTime end, int capacity,
                                      String notes) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireSelection(date, "date");
        InputValidator.requireSelection(start, "start time");
        InputValidator.requireSelection(end, "end time");
        if (date.isBefore(LocalDate.now())) {
            throw new ValidationException("The schedule date cannot be in the past.");
        }
        if (!end.isAfter(start)) {
            throw new ValidationException("The end time must be after the start time.");
        }
        requireCapacity(capacity);
        String cleanNotes = InputValidator.optionalText(notes, "Notes", 200);
        if (appointmentDAO.findSlots(date, date, false).stream().anyMatch(s -> s.start().equals(start))) {
            throw new ValidationException("A schedule already starts at " + start + " on " + date + ".");
        }
        int id = db.inTransaction(conn -> appointmentDAO.insertSlot(conn, date, start, end, capacity, cleanNotes,
                actor.getId()));
        AppointmentSlot slot = appointmentDAO.findSlot(id).orElseThrow();
        audit.record(actor, AuditService.SLOT_SAVE, AuditService.SLOT, String.valueOf(id),
                "Schedule opened: " + slot);
        return slot;
    }

    /** Admin: changes capacity, notes or availability. Capacity cannot go below the current bookings. */
    public AppointmentSlot updateSlot(User actor, int slotId, int capacity, String notes, boolean active) {
        AccessGuard.requireAdmin(actor);
        requireCapacity(capacity);
        String cleanNotes = InputValidator.optionalText(notes, "Notes", 200);
        AppointmentSlot before = db.inTransaction(conn -> {
            AppointmentSlot slot = appointmentDAO.lockSlot(conn, slotId);
            if (slot == null) {
                throw new ValidationException("Schedule not found.");
            }
            if (capacity < slot.booked()) {
                throw new ValidationException("Capacity cannot be lower than the " + slot.booked()
                        + " booking(s) already made for this schedule.");
            }
            appointmentDAO.updateSlot(conn, slotId, capacity, cleanNotes, active);
            return slot;
        });
        audit.recordChange(actor, AuditService.SLOT_SAVE, AuditService.SLOT, String.valueOf(slotId),
                before.capacity() + (before.active() ? " (open)" : " (closed)"), capacity + (active ? " (open)" : " (closed)"),
                "Schedule " + before.date() + " " + before.timeRange() + " updated");
        return appointmentDAO.findSlot(slotId).orElseThrow();
    }

    /** Admin: every schedule in a date range (past and future, open and closed). */
    public List<AppointmentSlot> listSlots(User actor, LocalDate from, LocalDate to) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        return appointmentDAO.findSlots(from, to, false);
    }

    /** Schedules a resident can book: open, in the future, with a free place. */
    public List<AppointmentSlot> listAvailableSlots(User actor) {
        AccessGuard.requireLoggedIn(actor);
        return appointmentDAO.findSlots(LocalDate.now(), null, true).stream()
                .filter(s -> !s.isPast() && s.available() > 0).toList();
    }

    private static void requireCapacity(int capacity) {
        if (capacity < 1 || capacity > 500) {
            throw new ValidationException("Capacity must be between 1 and 500.");
        }
    }

    // ------------------------------------------------------------------
    // Booking (Resident)
    // ------------------------------------------------------------------

    /** Resident: books a schedule. The appointment starts as Pending until the Admin approves it. */
    public Appointment book(User actor, int slotId, String purpose, String notes) {
        AccessGuard.requireResident(actor);
        int residentId = residentService.getOwnCompletedResidentId(actor);
        String cleanPurpose = InputValidator.requireText(purpose, "Purpose", 60);
        if (!PURPOSES.contains(cleanPurpose)) {
            throw new ValidationException("Please choose a purpose from the list.");
        }
        String cleanNotes = InputValidator.optionalText(notes, "Notes", 300);
        if ("Others".equals(cleanPurpose) && cleanNotes == null) {
            throw new ValidationException("Please describe the purpose of your appointment in the notes.");
        }
        int id = db.inTransaction(conn -> {
            AppointmentSlot slot = requireBookable(conn, slotId, residentId);
            return appointmentDAO.insert(conn, residentId, slot.id(), cleanPurpose, cleanNotes);
        });
        Appointment saved = requireAppointment(id);
        audit.recordChange(actor, AuditService.APPOINTMENT_CREATE, AuditService.APPOINTMENT, saved.code(), null,
                saved.status(), "Appointment requested for " + saved.date() + " " + saved.start() + ": " + cleanPurpose);
        notifications.notifyResident(residentId, "Appointment requested",
                "Your appointment " + saved.code() + " on " + saved.date() + " at " + saved.start()
                        + " is Pending approval.", AuditService.APPOINTMENT, saved.code());
        notifications.notifyAdmins("New appointment request " + saved.code(),
                cleanPurpose + " on " + saved.date() + " " + saved.start(), AuditService.APPOINTMENT, saved.code());
        return saved;
    }

    /** Checks (with the schedule row locked) that a resident may take a place in the schedule. */
    private AppointmentSlot requireBookable(java.sql.Connection conn, int slotId, int residentId)
            throws java.sql.SQLException {
        AppointmentSlot slot = appointmentDAO.lockSlot(conn, slotId);
        if (slot == null || !slot.active()) {
            throw new ValidationException("This schedule is no longer available.");
        }
        if (slot.isPast()) {
            throw new ValidationException("This schedule has already passed.");
        }
        if (appointmentDAO.countActiveBookings(conn, slotId, residentId) > 0) {
            throw new ValidationException("You already have an appointment in this schedule.");
        }
        if (slot.booked() >= slot.capacity()) {
            throw new ValidationException("This schedule is fully booked. Please choose another one.");
        }
        return slot;
    }

    /** Resident: cancels their own Pending or Approved appointment before it starts. */
    public Appointment cancelOwn(User actor, int appointmentId, String reason) {
        AccessGuard.requireResident(actor);
        Appointment a = requireAppointment(appointmentId);
        if (a.residentId() != residentService.getOwnResidentId(actor)) {
            throw new com.barangayconnect.exception.AuthorizationException("You can only cancel your own appointments.");
        }
        if (!a.status().canChangeTo(AppointmentStatus.CANCELLED) || !a.isUpcoming()) {
            throw new ValidationException("Only upcoming Pending or Approved appointments can be cancelled.");
        }
        String cleanReason = InputValidator.optionalText(reason, "Reason", 300);
        appointmentDAO.updateStatus(appointmentId, AppointmentStatus.CANCELLED,
                "Cancelled by the resident" + (cleanReason == null ? "" : ": " + cleanReason));
        audit.recordChange(actor, AuditService.APPOINTMENT_STATUS, AuditService.APPOINTMENT, a.code(), a.status(),
                AppointmentStatus.CANCELLED, "Cancelled by the resident");
        notifications.notifyAdmins("Appointment " + a.code() + " cancelled",
                "The resident cancelled the appointment on " + a.date() + " " + a.start() + ".",
                AuditService.APPOINTMENT, a.code());
        return requireAppointment(appointmentId);
    }

    public List<Appointment> listMine(User actor, AppointmentStatus status, String text) {
        int residentId = residentService.getOwnResidentId(actor);
        return appointmentDAO.find(residentId, status, text, null, null);
    }

    // ------------------------------------------------------------------
    // Processing (Admin)
    // ------------------------------------------------------------------

    public List<Appointment> listAll(User actor, AppointmentStatus status, String text, LocalDate from, LocalDate to) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        return appointmentDAO.find(null, status, text, from, to);
    }

    /** Admin: Pending and Approved appointments from today on (dashboard and daily view). */
    public List<Appointment> listUpcoming(User actor) {
        AccessGuard.requireAdmin(actor);
        return appointmentDAO.find(null, null, null, LocalDate.now(), null).stream()
                .filter(Appointment::isUpcoming)
                .sorted(java.util.Comparator.comparing(Appointment::date).thenComparing(Appointment::start))
                .toList();
    }

    /** Admin dashboard preview; limits upcoming appointments before materializing the list. */
    public List<Appointment> listUpcoming(User actor, int limit) {
        AccessGuard.requireAdmin(actor);
        int boundedLimit = Math.max(1, Math.min(limit, 20));
        return appointmentDAO.findUpcoming(boundedLimit);
    }

    /**
     * Admin: approves, rejects, cancels, or marks Completed / No Show. A reason is required to
     * reject or cancel. Completed and No Show can only be recorded once the appointment time has come.
     */
    public Appointment updateStatus(User actor, int appointmentId, AppointmentStatus newStatus, String remarks) {
        AccessGuard.requireAdmin(actor);
        Appointment a = requireAppointment(appointmentId);
        InputValidator.requireSelection(newStatus, "status");
        if (!a.status().canChangeTo(newStatus)) {
            throw new ValidationException("An appointment cannot be changed from " + a.status() + " to "
                    + newStatus + ".");
        }
        String cleanRemarks = InputValidator.optionalText(remarks, "Remarks", 500);
        if ((newStatus == AppointmentStatus.REJECTED || newStatus == AppointmentStatus.CANCELLED)
                && cleanRemarks == null) {
            throw new ValidationException("Please enter the reason.");
        }
        if ((newStatus == AppointmentStatus.COMPLETED || newStatus == AppointmentStatus.NO_SHOW)
                && LocalDateTime.of(a.date(), a.start()).isAfter(LocalDateTime.now())) {
            throw new ValidationException("Completed or No Show can only be recorded after the appointment time.");
        }
        appointmentDAO.updateStatus(appointmentId, newStatus, cleanRemarks != null ? cleanRemarks : a.adminRemarks());
        audit.recordChange(actor, AuditService.APPOINTMENT_STATUS, AuditService.APPOINTMENT, a.code(), a.status(),
                newStatus, a.status() + " -> " + newStatus + (cleanRemarks == null ? "" : ": " + cleanRemarks));
        notifications.notifyResident(a.residentId(), "Appointment " + newStatus,
                "Your appointment " + a.code() + " on " + a.date() + " at " + a.start() + " is now " + newStatus + "."
                        + (cleanRemarks == null ? "" : " " + cleanRemarks), AuditService.APPOINTMENT, a.code());
        return requireAppointment(appointmentId);
    }

    /** Admin: moves a Pending or Approved appointment to another schedule with a free place. */
    public Appointment reschedule(User actor, int appointmentId, int newSlotId, String remarks) {
        AccessGuard.requireAdmin(actor);
        Appointment a = requireAppointment(appointmentId);
        if (a.status() != AppointmentStatus.PENDING && a.status() != AppointmentStatus.APPROVED) {
            throw new ValidationException("Only Pending or Approved appointments can be rescheduled.");
        }
        if (a.slotId() == newSlotId) {
            throw new ValidationException("Please choose a different schedule.");
        }
        String cleanRemarks = InputValidator.optionalText(remarks, "Remarks", 500);
        db.inTransaction(conn -> {
            requireBookable(conn, newSlotId, a.residentId());
            appointmentDAO.moveToSlot(conn, appointmentId, newSlotId,
                    cleanRemarks != null ? cleanRemarks : a.adminRemarks());
            return null;
        });
        Appointment moved = requireAppointment(appointmentId);
        String from = a.date() + " " + a.start();
        String to = moved.date() + " " + moved.start();
        audit.recordChange(actor, AuditService.APPOINTMENT_RESCHEDULE, AuditService.APPOINTMENT, a.code(), from, to,
                "Rescheduled" + (cleanRemarks == null ? "" : ": " + cleanRemarks));
        notifications.notifyResident(a.residentId(), "Appointment rescheduled",
                "Your appointment " + a.code() + " was moved from " + from + " to " + to + "."
                        + (cleanRemarks == null ? "" : " " + cleanRemarks), AuditService.APPOINTMENT, a.code());
        return moved;
    }

    // ------------------------------------------------------------------

    public Appointment getById(User actor, int appointmentId) {
        Appointment a = requireAppointment(appointmentId);
        AccessGuard.requireLoggedIn(actor);
        if (actor.isResident() && a.residentId() != residentService.getOwnResidentId(actor)) {
            throw new com.barangayconnect.exception.AuthorizationException("You can only view your own appointments.");
        }
        return a;
    }

    public List<AuditLog> getHistory(User actor, int appointmentId) {
        Appointment a = getById(actor, appointmentId);
        return audit.getHistory(AuditService.APPOINTMENT, a.code());
    }

    private Appointment requireAppointment(int id) {
        return appointmentDAO.findById(id).orElseThrow(() -> new ValidationException("Appointment not found."));
    }
}
