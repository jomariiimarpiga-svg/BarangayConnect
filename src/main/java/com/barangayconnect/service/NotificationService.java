package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.NotificationDAO;
import com.barangayconnect.dao.ResidentDAO;
import com.barangayconnect.exception.DataAccessException;
import com.barangayconnect.model.Notification;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Notifications stored in the database for one recipient account.
 *
 * <p>Module services call the {@code notify...} methods after an action has been saved.
 * A failure to create a notification is logged but does not undo the action itself
 * (the complaint status change already happened and is in the audit trail).</p>
 */
public class NotificationService {

    private static final Logger LOGGER = Logger.getLogger(NotificationService.class.getName());

    private final NotificationDAO notificationDAO;
    private final ResidentDAO residentDAO;
    private final AuditService audit;

    public NotificationService(NotificationDAO notificationDAO, ResidentDAO residentDAO, AuditService audit) {
        this.notificationDAO = notificationDAO;
        this.residentDAO = residentDAO;
        this.audit = audit;
    }

    // ------------------------------------------------------------------
    // Sending (used by other services)
    // ------------------------------------------------------------------

    /** Notifies the account linked to a resident record (walk-in residents without an account are skipped). */
    void notifyResident(int residentId, String title, String message, String module, String recordRef) {
        try {
            Integer userId = residentDAO.findUserId(residentId);
            if (userId != null) {
                notificationDAO.insert(userId, title, message, module, recordRef, LocalDateTime.now().withNano(0));
            }
        } catch (DataAccessException e) {
            LOGGER.log(Level.WARNING, "Notification could not be created: " + title, e);
        }
    }

    /** Notifies every active Admin account (for example about a new emergency report). */
    void notifyAdmins(String title, String message, String module, String recordRef) {
        try {
            notificationDAO.insertForRole("ADMIN", false, title, message, module, recordRef,
                    LocalDateTime.now().withNano(0));
        } catch (DataAccessException e) {
            LOGGER.log(Level.WARNING, "Admin notification could not be created: " + title, e);
        }
    }

    /**
     * Notifies all active residents who keep "Notify me about announcements and events" on.
     *
     * @param showFrom when the notification becomes visible (for an announcement scheduled later)
     */
    int notifyAllResidents(String title, String message, String module, String recordRef, LocalDateTime showFrom) {
        try {
            return notificationDAO.insertForRole("RESIDENT", true, title, message, module, recordRef,
                    showFrom == null ? LocalDateTime.now().withNano(0) : showFrom.withNano(0));
        } catch (DataAccessException e) {
            LOGGER.log(Level.WARNING, "Resident notifications could not be created: " + title, e);
            return 0;
        }
    }

    // ------------------------------------------------------------------
    // Admin distribution and monitoring
    // ------------------------------------------------------------------

    /** Admin: sends a message to every active resident account. Returns the number of recipients. */
    public int broadcast(User actor, String title, String message) {
        AccessGuard.requireAdmin(actor);
        String cleanTitle = InputValidator.requireText(title, "Title", 150);
        String cleanMessage = InputValidator.requireText(message, "Message", 500);
        int count = notificationDAO.insertForRole("RESIDENT", false, cleanTitle, cleanMessage, "MESSAGE", null,
                LocalDateTime.now().withNano(0));
        audit.record(actor, AuditService.NOTIFICATION_SEND, AuditService.NOTIFICATION, null,
                "Message to all residents (" + count + "): " + cleanTitle);
        return count;
    }

    /** Admin: sends a message to one resident account. */
    public void sendToResident(User actor, int residentId, String title, String message) {
        AccessGuard.requireAdmin(actor);
        String cleanTitle = InputValidator.requireText(title, "Title", 150);
        String cleanMessage = InputValidator.requireText(message, "Message", 500);
        Resident resident = residentDAO.findById(residentId)
                .orElseThrow(() -> new com.barangayconnect.exception.ValidationException("Resident not found."));
        if (resident.getUserId() == null) {
            throw new com.barangayconnect.exception.ValidationException(
                    resident.getResidentCode() + " has no login account, so they cannot receive notifications.");
        }
        notificationDAO.insert(resident.getUserId(), cleanTitle, cleanMessage, "MESSAGE", null,
                LocalDateTime.now().withNano(0));
        audit.record(actor, AuditService.NOTIFICATION_SEND, AuditService.RESIDENT, resident.getResidentCode(),
                "Message sent: " + cleanTitle);
    }

    /** Admin: every notification the system has sent (monitoring). */
    public List<Notification> listAllSent(User actor, String text, LocalDate from, LocalDate to) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        return notificationDAO.findAll(text, from, to, 1000);
    }

    // ------------------------------------------------------------------
    // Own inbox (both roles)
    // ------------------------------------------------------------------

    public List<Notification> listMine(User actor, boolean unreadOnly, String text) {
        AccessGuard.requireLoggedIn(actor);
        return notificationDAO.findForUser(actor.getId(), unreadOnly, text);
    }

    public int countUnread(User actor) {
        AccessGuard.requireLoggedIn(actor);
        return notificationDAO.countUnread(actor.getId());
    }

    /** Marks one of the user's own notifications as read (another user's notification is never changed). */
    public boolean markRead(User actor, long notificationId) {
        AccessGuard.requireLoggedIn(actor);
        return notificationDAO.markRead(notificationId, actor.getId());
    }

    public int markAllRead(User actor) {
        AccessGuard.requireLoggedIn(actor);
        return notificationDAO.markAllRead(actor.getId());
    }

    /** The user's own notifications about one record (for transaction details). */
    public List<Notification> listForRecord(User actor, String module, String recordRef) {
        AccessGuard.requireLoggedIn(actor);
        return notificationDAO.findForRecord(actor.getId(), module, recordRef);
    }
}
