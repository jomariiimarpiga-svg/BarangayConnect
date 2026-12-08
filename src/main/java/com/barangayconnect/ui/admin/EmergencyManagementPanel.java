package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.EmergencyStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Emergency Report Monitoring: active reports first, details with evidence and contact number,
 * status updates with response notes and resolution details, and the report history.
 */
public class EmergencyManagementPanel extends ListPage<EmergencyReport> {

    public EmergencyManagementPanel(AppContext context, User admin) {
        super(new String[]{"Report No.", "Resident", "Category", "Location", "Incident", "Contact", "Status"},
                r -> new Object[]{r.code(), r.residentName(), r.category(), r.location(), r.incidentAt(),
                        r.contactNumber(), r.status()}, 40);
        banner("New, Acknowledged and Responding reports are listed first. Every Admin is notified as soon as a "
                + "resident sends an emergency report.", Theme.ERROR);
        JTextField search = search("Report No., category, place or resident");
        JComboBox<Object> status = filter("Status", (Object[]) EmergencyStatus.values());
        JTextField from = dateFilter("From");
        JTextField to = dateFilter("To");
        action("View Details", UiFactory.ButtonStyle.SECONDARY,
                r -> RecordViewer.emergency(this, context, admin, r.id()));
        action("Update Status", UiFactory.ButtonStyle.DANGER, r -> update(context, admin, r));
        onOpen(r -> RecordViewer.emergency(this, context, admin, r.id()));
        columns(105, 150, 150, 200, 130, 110, 110);
        emptyMessage("No emergency reports match the filters.");
        infoText(list -> UiFactory.plural(list.size(), list.size() + " report(s), ") + list.stream().filter(EmergencyReport::isActive).count()
                + " active");
        load(() -> context.getEmergencyReportService().listAll(admin, value(status), search.getText(),
                date(from, "From date"), date(to, "To date")));
    }

    private void update(AppContext context, User admin, EmergencyReport r) {
        if (r.status().isFinal()) {
            UiFactory.showSuccess(this, r.code() + " is closed.");
            return;
        }
        FormDialog form = new FormDialog(this, "Update " + r.code(), r.category() + " at " + r.location()
                + " (currently " + r.status() + ")");
        JComboBox<EmergencyStatus> status = form.choose("New status", true, r.status().next(), null);
        JTextArea notes = form.area("Response notes", false, 3, r.responseNotes());
        JTextArea resolution = form.area("Resolution details (required for Resolved)", false, 3,
                r.resolutionDetails());
        form.onSubmit("Update", () -> context.getEmergencyReportService().updateStatus(admin, r.id(),
                (EmergencyStatus) status.getSelectedItem(), notes.getText(), resolution.getText()), updated -> {
            UiFactory.showSuccess(this, updated.code() + " is now " + updated.status() + ". The resident has been notified.");
            refresh();
        });
        form.open(600, 520);
    }
}
