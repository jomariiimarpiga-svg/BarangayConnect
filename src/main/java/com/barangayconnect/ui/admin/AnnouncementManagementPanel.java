package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Announcement;
import com.barangayconnect.model.PublicationStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.service.AnnouncementService;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Announcements: create and edit drafts (category, importance, optional files), publish now or
 * from a chosen date, unpublish, archive, and delete drafts. Publishing notifies residents.
 */
public class AnnouncementManagementPanel extends ListPage<Announcement> {

    public AnnouncementManagementPanel(AppContext context, User admin) {
        super(new String[]{"Title", "Category", "Important", "Status", "Publication date", "Last update"},
                a -> new Object[]{a.title(), a.category(), a.important() ? "Important" : "", a.status(), a.publishAt(),
                        a.updatedAt()}, 40);
        JTextField search = search("Search title or text");
        JComboBox<Object> status = filter("Status", (Object[]) PublicationStatus.values());
        command("+ New Announcement", UiFactory.ButtonStyle.SUCCESS, () -> edit(context, admin, null));
        action("View", UiFactory.ButtonStyle.SECONDARY, a -> RecordViewer.announcement(this, context, admin, a.id()));
        action("Edit", UiFactory.ButtonStyle.SECONDARY, a -> edit(context, admin, a));
        action("Publish", UiFactory.ButtonStyle.SUCCESS, a -> publish(context, admin, a));
        action("Unpublish", UiFactory.ButtonStyle.SECONDARY, a -> change(context, admin, a, PublicationStatus.UNPUBLISHED));
        action("Archive", UiFactory.ButtonStyle.SECONDARY, a -> change(context, admin, a, PublicationStatus.ARCHIVED));
        action("Delete Draft", UiFactory.ButtonStyle.DANGER, a -> {
            if (UiFactory.confirm(this, "Delete the draft \"" + a.title() + "\"? This cannot be undone.")) {
                UiFactory.runAsync(this, () -> {
                    context.getAnnouncementService().delete(admin, a.id());
                    return true;
                }, done -> refresh());
            }
        });
        onOpen(a -> RecordViewer.announcement(this, context, admin, a.id()));
        columns(330, 120, 90, 110, 140, 140);
        emptyMessage("No announcements yet. Use \"+ New Announcement\".");
        load(() -> context.getAnnouncementService().listAll(admin, value(status), search.getText()));
    }

    private void edit(AppContext context, User admin, Announcement a) {
        FormDialog form = new FormDialog(this, a == null ? "New Announcement" : "Edit Announcement",
                a == null ? "Write an announcement (saved as a draft)" : a.title());
        JTextField title = form.text("Title", true, null, a == null ? null : a.title());
        JComboBox<String> category = form.choose("Category", true, AnnouncementService.CATEGORIES,
                a == null ? null : a.category());
        JTextArea body = form.area("Announcement text", true, 8, a == null ? null : a.body());
        JCheckBox important = form.check("Mark as important", a != null && a.important());
        AttachmentPicker files = form.files("Images or documents (optional)", context.getAttachmentService(), false, 3);
        form.note("Use <b>Publish</b> to make it visible to residents.");
        form.onSubmit("Save", () -> context.getAnnouncementService().save(admin, a == null ? 0 : a.id(), title.getText(),
                (String) category.getSelectedItem(), body.getText(), important.isSelected(), null, files.getFiles()),
                saved -> refresh());
        form.open(680, 660);
    }

    private void publish(AppContext context, User admin, Announcement a) {
        FormDialog form = new FormDialog(this, "Publish", a.title());
        JTextField date = form.date("Publication date", true, java.time.LocalDate.now());
        JTextField time = form.time("Publication time", true, LocalTime.now().withSecond(0).withNano(0));
        form.note("Residents see the announcement (and are notified) from this date and time.");
        form.onSubmit("Publish", () -> context.getAnnouncementService().changeStatus(admin, a.id(),
                PublicationStatus.PUBLISHED, LocalDateTime.of(FormDialog.parseDate(date, "Date", true),
                        FormDialog.parseTime(time, "Time", true))), done -> {
            UiFactory.showSuccess(this, "Published. Residents are notified from " + done.publishAt() + ".");
            refresh();
        });
        form.open(500, 330);
    }

    private void change(AppContext context, User admin, Announcement a, PublicationStatus status) {
        if (UiFactory.confirm(this, "Announcement", status + " \"" + a.title() + "\"?",
                "Yes, " + status.toString().toLowerCase())) {
            UiFactory.runAsync(this, () -> context.getAnnouncementService().changeStatus(admin, a.id(), status, null),
                    done -> {
                        UiFactory.showSuccess(this, "\"" + a.title() + "\" is now " + status + ".");
                        refresh();
                    });
        }
    }
}
