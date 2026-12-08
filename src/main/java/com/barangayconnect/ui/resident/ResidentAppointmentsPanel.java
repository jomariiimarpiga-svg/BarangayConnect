package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.AppointmentSlot;
import com.barangayconnect.model.AppointmentStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.service.AppointmentService;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import com.barangayconnect.ui.components.Dialogs;

/**
 * Appointments: "Available Schedules" (open schedules with free places, opened by the barangay)
 * and "My Appointments" (status, details, cancel an upcoming one).
 */
public class ResidentAppointmentsPanel extends JPanel implements DashboardShell.Refreshable {

    private final ListPage<AppointmentSlot> slots;
    private final ListPage<Appointment> mine;
    private final JTabbedPane tabs = new JTabbedPane();

    public ResidentAppointmentsPanel(AppContext context, User resident) {
        super(new BorderLayout());
        setOpaque(false);

        mine = new ListPage<>(new String[]{"Appointment No.", "Date", "Time", "Purpose", "Status", "Remarks"},
                a -> new Object[]{a.code(), a.date(), a.start() + " - " + a.end(), a.purpose(), a.status(),
                        a.adminRemarks()}, 25);
        JTextField search = mine.search("Appointment No. or purpose");
        JComboBox<Object> status = mine.filter("Status", (Object[]) AppointmentStatus.values());
        mine.command("+ Book an Appointment", UiFactory.ButtonStyle.SUCCESS, () -> tabs.setSelectedIndex(1));
        mine.action("View Details", UiFactory.ButtonStyle.SECONDARY,
                a -> RecordViewer.appointment(this, context, resident, a.id()));
        mine.action("Cancel Appointment", UiFactory.ButtonStyle.DANGER, a -> {
            if (!a.isUpcoming()) {
                UiFactory.showInfo(this, "Only upcoming Pending or Approved appointments can be cancelled.");
                return;
            }
            String reason = Dialogs.input(this, "Cancel Appointment",
                    "Cancel " + a.code() + " on " + a.date() + " at " + a.start() + "? Reason (optional):", "", false);
            if (reason != null) {
                UiFactory.runAsync(this, () -> context.getAppointmentService().cancelOwn(resident, a.id(), reason),
                        cancelled -> {
                            UiFactory.showSuccess(this, cancelled.code() + " was cancelled.");
                            refresh();
                        });
            }
        });
        mine.onOpen(a -> RecordViewer.appointment(this, context, resident, a.id()));
        mine.columns(120, 100, 150, 260, 110, 220);
        mine.emptyMessage("You have no appointments yet.");
        mine.load(() -> context.getAppointmentService().listMine(resident, ListPage.value(status), search.getText()));

        slots = new ListPage<>(new String[]{"Date", "Day", "Time", "Available places", "Notes"},
                s -> new Object[]{s.date(), s.date().getDayOfWeek().toString().charAt(0)
                        + s.date().getDayOfWeek().toString().substring(1).toLowerCase(), s.timeRange(),
                        s.available() + " of " + s.capacity(), s.notes()}, 25);
        slots.command("Book Selected Schedule", UiFactory.ButtonStyle.SUCCESS, () -> {
            AppointmentSlot slot = slots.table().getSelected();
            if (slot == null) {
                UiFactory.showInfo(this, "Please select a schedule first.");
            } else {
                book(context, resident, slot);
            }
        });
        slots.onOpen(s -> book(context, resident, s));
        slots.columns(110, 100, 170, 130, 300);
        slots.emptyMessage("There are no open schedules right now. Please check again later.");
        slots.load(() -> context.getAppointmentService().listAvailableSlots(resident));

        tabs.setFont(Theme.FONT_BOLD);
        tabs.addTab("My Appointments", mine);
        tabs.addTab("Available Schedules", slots);
        tabs.addChangeListener(e -> refresh());
        add(tabs, BorderLayout.CENTER);
    }

    private void book(AppContext context, User resident, AppointmentSlot slot) {
        if (!ResidentProfileGuard.ready(this, context, resident)) {
            return;
        }
        FormDialog form = new FormDialog(this, "Book an Appointment", "Appointment on " + slot.date() + ", "
                + slot.timeRange());
        JComboBox<String> purpose = form.choose("Purpose", true, AppointmentService.PURPOSES, null);
        JTextArea notes = form.area("Notes", false, 3, null);
        form.note("Required when the purpose is \"Others\". Your appointment is <b>Pending</b> until the "
                + "barangay office approves it; you will be notified.");
        form.confirmFirst(() -> "Request an appointment on " + slot.date() + " (" + slot.timeRange() + ") for "
                + purpose.getSelectedItem() + "?");
        form.onSubmit("Book Appointment", () -> context.getAppointmentService().book(resident, slot.id(),
                (String) purpose.getSelectedItem(), notes.getText()), saved -> {
            UiFactory.showSuccess(this, "Appointment requested.\nReference number: " + saved.code()
                    + "\nStatus: " + saved.status());
            tabs.setSelectedIndex(0);
            refresh();
        });
        form.open(600, 420);
    }

    @Override
    public void refresh() {
        mine.refresh();
        slots.refresh();
    }
}
