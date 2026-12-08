package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ComplaintService;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.ComplaintFormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * File a Complaint: the resident's own complaints (search, status filter, details with
 * evidence and history) and the button to file a new one.
 */
public class MyComplaintsPanel extends ListPage<Complaint> {

    public MyComplaintsPanel(AppContext context, User resident) {
        super(new String[]{"Complaint No.", "Category", "Title", "Confidential", "Status", "Submitted"},
                c -> new Object[]{c.getComplaintCode(), c.getDisplayCategory(), c.getSubject(),
                        c.isConfidential() ? "Yes" : "No", c.getStatus(), c.getSubmittedAt()}, 25);
        JTextField search = search("Complaint No. or title");
        JComboBox<Object> status = filter("Status", (Object[]) ComplaintStatus.values());
        JComboBox<ComplaintService.SortOption> sort = UiFactory.comboBox(ComplaintService.SortOption.NEWEST,
                ComplaintService.SortOption.OLDEST);
        toolbar(UiFactory.secondaryText("Sort"));
        toolbar(sort);
        command("+ File a Complaint", UiFactory.ButtonStyle.SUCCESS, () -> {
            if (!ResidentProfileGuard.ready(this, context, resident)) {
                return;
            }
            ComplaintFormDialog dialog = new ComplaintFormDialog(SwingUtilities.getWindowAncestor(this), context,
                    resident);
            dialog.setVisible(true);
            if (dialog.getSaved() != null) {
                refresh();
            }
        });
        action("View Details", UiFactory.ButtonStyle.SECONDARY,
                c -> RecordViewer.complaint(this, context, resident, c.getId()));
        onOpen(c -> RecordViewer.complaint(this, context, resident, c.getId()));
        columns(110, 190, 260, 90, 110, 130);
        emptyMessage("You have not filed any complaints.");
        sort.addActionListener(e -> refresh());
        load(() -> context.getComplaintService().listMine(resident, value(status), search.getText(),
                (ComplaintService.SortOption) sort.getSelectedItem()));
    }
}
