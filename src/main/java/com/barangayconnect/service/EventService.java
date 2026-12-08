package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.EventDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.CommunityEvent;
import com.barangayconnect.model.EventStatus;
import com.barangayconnect.model.PendingFile;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Events and activities: the Admin creates (as draft), edits, publishes and cancels events.
 * Residents see published and cancelled events; publishing, rescheduling and cancelling a
 * published event notify residents.
 */
public class EventService {

    private final ConnectionProvider db;
    private final EventDAO eventDAO;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AttachmentService attachments;

    public EventService(ConnectionProvider db, EventDAO eventDAO, AuditService audit,
                        NotificationService notifications, AttachmentService attachments) {
        this.db = db;
        this.eventDAO = eventDAO;
        this.audit = audit;
        this.notifications = notifications;
        this.attachments = attachments;
        attachments.registerResidentAccess(AttachmentService.EVENT, (user, id) ->
                eventDAO.findById(id).map(e -> e.status() != EventStatus.DRAFT).orElse(false));
    }

    /** Resident view: upcoming (true) or past (false) events, never drafts. */
    public List<CommunityEvent> listForResidents(User actor, boolean upcoming, String text) {
        AccessGuard.requireLoggedIn(actor);
        return eventDAO.find(true, null, upcoming, text);
    }

    /** Admin view. {@code upcoming} null lists all dates. */
    public List<CommunityEvent> listAll(User actor, EventStatus status, Boolean upcoming, String text) {
        AccessGuard.requireAdmin(actor);
        return eventDAO.find(false, status, upcoming, text);
    }

    /** Admin: creates (id 0, as draft) or edits an event; image optional. */
    public CommunityEvent save(User actor, int id, String title, String description, LocalDate date, LocalTime start,
                               LocalTime end, String location, List<PendingFile> images) {
        AccessGuard.requireAdmin(actor);
        String cleanTitle = InputValidator.requireText(title, "Title", 150);
        String cleanDescription = InputValidator.requireText(description, "Description", 5000);
        InputValidator.requireSelection(date, "event date");
        InputValidator.requireSelection(start, "start time");
        if (end != null && !end.isAfter(start)) {
            throw new ValidationException("The end time must be after the start time.");
        }
        String cleanLocation = InputValidator.requireText(location, "Location", 150);
        attachments.validate(images, true);
        CommunityEvent before = id == 0 ? null : requireEvent(id);
        if (before == null && date.isBefore(LocalDate.now())) {
            throw new ValidationException("A new event cannot be in the past.");
        }
        if (before != null && before.status() == EventStatus.CANCELLED) {
            throw new ValidationException("A cancelled event cannot be edited.");
        }
        int savedId;
        if (before == null) {
            savedId = db.inTransaction(conn -> {
                int newId = eventDAO.insert(conn, cleanTitle, cleanDescription, date, start, end, cleanLocation,
                        actor.getId());
                attachments.saveAll(conn, AttachmentService.EVENT, newId, images, actor);
                return newId;
            });
        } else {
            eventDAO.update(id, cleanTitle, cleanDescription, date, start, end, cleanLocation);
            db.inTransaction(conn -> {
                attachments.saveAll(conn, AttachmentService.EVENT, id, images, actor);
                return null;
            });
            savedId = id;
        }
        CommunityEvent saved = requireEvent(savedId);
        boolean moved = before != null && (!before.date().equals(date) || !before.start().equals(start)
                || !before.location().equals(cleanLocation));
        audit.recordChange(actor, AuditService.EVENT_SAVE, AuditService.EVENT, String.valueOf(savedId),
                before == null ? null : before.date() + " " + before.start() + ", " + before.location(),
                date + " " + start + ", " + cleanLocation, (before == null ? "Event created: " : "Event updated: ")
                        + cleanTitle);
        if (moved && before.status() == EventStatus.PUBLISHED) {
            notifications.notifyAllResidents("Event updated: " + cleanTitle,
                    "New schedule: " + date + " at " + start + ", " + cleanLocation + ".", AuditService.EVENT,
                    String.valueOf(savedId), null);
        }
        return saved;
    }

    /** Admin: publishes a draft or cancels an event. Residents are notified. */
    public CommunityEvent changeStatus(User actor, int id, EventStatus newStatus, String reason) {
        AccessGuard.requireAdmin(actor);
        CommunityEvent e = requireEvent(id);
        InputValidator.requireSelection(newStatus, "status");
        boolean allowed = (e.status() == EventStatus.DRAFT && newStatus == EventStatus.PUBLISHED)
                || (e.status() != EventStatus.CANCELLED && newStatus == EventStatus.CANCELLED);
        if (!allowed) {
            throw new ValidationException("An event cannot be changed from " + e.status() + " to " + newStatus + ".");
        }
        String cleanReason = InputValidator.optionalText(reason, "Reason", 300);
        if (newStatus == EventStatus.CANCELLED && cleanReason == null) {
            throw new ValidationException("Please enter the reason for cancelling.");
        }
        eventDAO.updateStatus(id, newStatus);
        audit.recordChange(actor, AuditService.EVENT_STATUS, AuditService.EVENT, String.valueOf(id), e.status(),
                newStatus, newStatus + ": " + e.title() + (cleanReason == null ? "" : " (" + cleanReason + ")"));
        if (newStatus == EventStatus.PUBLISHED) {
            notifications.notifyAllResidents("New event: " + e.title(),
                    e.date() + " at " + e.start() + ", " + e.location() + ".", AuditService.EVENT, String.valueOf(id),
                    null);
        } else if (e.status() == EventStatus.PUBLISHED) {
            notifications.notifyAllResidents("Event cancelled: " + e.title(),
                    "The event on " + e.date() + " was cancelled. " + cleanReason, AuditService.EVENT,
                    String.valueOf(id), null);
        }
        return requireEvent(id);
    }

    public CommunityEvent getById(User actor, int id) {
        AccessGuard.requireLoggedIn(actor);
        CommunityEvent e = requireEvent(id);
        if (!actor.isAdmin() && e.status() == EventStatus.DRAFT) {
            throw new ValidationException("This event is not available.");
        }
        return e;
    }

    public List<Attachment> getImages(User actor, int id) {
        getById(actor, id);
        return attachments.listFor(actor, AttachmentService.EVENT, id);
    }

    private CommunityEvent requireEvent(int id) {
        return eventDAO.findById(id).orElseThrow(() -> new ValidationException("Event not found."));
    }
}
