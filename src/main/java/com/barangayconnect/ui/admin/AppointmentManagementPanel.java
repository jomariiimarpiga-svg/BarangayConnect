package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.AppointmentSlot;
import com.barangayconnect.model.AppointmentStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Appointment Management: "Appointments" (approve, reject, reschedule, cancel, mark Completed or
 * No Show; upcoming and daily view) and "Schedules" (open dates and time slots with a capacity).
 */
public class AppointmentManagementPanel extends JPanel
        implements DashboardShell.Refreshable, DashboardShell.DashboardFilterable {

    private static final String UPCOMING = "Upcoming (Pending and Approved)";
    private static final String TODAY = "Today";
    private static final String ALL_DATES = "All dates";

    private final ListPage<Appointment> appointments;
    private final ListPage<AppointmentSlot> slots;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JComboBox<String> appointmentView = UiFactory.comboBox(UPCOMING, TODAY, ALL_DATES);
    private final JComboBox<Object> appointmentStatus;
    private final JPanel dashboardFilterBanner = new JPanel(new BorderLayout());
    private final JLabel dashboardFilterText = UiFactory.secondaryText(" ");
    private final JButton clearDashboardFilter = UiFactory.linkButton("Clear dashboard filter");
    private boolean applyingDashboardFilter;

    public AppointmentManagementPanel(AppContext context, User admin) {
        this(context, admin, null);
    }

    public AppointmentManagementPanel(AppContext context, User admin, String initialFilter) {
        super(new BorderLayout());
        setOpaque(false);

        appointments = new ListPage<>(new String[]{"Appointment No.", "Resident", "Date", "Time", "Purpose", "Status",
                "Remarks"}, a -> new Object[]{a.code(), a.residentName(), a.date(), a.start() + " - " + a.end(),
                a.purpose(), a.status(), a.adminRemarks()}, 40);
        appointmentStatus = appointments.filter("Status", (Object[]) AppointmentStatus.values());
        appointments.toolbar(UiFactory.secondaryText("Show"));
        appointments.toolbar(appointmentView);
        appointmentView.addActionListener(e -> {
            if (!applyingDashboardFilter) {
                appointments.refresh();
            }
        });
        JTextField search = appointments.search("Appointment No., resident or purpose");
        appointments.action("View Details", UiFactory.ButtonStyle.SECONDARY,
                a -> RecordViewer.appointment(this, context, admin, a.id()));
        appointments.action("Update Status", UiFactory.ButtonStyle.PRIMARY, a -> AdminActions.changeStatus(this,
                a.code(), a.status(), a.adminRemarks(),
                (s, remarks) -> context.getAppointmentService().updateStatus(admin, a.id(), s, remarks),
                done -> refresh()));
        appointments.action("Reschedule", UiFactory.ButtonStyle.SECONDARY, a -> reschedule(context, admin, a));
        appointments.onOpen(a -> RecordViewer.appointment(this, context, admin, a.id()));
        appointments.columns(120, 170, 100, 130, 220, 100, 200);
        appointments.emptyMessage("No appointments match the filters.");
        boolean initialPending = "pending-appointments".equals(initialFilter);
        boolean initialUpcoming = "upcoming-appointments".equals(initialFilter);
        applyingDashboardFilter = true;
        try {
            if (initialPending || initialUpcoming) {
                appointmentView.setSelectedItem(UPCOMING);
            }
            if (initialPending) {
                appointmentStatus.setSelectedItem(AppointmentStatus.PENDING);
            }
        } finally {
            applyingDashboardFilter = false;
        }
        appointments.load(() -> {
            String mode = (String) appointmentView.getSelectedItem();
            List<Appointment> list = UPCOMING.equals(mode) ? context.getAppointmentService().listUpcoming(admin)
                    : context.getAppointmentService().listAll(admin, null, null,
                    TODAY.equals(mode) ? LocalDate.now() : null, TODAY.equals(mode) ? LocalDate.now() : null);
            AppointmentStatus wanted = ListPage.value(appointmentStatus);
            String text = search.getText().trim().toLowerCase();
            return list.stream().filter(a -> wanted == null || a.status() == wanted)
                    .filter(a -> text.isEmpty() || (a.code() + " " + a.residentName() + " " + a.purpose())
                            .toLowerCase().contains(text)).toList();
        });

        slots = new ListPage<>(new String[]{"Date", "Time", "Capacity", "Booked", "Available", "Open", "Notes"},
                s -> new Object[]{s.date(), s.timeRange(), s.capacity(), s.booked(), s.available(),
                        s.active() ? "Active" : "Inactive", s.notes()}, 40);
        JTextField from = slots.dateFilter("From");
        JTextField to = slots.dateFilter("To");
        from.setText(LocalDate.now().toString());
        slots.command("+ Open Schedule", UiFactory.ButtonStyle.SUCCESS, () -> openSlot(context, admin));
        slots.action("Edit Schedule", UiFactory.ButtonStyle.PRIMARY, s -> editSlot(context, admin, s));
        slots.onOpen(s -> editSlot(context, admin, s));
        slots.columns(110, 170, 80, 80, 90, 80, 300);
        slots.emptyMessage("No schedules in this period. Use \"+ Open Schedule\" to add dates and times.");
        slots.load(() -> context.getAppointmentService().listSlots(admin, ListPage.date(from, "From date"),
                ListPage.date(to, "To date")));

        tabs.setFont(Theme.FONT_BOLD);
        tabs.addTab("Appointments", appointments);
        tabs.addTab("Schedules", slots);
        tabs.addChangeListener(e -> {
            if (!applyingDashboardFilter) {
                refresh();
            }
        });
        dashboardFilterBanner.setOpaque(false);
        dashboardFilterBanner.add(dashboardFilterText, BorderLayout.CENTER);
        dashboardFilterBanner.add(clearDashboardFilter, BorderLayout.EAST);
        dashboardFilterBanner.setVisible(false);
        if (initialPending || initialUpcoming) {
            dashboardFilterText.setText(initialPending
                    ? "Dashboard filter: Upcoming appointments pending approval"
                    : "Dashboard filter: Upcoming appointments (Pending and Approved)");
            dashboardFilterBanner.setVisible(true);
        }
        clearDashboardFilter.addActionListener(e -> {
            applyDashboardFilter(null);
            refresh();
        });
        add(dashboardFilterBanner, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
    }

    private void openSlot(AppContext context, User admin) {
        FormDialog form = new FormDialog(this, "Open Schedule", "New appointment schedule");
        JTextField date = form.date("Date", true, LocalDate.now().plusDays(1));
        JTextField start = form.time("Start time", true, LocalTime.of(9, 0));
        JTextField end = form.time("End time", true, LocalTime.of(10, 0));
        JTextField capacity = form.text("Capacity (residents)", true, "1 to 500", "5");
        JTextArea notes = form.area("Notes for residents", false, 2, null);
        form.onSubmit("Open Schedule", () -> context.getAppointmentService().createSlot(admin,
                FormDialog.parseDate(date, "Date", true), FormDialog.parseTime(start, "Start time", true),
                FormDialog.parseTime(end, "End time", true), parseCapacity(capacity.getText()), notes.getText()),
                slot -> refresh());
        form.open(560, 470);
    }

    private void editSlot(AppContext context, User admin, AppointmentSlot slot) {
        FormDialog form = new FormDialog(this, "Edit Schedule", slot.date() + "  " + slot.timeRange());
        JTextField capacity = form.text("Capacity (residents)", true, "1 to 500", String.valueOf(slot.capacity()));
        JTextArea notes = form.area("Notes for residents", false, 2, slot.notes());
        JCheckBox active = form.check("Open for booking", slot.active());
        form.note(UiFactory.plural(slot.booked(), slot.booked() + " booking(s) so far.")
                + " Capacity cannot be lower than that. Closing the schedule keeps existing bookings.");
        form.onSubmit("Save", () -> context.getAppointmentService().updateSlot(admin, slot.id(),
                parseCapacity(capacity.getText()), notes.getText(), active.isSelected()), saved -> refresh());
        form.open(520, 400);
    }

    private void reschedule(AppContext context, User admin, Appointment a) {
        UiFactory.runAsync(this, () -> context.getAppointmentService().listAvailableSlots(admin), available -> {
            List<AppointmentSlot> choices = available.stream().filter(s -> s.id() != a.slotId()).toList();
            if (choices.isEmpty()) {
                UiFactory.showInfo(this, "There is no other open schedule with a free place. Open a new schedule first.");
                return;
            }
            FormDialog form = new FormDialog(this, "Reschedule " + a.code(), a.residentName() + ", currently "
                    + a.date() + " " + a.start());
            JComboBox<AppointmentSlot> slot = form.choose("New schedule", true, choices, null);
            JTextArea remarks = form.area("Reason (sent to the resident)", false, 2, null);
            form.onSubmit("Reschedule", () -> context.getAppointmentService().reschedule(admin, a.id(),
                    ((AppointmentSlot) slot.getSelectedItem()).id(), remarks.getText()), moved -> {
                UiFactory.showSuccess(this, a.code() + " moved to " + moved.date() + " " + moved.start()
                        + ". The resident has been notified.");
                refresh();
            });
            form.open(620, 360);
        });
    }

    private static int parseCapacity(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new com.barangayconnect.exception.ValidationException("Capacity must be a whole number.");
        }
    }

    @Override
    public void refresh() {
        appointments.refresh();
        slots.refresh();
    }

    @Override
    public void applyDashboardFilter(String filter) {
        boolean pending = "pending-appointments".equals(filter);
        boolean upcoming = "upcoming-appointments".equals(filter);
        applyingDashboardFilter = true;
        try {
            appointments.updateFilters(() -> {
                if (pending || upcoming) {
                    appointmentView.setSelectedItem(UPCOMING);
                }
                if (pending) {
                    appointmentStatus.setSelectedItem(AppointmentStatus.PENDING);
                } else {
                    appointmentStatus.setSelectedIndex(0);
                }
            });
            tabs.setSelectedIndex(0);
        } finally {
            applyingDashboardFilter = false;
        }
        String banner = pending ? "Dashboard filter: Upcoming appointments pending approval"
                : upcoming ? "Dashboard filter: Upcoming appointments (Pending and Approved)" : " ";
        dashboardFilterText.setText(banner);
        dashboardFilterBanner.setVisible(pending || upcoming);
        revalidate();
    }
}
