package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.LostFoundDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.LostFoundReport;
import com.barangayconnect.model.LostFoundStatus;
import com.barangayconnect.model.PendingFile;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.util.List;

/**
 * Lost and found reports. Residents report lost or found items and follow their own reports;
 * contact details are visible only to the reporting resident and the Admin. The Admin reviews,
 * marks items Claimed or Returned, records notes and archives resolved reports.
 */
public class LostFoundService {

    public static final List<String> ITEM_CATEGORIES = List.of(
            "Wallet or Money", "ID or Documents", "Mobile Phone or Gadget", "Keys", "Bag", "Jewelry or Accessories",
            "Clothing", "Pet", "Vehicle or Bicycle", "Other");

    private final ConnectionProvider db;
    private final LostFoundDAO lostFoundDAO;
    private final ResidentService residentService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AttachmentService attachments;

    public LostFoundService(ConnectionProvider db, LostFoundDAO lostFoundDAO, ResidentService residentService,
                            AuditService audit, NotificationService notifications, AttachmentService attachments) {
        this.db = db;
        this.lostFoundDAO = lostFoundDAO;
        this.residentService = residentService;
        this.audit = audit;
        this.notifications = notifications;
        this.attachments = attachments;
        attachments.registerResidentAccess(AttachmentService.LOST_FOUND, (user, id) ->
                lostFoundDAO.findById(id).map(r -> isOwner(user, r.residentId())).orElse(false));
    }

    public LostFoundReport submit(User actor, LostFoundReport.Type type, String itemName, String category,
                                  String description, LocalDate eventDate, String location, String contactInfo,
                                  List<PendingFile> photos) {
        AccessGuard.requireResident(actor);
        int residentId = residentService.getOwnCompletedResidentId(actor);
        InputValidator.requireSelection(type, "report type (lost or found)");
        String cleanName = InputValidator.requireText(itemName, "Item name", 100);
        String cleanCategory = InputValidator.requireText(category, "Item category", 40);
        if (!ITEM_CATEGORIES.contains(cleanCategory)) {
            throw new ValidationException("Please choose an item category.");
        }
        String cleanDescription = InputValidator.requireText(description, "Description", 2000);
        InputValidator.requireSelection(eventDate, type == LostFoundReport.Type.LOST ? "date lost" : "date found");
        InputValidator.requireNotFuture(eventDate, "Date");
        String cleanLocation = InputValidator.requireText(location, "Location", 150);
        String contact = InputValidator.requireText(contactInfo, "Contact information", 100);
        attachments.validate(photos, true);
        int id = db.inTransaction(conn -> {
            int newId = lostFoundDAO.insert(conn, residentId, type, cleanName, cleanCategory, cleanDescription,
                    eventDate, cleanLocation, contact);
            attachments.saveAll(conn, AttachmentService.LOST_FOUND, newId, photos, actor);
            return newId;
        });
        LostFoundReport saved = requireReport(id);
        audit.recordChange(actor, AuditService.LOST_FOUND_CREATE, AuditService.LOST_FOUND, saved.code(), null,
                saved.status(), type + " reported: " + cleanName);
        notifications.notifyAdmins("New " + type.toString().toLowerCase() + " report " + saved.code(), cleanName
                + " (" + cleanLocation + ")", AuditService.LOST_FOUND, saved.code());
        return saved;
    }

    public List<LostFoundReport> listMine(User actor, LostFoundStatus status, String text) {
        return lostFoundDAO.find(residentService.getOwnResidentId(actor), null, status, text, null, null);
    }

    public List<LostFoundReport> listAll(User actor, LostFoundReport.Type type, LostFoundStatus status, String text,
                                         LocalDate from, LocalDate to) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        return lostFoundDAO.find(null, type, status, text, from, to);
    }

    /** Admin: reviews, marks Claimed / Returned / Closed, archives; notes are kept with the report. */
    public LostFoundReport updateStatus(User actor, int id, LostFoundStatus newStatus, String notes) {
        AccessGuard.requireAdmin(actor);
        LostFoundReport r = requireReport(id);
        InputValidator.requireSelection(newStatus, "status");
        if (!r.status().canChangeTo(newStatus)) {
            throw new ValidationException("A report cannot be changed from " + r.status() + " to " + newStatus + ".");
        }
        String cleanNotes = InputValidator.optionalText(notes, "Notes", 2000);
        if ((newStatus == LostFoundStatus.CLAIMED || newStatus == LostFoundStatus.RETURNED) && cleanNotes == null) {
            throw new ValidationException("Please record who claimed or received the item in the notes.");
        }
        lostFoundDAO.updateStatus(id, newStatus, cleanNotes != null ? cleanNotes : r.adminNotes());
        audit.recordChange(actor, AuditService.LOST_FOUND_STATUS, AuditService.LOST_FOUND, r.code(), r.status(),
                newStatus, r.status() + " -> " + newStatus + (cleanNotes == null ? "" : ": " + cleanNotes));
        if (newStatus != LostFoundStatus.ARCHIVED) {
            notifications.notifyResident(r.residentId(), "Lost and Found " + r.code() + " " + newStatus,
                    "Your report about '" + r.itemName() + "' is now " + newStatus + ".", AuditService.LOST_FOUND,
                    r.code());
        }
        return requireReport(id);
    }

    public LostFoundReport getById(User actor, int id) {
        LostFoundReport r = requireReport(id);
        AccessGuard.requireLoggedIn(actor);
        if (actor.isResident() && !isOwner(actor, r.residentId())) {
            throw new AuthorizationException("You can only view your own reports.");
        }
        return r;
    }

    public List<AuditLog> getHistory(User actor, int id) {
        return audit.getHistory(AuditService.LOST_FOUND, getById(actor, id).code());
    }

    public List<Attachment> getPhotos(User actor, int id) {
        getById(actor, id);
        return attachments.listFor(actor, AttachmentService.LOST_FOUND, id);
    }

    private boolean isOwner(User user, int residentId) {
        Integer userId = residentService.requireResident(residentId).getUserId();
        return userId != null && userId == user.getId();
    }

    private LostFoundReport requireReport(int id) {
        return lostFoundDAO.findById(id).orElseThrow(() -> new ValidationException("Report not found."));
    }
}
