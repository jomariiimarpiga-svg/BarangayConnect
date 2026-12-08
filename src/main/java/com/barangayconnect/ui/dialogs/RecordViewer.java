package com.barangayconnect.ui.dialogs;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Announcement;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.Attachment;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.CommunityEvent;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.Feedback;
import com.barangayconnect.model.LostFoundReport;
import com.barangayconnect.model.Notification;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.Transaction;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.AttachmentListPanel;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Window;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Opens the details of any record the same way on the Admin and the Resident side: fields,
 * attached files, status history and (for residents) the notifications about the record.
 * Every load goes through the module's service, which checks that the user may see it.
 */
public final class RecordViewer {

    private RecordViewer() {
    }

    private record Loaded(Map<String, String> fields, List<AuditLog> history, List<Attachment> files,
                          String filesTitle, List<Notification> notifications) {
    }

    private static void show(Component parent, AppContext context, User user, String title,
                             java.util.concurrent.Callable<Loaded> loader) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        UiFactory.runAsync(parent, loader, loaded -> {
            List<RecordDetailsDialog.Section> sections = new ArrayList<>();
            if (loaded.files() != null) {
                sections.add(new RecordDetailsDialog.Section(loaded.filesTitle(),
                        new AttachmentListPanel(context, user, loaded.files())));
            }
            if (loaded.notifications() != null) {
                sections.add(new RecordDetailsDialog.Section("Notifications about this record",
                        RecordDetailsDialog.notificationsTable(loaded.notifications())));
            }
            RecordDetailsDialog.of(owner, title, loaded.fields(), loaded.history(),
                    sections.toArray(new RecordDetailsDialog.Section[0])).setVisible(true);
        });
    }

    private static List<Notification> related(AppContext context, User user, String module, String ref) {
        return user.isResident() ? context.getNotificationService().listForRecord(user, module, ref) : null;
    }

    // ------------------------------------------------------------------ per module

    /**
     * Complaint details. For a confidential complaint the Admin first sees the details hidden and
     * can open them with a button (the opening is recorded in the audit trail).
     */
    public static void complaint(Component parent, AppContext context, User user, int id) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        UiFactory.runAsync(parent, () -> {
            Complaint c = context.getComplaintService().getDetails(user, id, false);
            return new Object[]{c, context.getComplaintService().getHistory(user, id),
                    context.getComplaintService().getEvidence(user, id, false),
                    related(context, user, AuditService.COMPLAINT, c.getComplaintCode())};
        }, data -> {
            Complaint c = (Complaint) data[0];
            @SuppressWarnings("unchecked") List<AuditLog> history = (List<AuditLog>) data[1];
            @SuppressWarnings("unchecked") List<Attachment> files = (List<Attachment>) data[2];
            @SuppressWarnings("unchecked") List<Notification> notes = (List<Notification>) data[3];
            List<RecordDetailsDialog.Section> sections = new ArrayList<>();
            boolean hidden = user.isAdmin() && c.isConfidential();
            sections.add(new RecordDetailsDialog.Section("Supporting evidence", hidden
                    ? UiFactory.secondaryText("Hidden: confidential complaint.")
                    : new AttachmentListPanel(context, user, files)));
            if (notes != null) {
                sections.add(new RecordDetailsDialog.Section("Notifications about this complaint",
                        RecordDetailsDialog.notificationsTable(notes)));
            }
            RecordDetailsDialog dialog = RecordDetailsDialog.forComplaint(owner, c, history,
                    sections.toArray(new RecordDetailsDialog.Section[0]));
            if (hidden) {
                dialog.addButton("Open confidential details", () -> {
                    if (UiFactory.confirm(dialog, "This complaint asked for confidential handling. Opening its "
                            + "details is recorded in the audit trail. Continue?")) {
                        dialog.dispose();
                        UiFactory.runAsync(parent, () -> new Object[]{
                                context.getComplaintService().getDetails(user, id, true),
                                context.getComplaintService().getEvidence(user, id, true)}, revealed -> {
                            @SuppressWarnings("unchecked") List<Attachment> evidence = (List<Attachment>) revealed[1];
                            RecordDetailsDialog.forComplaint(owner, (Complaint) revealed[0],
                                    context.getComplaintService().getHistory(user, id),
                                    new RecordDetailsDialog.Section("Supporting evidence",
                                            new AttachmentListPanel(context, user, evidence))).setVisible(true);
                        });
                    }
                });
            }
            dialog.setVisible(true);
        });
    }

    public static void request(Component parent, AppContext context, User user, int id) {
        UiFactory.runAsync(parent, () -> context.getServiceRequestService().getById(user, id), (ServiceRequest s) ->
                show(parent, context, user, "Service Request " + s.getRequestCode(), () -> new Loaded(
                        RecordDetailsDialog.requestFields(s), context.getServiceRequestService().getHistory(user, id),
                        context.getServiceRequestService().getDocuments(user, id), "Supporting documents",
                        related(context, user, AuditService.REQUEST, s.getRequestCode()))));
    }

    public static void appointment(Component parent, AppContext context, User user, int id) {
        show(parent, context, user, "Appointment", () -> {
            Appointment a = context.getAppointmentService().getById(user, id);
            Map<String, String> f = new LinkedHashMap<>();
            f.put("Appointment No.", a.code());
            f.put("Resident", a.residentCode() + " - " + a.residentName());
            f.put("Date", a.date().toString());
            f.put("Time", a.start() + " - " + a.end());
            f.put("Purpose", a.purpose());
            f.put("Notes", a.notes());
            f.put("Status", a.status().toString());
            f.put("Barangay remarks", a.adminRemarks());
            f.put("Requested", UiFactory.format(a.createdAt()));
            return new Loaded(f, context.getAppointmentService().getHistory(user, id), null, null,
                    related(context, user, AuditService.APPOINTMENT, a.code()));
        });
    }

    public static void emergency(Component parent, AppContext context, User user, int id) {
        show(parent, context, user, "Emergency Report", () -> {
            EmergencyReport r = context.getEmergencyReportService().getById(user, id);
            Map<String, String> f = new LinkedHashMap<>();
            f.put("Report No.", r.code());
            f.put("Resident", r.residentCode() + " - " + r.residentName());
            f.put("Category", r.category());
            f.put("Description", r.description());
            f.put("Location", r.location());
            f.put("Date and time", UiFactory.format(r.incidentAt()));
            f.put("Contact number", r.contactNumber());
            f.put("Status", r.status().toString());
            f.put("Response notes", r.responseNotes());
            f.put("Resolution details", r.resolutionDetails());
            f.put("Reported", UiFactory.format(r.submittedAt()));
            f.put("Closed", UiFactory.format(r.closedAt()));
            return new Loaded(f, context.getEmergencyReportService().getHistory(user, id),
                    context.getEmergencyReportService().getEvidence(user, id), "Supporting evidence",
                    related(context, user, AuditService.EMERGENCY, r.code()));
        });
    }

    public static void lostFound(Component parent, AppContext context, User user, int id) {
        show(parent, context, user, "Lost and Found Report", () -> {
            LostFoundReport r = context.getLostFoundService().getById(user, id);
            Map<String, String> f = new LinkedHashMap<>();
            f.put("Report No.", r.code());
            f.put("Type", r.type().toString());
            f.put("Reported by", r.residentCode() + " - " + r.residentName());
            f.put("Item", r.itemName());
            f.put("Category", r.itemCategory());
            f.put("Description", r.description());
            f.put(r.type() == LostFoundReport.Type.LOST ? "Date lost" : "Date found", r.eventDate().toString());
            f.put("Location", r.location());
            f.put("Contact information", r.contactInfo());
            f.put("Status", r.status().toString());
            f.put("Barangay notes", r.adminNotes());
            f.put("Submitted", UiFactory.format(r.submittedAt()));
            return new Loaded(f, context.getLostFoundService().getHistory(user, id),
                    context.getLostFoundService().getPhotos(user, id), "Item photos",
                    related(context, user, AuditService.LOST_FOUND, r.code()));
        });
    }

    public static void feedback(Component parent, AppContext context, User user, int id) {
        show(parent, context, user, "Feedback", () -> {
            Feedback fb = context.getFeedbackService().getById(user, id);
            Map<String, String> f = new LinkedHashMap<>();
            f.put("Feedback No.", fb.code());
            f.put("Type", fb.type().toString());
            if (user.isAdmin()) {
                f.put("Resident", fb.residentCode() + " - " + fb.residentName());
                f.put("Category", fb.category());
            }
            f.put("Subject", fb.subject());
            f.put("Message", fb.message());
            f.put("Rating", fb.rating() == null ? "-" : fb.rating() + " of 5");
            f.put("Status", fb.status().toString());
            if (user.isAdmin()) {
                f.put("Internal notes (Admin only)", fb.internalNotes());
            }
            f.put("Submitted", UiFactory.format(fb.submittedAt()));
            return new Loaded(f, context.getFeedbackService().getHistory(user, id), null, null,
                    related(context, user, AuditService.FEEDBACK, fb.code()));
        });
    }

    public static void announcement(Component parent, AppContext context, User user, int id) {
        show(parent, context, user, "Announcement", () -> {
            Announcement a = context.getAnnouncementService().getById(user, id);
            Map<String, String> f = new LinkedHashMap<>();
            f.put("Title", (a.important() ? "[IMPORTANT] " : "") + a.title());
            f.put("Category", a.category());
            f.put("Published", UiFactory.format(a.publishAt()));
            if (user.isAdmin()) {
                f.put("Status", a.status().toString());
                f.put("Written by", a.createdBy());
            }
            f.put("Announcement", a.body());
            return new Loaded(f, null, context.getAnnouncementService().getFiles(user, id), "Attachments", null);
        });
    }

    public static void event(Component parent, AppContext context, User user, int id) {
        show(parent, context, user, "Event", () -> {
            CommunityEvent e = context.getEventService().getById(user, id);
            Map<String, String> f = new LinkedHashMap<>();
            f.put("Title", e.title());
            f.put("Date", e.date().toString());
            f.put("Time", e.start() + (e.end() == null ? "" : " - " + e.end()));
            f.put("Location", e.location());
            f.put("Status", e.timing() + (user.isAdmin() ? " (" + e.status() + ")" : ""));
            f.put("Description", e.description());
            return new Loaded(f, null, context.getEventService().getImages(user, id), "Event image", null);
        });
    }

    /** Opens the record a transaction row points to. */
    public static void transaction(Component parent, AppContext context, User user, Transaction t) {
        switch (t.kind()) {
            case COMPLAINT -> complaint(parent, context, user, t.recordId());
            case SERVICE_REQUEST -> request(parent, context, user, t.recordId());
            case APPOINTMENT -> appointment(parent, context, user, t.recordId());
            case EMERGENCY -> emergency(parent, context, user, t.recordId());
            case LOST_FOUND -> lostFound(parent, context, user, t.recordId());
            case FEEDBACK -> feedback(parent, context, user, t.recordId());
        }
    }
}
