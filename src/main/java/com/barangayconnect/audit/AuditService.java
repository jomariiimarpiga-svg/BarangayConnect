package com.barangayconnect.audit;

import com.barangayconnect.dao.AuditLogDAO;
import com.barangayconnect.exception.DataAccessException;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Records important activities in the audit trail and lets Admins review them.
 *
 * <p>Action names and entity types are constants so that the same spelling is
 * used everywhere (this also makes the audit trail easy to filter).</p>
 */
public class AuditService {

    private static final Logger LOGGER = Logger.getLogger(AuditService.class.getName());

    // Action names
    public static final String LOGIN = "LOGIN";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String LOGOUT = "LOGOUT";
    public static final String REGISTER = "REGISTER";
    public static final String PASSWORD_CHANGE = "PASSWORD_CHANGE";
    public static final String ACCOUNT_UPDATE = "ACCOUNT_UPDATE";
    public static final String RESIDENT_CREATE = "RESIDENT_CREATE";
    public static final String RESIDENT_UPDATE = "RESIDENT_UPDATE";
    public static final String RESIDENT_DEACTIVATE = "RESIDENT_DEACTIVATE";
    public static final String RESIDENT_ACTIVATE = "RESIDENT_ACTIVATE";
    public static final String RESIDENT_DELETE = "RESIDENT_DELETE";
    public static final String COMPLAINT_CREATE = "COMPLAINT_CREATE";
    public static final String COMPLAINT_STATUS = "COMPLAINT_STATUS";
    public static final String COMPLAINT_PRIORITY = "COMPLAINT_PRIORITY";
    public static final String REQUEST_CREATE = "REQUEST_CREATE";
    public static final String REQUEST_ACCEPT = "REQUEST_ACCEPT";
    public static final String REQUEST_STATUS = "REQUEST_STATUS";
    public static final String REPORT_GENERATE = "REPORT_GENERATE";
    public static final String PROFILE_UPDATE = "PROFILE_UPDATE";
    public static final String PROFILE_PHOTO = "PROFILE_PHOTO";
    public static final String ACCOUNT_STATUS = "ACCOUNT_STATUS";
    public static final String PASSWORD_RESET = "PASSWORD_RESET";
    public static final String SETTINGS_UPDATE = "SETTINGS_UPDATE";
    public static final String COMPLAINT_ASSIGN = "COMPLAINT_ASSIGN";
    public static final String CONFIDENTIAL_VIEW = "CONFIDENTIAL_VIEW";
    public static final String SERVICE_TYPE_SAVE = "SERVICE_TYPE_SAVE";
    public static final String SLOT_SAVE = "SLOT_SAVE";
    public static final String APPOINTMENT_CREATE = "APPOINTMENT_CREATE";
    public static final String APPOINTMENT_STATUS = "APPOINTMENT_STATUS";
    public static final String APPOINTMENT_RESCHEDULE = "APPOINTMENT_RESCHEDULE";
    public static final String EMERGENCY_CREATE = "EMERGENCY_CREATE";
    public static final String EMERGENCY_STATUS = "EMERGENCY_STATUS";
    public static final String ANNOUNCEMENT_SAVE = "ANNOUNCEMENT_SAVE";
    public static final String ANNOUNCEMENT_STATUS = "ANNOUNCEMENT_STATUS";
    public static final String ANNOUNCEMENT_DELETE = "ANNOUNCEMENT_DELETE";
    public static final String EVENT_SAVE = "EVENT_SAVE";
    public static final String EVENT_STATUS = "EVENT_STATUS";
    public static final String LOST_FOUND_CREATE = "LOST_FOUND_CREATE";
    public static final String LOST_FOUND_STATUS = "LOST_FOUND_STATUS";
    public static final String FEEDBACK_CREATE = "FEEDBACK_CREATE";
    public static final String FEEDBACK_UPDATE = "FEEDBACK_UPDATE";
    public static final String NOTIFICATION_SEND = "NOTIFICATION_SEND";
    public static final String FILE_UPLOAD = "FILE_UPLOAD";

