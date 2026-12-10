package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.EmergencyReportDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.EmergencyStatus;
import com.barangayconnect.model.PendingFile;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Emergency reports. Kept separate from complaints: they start as New, every Admin is
 * notified immediately, and the Admin records response notes and resolution details.
 * The application is not a substitute for calling emergency services (shown on the form).
 */
public class EmergencyReportService {

    public static final List<String> CATEGORIES = List.of(
            "Fire", "Medical Emergency", "Flood", "Accident", "Crime in Progress", "Violence or Threat",
            "Missing Person", "Fallen Tree or Power Line", "Gas Leak", "Other Emergency");

    /** Shown on the Emergency Report screen. */
    public static final String WARNING = "This form does not replace emergency hotlines. If lives are in danger, "
            + "call 911 (national emergency hotline) or go to the nearest barangay tanod outpost first.";

    private final ConnectionProvider db;
    private final EmergencyReportDAO reportDAO;
    private final ResidentService residentService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AttachmentService attachments;

    public EmergencyReportService(ConnectionProvider db, EmergencyReportDAO reportDAO, ResidentService residentService,
                                  AuditService audit, NotificationService notifications, AttachmentService attachments) {
        this.db = db;
        this.reportDAO = reportDAO;
        this.residentService = residentService;
        this.audit = audit;
        this.notifications = notifications;
        this.attachments = attachments;
        attachments.registerResidentAccess(AttachmentService.EMERGENCY, (user, id) ->
                reportDAO.findById(id).map(r -> isOwner(user, r.residentId())).orElse(false));
    }

    /** Resident: reports an emergency. */
    public EmergencyReport submit(User actor, String category, String description, String location,
                                  LocalDateTime incidentAt, String contactNumber, List<PendingFile> evidence) {
        AccessGuard.requireResident(actor);
        int residentId = residentService.getOwnCompletedResidentId(actor);
        String cleanCategory = InputValidator.requireText(category, "Emergency category", 40);
        if (!CATEGORIES.contains(cleanCategory)) {
            throw new ValidationException("Please choose an emergency category.");
        }
        String cleanDescription = InputValidator.requireText(description, "Description", 2000);
        String cleanLocation = InputValidator.requireText(location, "Location", 150);
        InputValidator.requireSelection(incidentAt, "date and time");
        if (incidentAt.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new ValidationException("The date and time of the incident cannot be in the future.");
        }
        String contact = InputValidator.optionalMobile(contactNumber);
        if (contact == null) {
            throw new ValidationException("A contact number (09XXXXXXXXX) is required so responders can reach you.");
        }
        attachments.validate(evidence, false);
        int id = db.inTransaction(conn -> {
            int newId = reportDAO.insert(conn, residentId, cleanCategory, cleanDescription, cleanLocation,
                    incidentAt.withSecond(0).withNano(0), contact);
            attachments.saveAll(conn, AttachmentService.EMERGENCY, newId, evidence, actor);
            return newId;
        });
        EmergencyReport saved = requireReport(id);
        audit.recordChange(actor, AuditService.EMERGENCY_CREATE, AuditService.EMERGENCY, saved.code(), null,
                saved.status(), "Emergency reported: " + cleanCategory + " at " + cleanLocation);
        notifications.notifyAdmins("EMERGENCY " + saved.code() + ": " + cleanCategory,
                cleanLocation + " - contact " + contact, AuditService.EMERGENCY, saved.code());
        notifications.notifyResident(residentId, "Emergency report received",
                "Your report " + saved.code() + " was sent to the barangay office.", AuditService.EMERGENCY,
                saved.code());
        return saved;
    }

    public List<EmergencyReport> listMine(User actor, EmergencyStatus status, String text) {
        return reportDAO.find(residentService.getOwnResidentId(actor), status, text, null, null);
    }

    public List<EmergencyReport> listAll(User actor, EmergencyStatus status, String text, LocalDate from, LocalDate to) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        return reportDAO.find(null, status, text, from, to);
    }

    /** Admin dashboard preview; fetches only the newest bounded set of reports. */
    public List<EmergencyReport> listRecent(User actor, int limit) {
        AccessGuard.requireAdmin(actor);
        int boundedLimit = Math.max(1, Math.min(limit, 20));
        return reportDAO.findRecent(boundedLimit);
    }

    /**
     * Admin: moves the report forward and records response notes and, when resolving,
     * the resolution details (required for Resolved).
     */
    public EmergencyReport updateStatus(User actor, int reportId, EmergencyStatus newStatus, String responseNotes,
                                        String resolutionDetails) {
        AccessGuard.requireAdmin(actor);
        EmergencyReport r = requireReport(reportId);
        InputValidator.requireSelection(newStatus, "status");
        if (!r.status().canChangeTo(newStatus)) {
            throw new ValidationException("An emergency report cannot be changed from " + r.status() + " to "
                    + newStatus + ".");
        }
        String notes = InputValidator.optionalText(responseNotes, "Response notes", 2000);
        String resolution = InputValidator.optionalText(resolutionDetails, "Resolution details", 2000);
        if (newStatus == EmergencyStatus.RESOLVED && resolution == null) {
            throw new ValidationException("Please record the resolution details.");
        }
        if (newStatus == EmergencyStatus.CLOSED && r.status() == EmergencyStatus.NEW && notes == null) {
            throw new ValidationException("Please explain in the response notes why the report is closed.");
        }
        reportDAO.updateStatus(reportId, newStatus, notes != null ? notes : r.responseNotes(),
                resolution != null ? resolution : r.resolutionDetails(),
                newStatus == EmergencyStatus.CLOSED || newStatus == EmergencyStatus.RESOLVED
                        ? LocalDateTime.now().withNano(0) : null);
        audit.recordChange(actor, AuditService.EMERGENCY_STATUS, AuditService.EMERGENCY, r.code(), r.status(),
                newStatus, r.status() + " -> " + newStatus + (notes == null ? "" : ": " + notes));
        notifications.notifyResident(r.residentId(), "Emergency report " + newStatus,
                "Your emergency report " + r.code() + " is now " + newStatus + "."
                        + (notes == null ? "" : " " + notes), AuditService.EMERGENCY, r.code());
        return requireReport(reportId);
    }

    public EmergencyReport getById(User actor, int reportId) {
        EmergencyReport r = requireReport(reportId);
        AccessGuard.requireLoggedIn(actor);
        if (actor.isResident() && !isOwner(actor, r.residentId())) {
            throw new AuthorizationException("You can only view your own emergency reports.");
        }
        return r;
    }

    public List<AuditLog> getHistory(User actor, int reportId) {
        return audit.getHistory(AuditService.EMERGENCY, getById(actor, reportId).code());
    }

    public List<Attachment> getEvidence(User actor, int reportId) {
        getById(actor, reportId);
        return attachments.listFor(actor, AttachmentService.EMERGENCY, reportId);
    }

    private boolean isOwner(User user, int residentId) {
        Integer userId = residentService.requireResident(residentId).getUserId();
        return userId != null && userId == user.getId();
    }

    private EmergencyReport requireReport(int id) {
        return reportDAO.findById(id).orElseThrow(() -> new ValidationException("Emergency report not found."));
    }
}
