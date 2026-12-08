package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Transaction;
import com.barangayconnect.model.User;
import com.barangayconnect.service.TransactionService;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextField;

/**
 * My Activities (formerly "My Transactions"): the resident's activity history, one list of
 * all of the resident's complaints, service requests, appointments,
 * emergency reports, lost and found reports and feedback, with search, type and status filters,
 * sorting and details (including status history and related notifications).
 */
public class TransactionsPanel extends ListPage<Transaction> {

    private static final Object[] STATUSES = {"Pending", "Under Review", "Approved", "In Progress", "Processing",
            "Ready for Release", "Completed", "Resolved", "Rejected", "Cancelled", "No Show", "New", "Acknowledged",
            "Responding", "Closed", "Open", "Claimed", "Returned", "Archived", "In Review"};

    public TransactionsPanel(AppContext context, User resident) {
        super(new String[]{"Reference No.", "Type", "Description", "Status", "Submitted", "Last Update"},
                t -> new Object[]{t.code(), t.kind(), t.title(), t.status(), t.submittedAt(), t.updatedAt()}, 30);
        banner("<b>Your activity history.</b> Every complaint, service request, appointment, emergency report, "
                + "lost and found report and feedback you submitted is listed once, with its current status. "
                + "Open a row to see its status updates and related notifications.", Theme.RESIDENT_ACCENT);
        JTextField search = search("Reference No. or description");
        JComboBox<Object> kind = filter("Type", (Object[]) Transaction.Kind.values());
        JComboBox<Object> status = filter("Status", STATUSES);
        JComboBox<TransactionService.Sort> sort = UiFactory.comboBox(TransactionService.Sort.values());
        toolbar(UiFactory.secondaryText("Sort"));
        toolbar(sort);
        sort.addActionListener(e -> refresh());
        action("View Details", UiFactory.ButtonStyle.PRIMARY, t -> RecordViewer.transaction(this, context, resident, t));
        onOpen(t -> RecordViewer.transaction(this, context, resident, t));
        columns(125, 130, 345, 120, 130, 130);
        emptyMessage("You have no activities yet. Complaints, requests, appointments, emergency reports, "
                + "lost and found reports and feedback you submit will appear here.");
        load(() -> context.getTransactionService().listMine(resident, value(kind),
                status.getSelectedItem() == ALL ? null : (String) status.getSelectedItem(), search.getText(),
                (TransactionService.Sort) sort.getSelectedItem()));
    }
}
