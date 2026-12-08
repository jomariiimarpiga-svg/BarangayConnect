package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.FeedbackDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Feedback;
import com.barangayconnect.model.FeedbackStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.util.List;

/**
 * Feedback and suggestions. Residents submit and follow their own submissions (never anyone
 * else's). The Admin categorises, records internal notes (never shown to residents) and
 * updates the handling status.
 */
public class FeedbackService {

    /** Categories the Admin can file a submission under. */
    public static final List<String> CATEGORIES = List.of(
            "Barangay Services", "Facilities", "Staff and Officials", "Peace and Order", "Health",
            "Environment", "Programs and Events", "This Application", "Other");

    private final ConnectionProvider db;
    private final FeedbackDAO feedbackDAO;
    private final ResidentService residentService;
    private final AuditService audit;
    private final NotificationService notifications;

    public FeedbackService(ConnectionProvider db, FeedbackDAO feedbackDAO, ResidentService residentService,
                           AuditService audit, NotificationService notifications) {
        this.db = db;
        this.feedbackDAO = feedbackDAO;
        this.residentService = residentService;
        this.audit = audit;
        this.notifications = notifications;
    }

    /** Resident: submits feedback. A rating (1-5) is required only for a service experience. */
    public Feedback submit(User actor, Feedback.Type type, String subject, String message, Integer rating) {
        AccessGuard.requireResident(actor);
        int residentId = residentService.getOwnCompletedResidentId(actor);
        InputValidator.requireSelection(type, "type");
        String cleanSubject = InputValidator.requireText(subject, "Subject", 120);
        String cleanMessage = InputValidator.requireText(message, "Message", 3000);
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new ValidationException("Rating must be from 1 to 5.");
        }
        if (type == Feedback.Type.SERVICE_EXPERIENCE && rating == null) {
            throw new ValidationException("Please rate your service experience (1 to 5).");
        }
        int id = db.inTransaction(conn -> feedbackDAO.insert(conn, residentId, type, cleanSubject, cleanMessage, rating));
        Feedback saved = requireFeedback(id);
        audit.recordChange(actor, AuditService.FEEDBACK_CREATE, AuditService.FEEDBACK, saved.code(), null,
                saved.status(), type + " submitted: " + cleanSubject);
        notifications.notifyAdmins("New " + type.toString().toLowerCase() + " " + saved.code(), cleanSubject,
                AuditService.FEEDBACK, saved.code());
        return saved.withoutInternalNotes();
    }

    /** Resident: own submissions, without the Admin's internal notes. */
    public List<Feedback> listMine(User actor, FeedbackStatus status, String text) {
        int residentId = residentService.getOwnResidentId(actor);
        return feedbackDAO.find(residentId, null, status, null, text, null, null).stream()
                .map(Feedback::withoutInternalNotes).toList();
    }

    public List<Feedback> listAll(User actor, Feedback.Type type, FeedbackStatus status, String category, String text,
                                  LocalDate from, LocalDate to) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        return feedbackDAO.find(null, type, status, category, text, from, to);
    }

    /** Admin: sets the category, internal notes and handling status. */
    public Feedback updateHandling(User actor, int id, FeedbackStatus newStatus, String category, String internalNotes) {
        AccessGuard.requireAdmin(actor);
        Feedback f = requireFeedback(id);
        InputValidator.requireSelection(newStatus, "status");
        if (newStatus != f.status() && !f.status().canChangeTo(newStatus)) {
            throw new ValidationException("Feedback cannot be changed from " + f.status() + " to " + newStatus + ".");
        }
        String cleanCategory = InputValidator.optionalText(category, "Category", 40);
        if (cleanCategory != null && !CATEGORIES.contains(cleanCategory)) {
            throw new ValidationException("Please choose a category from the list.");
        }
        String notes = InputValidator.optionalText(internalNotes, "Internal notes", 3000);
        feedbackDAO.updateHandling(id, newStatus, cleanCategory, notes);
        audit.recordChange(actor, AuditService.FEEDBACK_UPDATE, AuditService.FEEDBACK, f.code(), f.status(), newStatus,
                "Handling updated" + (cleanCategory == null ? "" : ", category " + cleanCategory));
        if (newStatus != f.status()) {
            notifications.notifyResident(f.residentId(), "Feedback " + f.code() + " " + newStatus,
                    "Your " + f.type().toString().toLowerCase() + " \"" + f.subject() + "\" is now " + newStatus + ".",
                    AuditService.FEEDBACK, f.code());
        }
        return requireFeedback(id);
    }

    /** One submission; residents only their own, without internal notes. */
    public Feedback getById(User actor, int id) {
        Feedback f = requireFeedback(id);
        AccessGuard.requireLoggedIn(actor);
        if (actor.isResident()) {
            Integer owner = residentService.requireResident(f.residentId()).getUserId();
            if (owner == null || owner != actor.getId()) {
                throw new AuthorizationException("You can only view your own submissions.");
            }
            return f.withoutInternalNotes();
        }
        return f;
    }

    public List<AuditLog> getHistory(User actor, int id) {
        return audit.getHistory(AuditService.FEEDBACK, getById(actor, id).code());
    }

    private Feedback requireFeedback(int id) {
        return feedbackDAO.findById(id).orElseThrow(() -> new ValidationException("Feedback not found."));
    }
}
