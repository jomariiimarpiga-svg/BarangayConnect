package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.CommunityEvent;
import com.barangayconnect.model.EventStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.time.LocalDate;
import java.time.LocalTime;
import com.barangayconnect.ui.components.Dialogs;

/**
 * Events and Activities: create (as draft), edit, publish and cancel events, with an optional
 * image; see upcoming and past events. Published events appear on the Resident Dashboard.
 */
public class EventManagementPanel extends ListPage<CommunityEvent> {

    private static final String UPCOMING = "Upcoming";
    private static final String PAST = "Past";

    public EventManagementPanel(AppContext context, User admin) {
        super(new String[]{"Date", "Time", "Event", "Location", "Status", "Timing"},
                e -> new Object[]{e.date(), e.start() + (e.end() == null ? "" : " - " + e.end()), e.title(),
                        e.location(), e.status(), e.timing()}, 40);
        JComboBox<Object> when = filter("Show", UPCOMING, PAST);
        JComboBox<Object> status = filter("Status", (Object[]) EventStatus.values());
        JTextField search = search("Search events");
        command("+ New Event", UiFactory.ButtonStyle.SUCCESS, () -> edit(context, admin, null));
        action("View", UiFactory.ButtonStyle.SECONDARY, e -> RecordViewer.event(this, context, admin, e.id()));
        action("Edit", UiFactory.ButtonStyle.SECONDARY, e -> edit(context, admin, e));
        action("Publish", UiFactory.ButtonStyle.SUCCESS, e -> UiFactory.runAsync(this,
                () -> context.getEventService().changeStatus(admin, e.id(), EventStatus.PUBLISHED, null), done -> {
                    UiFactory.showSuccess(this, "Published. Residents have been notified.");
                    refresh();
                }));
        action("Cancel Event", UiFactory.ButtonStyle.DANGER, e -> {
            String reason = Dialogs.input(this, "Cancel Event",
                    "Reason for cancelling \"" + e.title() + "\". Residents will see it.", null, true);
            if (reason != null) {
                UiFactory.runAsync(this, () -> context.getEventService().changeStatus(admin, e.id(),
                        EventStatus.CANCELLED, reason), done -> {
                    UiFactory.showSuccess(this, "\"" + e.title() + "\" was cancelled. Residents have been notified.");
                    refresh();
                });
            }
        });
        onOpen(e -> RecordViewer.event(this, context, admin, e.id()));
        columns(100, 120, 300, 220, 100, 90);
        emptyMessage("No events. Use \"+ New Event\".");
        load(() -> {
            Object choice = when.getSelectedItem();
            Boolean upcoming = UPCOMING.equals(choice) ? Boolean.TRUE : PAST.equals(choice) ? Boolean.FALSE : null;
            return context.getEventService().listAll(admin, value(status), upcoming, search.getText());
        });
    }

    private void edit(AppContext context, User admin, CommunityEvent e) {
        FormDialog form = new FormDialog(this, e == null ? "New Event" : "Edit Event",
                e == null ? "New event (saved as a draft)" : e.title());
        JTextField title = form.text("Title", true, null, e == null ? null : e.title());
        JTextArea description = form.area("Description", true, 5, e == null ? null : e.description());
        JTextField date = form.date("Date", true, e == null ? LocalDate.now().plusDays(7) : e.date());
        JTextField start = form.time("Start time", true, e == null ? LocalTime.of(8, 0) : e.start());
        JTextField end = form.time("End time (optional)", false, e == null ? null : e.end());
        JTextField location = form.text("Location", true, "e.g. Barangay covered court", e == null ? null : e.location());
        AttachmentPicker image = form.files("Event image (optional)", context.getAttachmentService(), true, 1);
        form.note("Changing the date, time or place of a published event notifies residents.");
        form.onSubmit("Save", () -> context.getEventService().save(admin, e == null ? 0 : e.id(), title.getText(),
                description.getText(), FormDialog.parseDate(date, "Date", true),
                FormDialog.parseTime(start, "Start time", true), FormDialog.parseTime(end, "End time", false),
                location.getText(), image.getFiles()), saved -> refresh());
        form.open(640, 640);
    }
}
