package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.LostFoundReport;
import com.barangayconnect.model.LostFoundStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextField;

/**
 * Lost and Found: review all reports (photos, contact details), update the status, mark items
 * Claimed or Returned with notes, and archive resolved reports.
 */
public class LostFoundManagementPanel extends ListPage<LostFoundReport> {

    public LostFoundManagementPanel(AppContext context, User admin) {
        super(new String[]{"Report No.", "Type", "Item", "Category", "Date", "Location", "Reported by", "Status"},
                r -> new Object[]{r.code(), r.type(), r.itemName(), r.itemCategory(), r.eventDate(), r.location(),
                        r.residentName(), r.status()}, 40);
        JTextField search = search("Report No., item or place");
        JComboBox<Object> type = filter("Type", (Object[]) LostFoundReport.Type.values());
        JComboBox<Object> status = filter("Status", (Object[]) LostFoundStatus.values());
        action("View Details", UiFactory.ButtonStyle.SECONDARY,
                r -> RecordViewer.lostFound(this, context, admin, r.id()));
        action("Update Status / Notes", UiFactory.ButtonStyle.PRIMARY, r -> AdminActions.changeStatus(this, r.code(),
                r.status(), r.adminNotes(),
                (s, notes) -> context.getLostFoundService().updateStatus(admin, r.id(), s, notes), done -> refresh()));
        onOpen(r -> RecordViewer.lostFound(this, context, admin, r.id()));
        columns(95, 90, 170, 150, 95, 170, 150, 100);
        emptyMessage("No lost and found reports match the filters.");
        infoText(list -> UiFactory.plural(list.size(), list.size() + " report(s), ") + list.stream().filter(LostFoundReport::isUnresolved).count()
                + " unresolved");
        load(() -> context.getLostFoundService().listAll(admin, value(type), value(status), search.getText(), null, null));
    }
}
