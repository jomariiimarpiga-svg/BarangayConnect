package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.LostFoundReport;
import com.barangayconnect.model.LostFoundStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.service.LostFoundService;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.time.LocalDate;

/**
 * Lost and Found: report a lost or a found item (with photos) and follow your own reports.
 * Your contact details are seen only by you and the barangay office.
 */
public class LostFoundPanel extends ListPage<LostFoundReport> {

    public LostFoundPanel(AppContext context, User resident) {
        super(new String[]{"Report No.", "Type", "Item", "Category", "Date", "Location", "Status"},
                r -> new Object[]{r.code(), r.type(), r.itemName(), r.itemCategory(), r.eventDate(), r.location(),
                        r.status()}, 25);
        JTextField search = search("Report No., item or place");
        JComboBox<Object> status = filter("Status", (Object[]) LostFoundStatus.values());
        command("Report a Lost Item", UiFactory.ButtonStyle.PRIMARY,
                () -> report(context, resident, LostFoundReport.Type.LOST));
        command("Report a Found Item", UiFactory.ButtonStyle.SUCCESS,
                () -> report(context, resident, LostFoundReport.Type.FOUND));
        action("View Details", UiFactory.ButtonStyle.SECONDARY,
                r -> RecordViewer.lostFound(this, context, resident, r.id()));
        onOpen(r -> RecordViewer.lostFound(this, context, resident, r.id()));
        columns(100, 100, 190, 160, 100, 200, 110);
        emptyMessage("You have no lost and found reports.");
        load(() -> context.getLostFoundService().listMine(resident, value(status), search.getText()));
    }

    private void report(AppContext context, User resident, LostFoundReport.Type type) {
        if (!ResidentProfileGuard.ready(this, context, resident)) {
            return;
        }
        boolean lost = type == LostFoundReport.Type.LOST;
        FormDialog form = new FormDialog(this, lost ? "Report a Lost Item" : "Report a Found Item",
                lost ? "What did you lose?" : "What did you find?");
        JTextField item = form.text("Item name", true, "e.g. Black leather wallet", null);
        JComboBox<String> category = form.choose("Item category", true, LostFoundService.ITEM_CATEGORIES, null);
        JTextArea description = form.area("Description", true, 3, null);
        JTextField date = form.date(lost ? "Date lost" : "Date found", true, LocalDate.now());
        JTextField location = form.text("Location", true, "Where it was lost or found", null);
        String phone = context.getResidentService().getOwnProfile(resident).getContactNumber();
        JTextField contact = form.text("Contact information", true, "Phone number or how to reach you", phone);
        AttachmentPicker photos = form.files("Item photo (optional)", context.getAttachmentService(), true, 3);
        form.note("Your contact information is shown only to you and the barangay office.");
        LocalDate[] when = new LocalDate[1];
        form.confirmFirst(() -> {
            when[0] = FormDialog.parseDate(date, "Date", true);
            return "Submit this " + type.toString().toLowerCase() + " report for \"" + item.getText().trim() + "\"?";
        });
        form.onSubmit("Submit Report", () -> context.getLostFoundService().submit(resident, type, item.getText(),
                (String) category.getSelectedItem(), description.getText(), when[0], location.getText(),
                contact.getText(), photos.getFiles()), saved -> {
            UiFactory.showSuccess(this, "Report submitted.\nReference number: " + saved.code());
            refresh();
        });
        form.open(660, 660);
    }
}