    // Entity types
    public static final String USER = "USER";
    public static final String RESIDENT = "RESIDENT";
    public static final String COMPLAINT = "COMPLAINT";
    public static final String REQUEST = "REQUEST";
    public static final String REPORT = "REPORT";
    public static final String SERVICE_TYPE = "SERVICE_TYPE";
    public static final String SLOT = "SLOT";
    public static final String APPOINTMENT = "APPOINTMENT";
    public static final String EMERGENCY = "EMERGENCY";
    public static final String ANNOUNCEMENT = "ANNOUNCEMENT";
    public static final String EVENT = "EVENT";
    public static final String LOST_FOUND = "LOST_FOUND";
    public static final String FEEDBACK = "FEEDBACK";
    public static final String NOTIFICATION = "NOTIFICATION";

    private final AuditLogDAO auditLogDAO;

    public AuditService(AuditLogDAO auditLogDAO) {
        this.auditLogDAO = auditLogDAO;
    }

    /**
     * Writes one audit entry.
     *
     * <p>A failure to write the log is logged but not re-thrown: the user's real
     * action (for example saving a complaint) already succeeded and should not be
     * reported as failed just because the audit insert had a problem.</p>
     *
     * @param actor      the user who performed the action (may be null for failed logins)
     * @param username   the username to record (used when {@code actor} is null)
     * @param action     one of the action constants
     * @param entityType one of the entity constants, or null
     * @param entityRef  the record reference such as "CMP-000012", or null
     * @param details    short human-readable description
     */
    public void record(User actor, String username, String action,
                       String entityType, String entityRef, String details) {
        Integer userId = actor == null ? null : actor.getId();
        String name = actor == null ? username : actor.getUsername();
        try {
            auditLogDAO.insert(new AuditLog(userId, truncate(name, 30), action,
                    entityType, entityRef, truncate(details, 500)));
        } catch (DataAccessException e) {
            LOGGER.log(Level.WARNING, "Audit entry could not be saved: " + action, e);
        }
    }

    /**
     * Writes an audit entry that also records the previous and the new value
     * (for example a status change "Pending" -> "Under Review").
     */
    public void recordChange(User actor, String action, String entityType, String entityRef,
                             Object oldValue, Object newValue, String details) {
        try {
            AuditLog log = new AuditLog(actor == null ? null : actor.getId(),
                    truncate(actor == null ? "system" : actor.getUsername(), 30), action, entityType, entityRef,
                    truncate(details, 500));
            log.setOldValue(oldValue == null ? null : oldValue.toString());
            log.setNewValue(newValue == null ? null : newValue.toString());
            auditLogDAO.insert(log);
        } catch (DataAccessException e) {
            LOGGER.log(Level.WARNING, "Audit entry could not be saved: " + action, e);
        }
    }

    /** Convenience overload for the common case where the actor is known. */
    public void record(User actor, String action, String entityType, String entityRef, String details) {
        record(actor, null, action, entityType, entityRef, details);
    }

    /** Admin only: newest activities for the dashboard. */
    public List<AuditLog> getRecent(User actor, int limit) {
        AccessGuard.requireAdmin(actor);
        return auditLogDAO.findRecent(limit);
    }

    /** Admin only: searches the full audit trail. */
    public List<AuditLog> search(User actor, String text, LocalDate from, LocalDate to, int limit) {
        AccessGuard.requireAdmin(actor);
        return auditLogDAO.search(text, from, to, limit);
    }

    /**
     * History of one record. Access checks are done by the calling service,
     * which knows who owns the record.
     */
    public List<AuditLog> getHistory(String entityType, String entityRef) {
        return auditLogDAO.findByEntity(entityType, entityRef);
    }

    private static String truncate(String text, int max) {
        if (text == null || text.length() <= max) {
            return text;
        }
        return text.substring(0, max);
    }
}
