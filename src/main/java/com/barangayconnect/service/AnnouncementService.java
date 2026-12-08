package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.AnnouncementDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Announcement;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.PendingFile;
import com.barangayconnect.model.PublicationStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Announcements: the Admin writes drafts, publishes (now or from a chosen date), unpublishes,
 * archives, and may delete drafts. Residents only see published announcements whose
 * publication date has arrived, newest first. Publishing notifies residents.
 */
public class AnnouncementService {

    public static final List<String> CATEGORIES = List.of(
            "General", "Advisory", "Health", "Safety", "Ordinance", "Event", "Program", "Emergency");

    private final ConnectionProvider db;
    private final AnnouncementDAO announcementDAO;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AttachmentService attachments;

    public AnnouncementService(ConnectionProvider db, AnnouncementDAO announcementDAO, AuditService audit,
                               NotificationService notifications, AttachmentService attachments) {
        this.db = db;
        this.announcementDAO = announcementDAO;
        this.audit = audit;
        this.notifications = notifications;
        this.attachments = attachments;
        // Residents may open files of announcements they can see.
        attachments.registerResidentAccess(AttachmentService.ANNOUNCEMENT, (user, id) ->
                announcementDAO.findById(id).map(Announcement::isVisibleToResidents).orElse(false));
    }

    /** Resident view: published announcements, newest first. */
    public List<Announcement> listPublished(User actor, String category, String text, int limit) {
        AccessGuard.requireLoggedIn(actor);
        return announcementDAO.find(true, null, category, text, limit);
    }

    /** Admin view: every announcement, optionally by status. */
    public List<Announcement> listAll(User actor, PublicationStatus status, String text) {
        AccessGuard.requireAdmin(actor);
        return announcementDAO.find(false, status, null, text, 1000);
    }

    /** Admin: creates (id 0) or edits an announcement. New announcements start as drafts. */
    public Announcement save(User actor, int id, String title, String category, String body, boolean important,
                             LocalDateTime publishAt, List<PendingFile> files) {
        AccessGuard.requireAdmin(actor);
        String cleanTitle = InputValidator.requireText(title, "Title", 150);
        String cleanCategory = InputValidator.requireText(category, "Category", 40);
        if (!CATEGORIES.contains(cleanCategory)) {
            throw new ValidationException("Please choose a category.");
        }
        String cleanBody = InputValidator.requireText(body, "Announcement text", 10000);
        attachments.validate(files, false);
        int savedId;
        if (id == 0) {
            savedId = db.inTransaction(conn -> {
                int newId = announcementDAO.insert(conn, cleanTitle, cleanCategory, cleanBody, important, publishAt,
                        actor.getId());
                attachments.saveAll(conn, AttachmentService.ANNOUNCEMENT, newId, files, actor);
                return newId;
            });
        } else {
            Announcement existing = requireAnnouncement(id);
            if (existing.status() == PublicationStatus.ARCHIVED) {
                throw new ValidationException("Archived announcements cannot be edited.");
            }
            if (attachments.listFor(actor, AttachmentService.ANNOUNCEMENT, id).size()
                    + (files == null ? 0 : files.size()) > AttachmentService.MAX_FILES) {
                throw new ValidationException("An announcement can have at most " + AttachmentService.MAX_FILES
                        + " files.");
            }
            announcementDAO.update(id, cleanTitle, cleanCategory, cleanBody, important,
                    publishAt != null ? publishAt : existing.publishAt());
            db.inTransaction(conn -> {
                attachments.saveAll(conn, AttachmentService.ANNOUNCEMENT, id, files, actor);
                return null;
            });
            savedId = id;
        }
        audit.record(actor, AuditService.ANNOUNCEMENT_SAVE, AuditService.ANNOUNCEMENT, String.valueOf(savedId),
                (id == 0 ? "Draft created: " : "Edited: ") + cleanTitle);
        return requireAnnouncement(savedId);
    }

    /**
     * Admin: publishes (from {@code publishAt}, or now), unpublishes or archives.
     * Publishing notifies residents (from the publication date on).
     */
    public Announcement changeStatus(User actor, int id, PublicationStatus newStatus, LocalDateTime publishAt) {
        AccessGuard.requireAdmin(actor);
        Announcement a = requireAnnouncement(id);
        InputValidator.requireSelection(newStatus, "status");
        if (a.status() == newStatus) {
            throw new ValidationException("The announcement is already " + newStatus + ".");
        }
        if (a.status() == PublicationStatus.ARCHIVED) {
            throw new ValidationException("Archived announcements cannot be changed.");
        }
        if (newStatus == PublicationStatus.DRAFT) {
            throw new ValidationException("A published announcement cannot become a draft again; unpublish it instead.");
        }
        LocalDateTime when = a.publishAt();
        if (newStatus == PublicationStatus.PUBLISHED) {
            when = (publishAt != null ? publishAt : LocalDateTime.now()).withSecond(0).withNano(0);
        }
        announcementDAO.updateStatus(id, newStatus, when);
        audit.recordChange(actor, AuditService.ANNOUNCEMENT_STATUS, AuditService.ANNOUNCEMENT, String.valueOf(id),
                a.status(), newStatus, newStatus + ": " + a.title()
                        + (newStatus == PublicationStatus.PUBLISHED ? " (visible from " + when + ")" : ""));
        if (newStatus == PublicationStatus.PUBLISHED && a.status() == PublicationStatus.DRAFT) {
            notifications.notifyAllResidents((a.important() ? "Important: " : "New announcement: ") + a.title(),
                    a.category() + " announcement from the barangay office.", AuditService.ANNOUNCEMENT,
                    String.valueOf(id), when);
        }
        return requireAnnouncement(id);
    }

    /** Admin: deletes an announcement that was never published (published ones are archived instead). */
    public void delete(User actor, int id) {
        AccessGuard.requireAdmin(actor);
        Announcement a = requireAnnouncement(id);
        if (a.status() != PublicationStatus.DRAFT) {
            throw new ValidationException("Only drafts can be deleted. Unpublish or archive published announcements "
                    + "so the record is kept.");
        }
        announcementDAO.delete(id);
        audit.recordChange(actor, AuditService.ANNOUNCEMENT_DELETE, AuditService.ANNOUNCEMENT, String.valueOf(id),
                a.status(), null, "Draft deleted: " + a.title());
    }

    /** One announcement: residents only if it is published. */
    public Announcement getById(User actor, int id) {
        AccessGuard.requireLoggedIn(actor);
        Announcement a = requireAnnouncement(id);
        if (!actor.isAdmin() && !a.isVisibleToResidents()) {
            throw new ValidationException("This announcement is not available.");
        }
        return a;
    }

    public List<Attachment> getFiles(User actor, int id) {
        getById(actor, id);
        return attachments.listFor(actor, AttachmentService.ANNOUNCEMENT, id);
    }

    private Announcement requireAnnouncement(int id) {
        return announcementDAO.findById(id).orElseThrow(() -> new ValidationException("Announcement not found."));
    }
}
