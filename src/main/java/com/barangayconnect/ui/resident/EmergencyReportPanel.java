package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.EmergencyStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.service.EmergencyReportService;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import javax.swing.JPanel;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.JButton;
import javax.swing.Box;
import javax.swing.BorderFactory;
import java.awt.GridBagLayout;
import java.awt.Color;
import java.awt.BorderLayout;
import com.barangayconnect.ui.components.WrappingLabel;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.Card;

/**
 * Emergency Report: a separate, clearly marked form for urgent incidents (not ordinary
 * complaints), with the warning that it does not replace emergency hotlines, and the
 * resident's own reports with their status.
 */
public class EmergencyReportPanel extends ListPage<EmergencyReport> {

    private final AppContext context;
    private final User resident;

    public EmergencyReportPanel(AppContext context, User resident) {
        super(new String[]{"Report No.", "Category", "Location", "Date and time", "Status", "Response"},
                r -> new Object[]{r.code(), r.category(), r.location(), r.incidentAt(), r.status(), r.responseNotes()}, 25);
        this.context = context;
        this.resident = resident;
        header(emergencyCard(() -> report(context, resident)));
        JComboBox<Object> status = filter("Status", (Object[]) EmergencyStatus.values());
        action("View Details", UiFactory.ButtonStyle.SECONDARY,
                r -> RecordViewer.emergency(this, context, resident, r.id()));
        onOpen(r -> RecordViewer.emergency(this, context, resident, r.id()));
        columns(110, 170, 220, 140, 110, 260);
        emptyMessage("You have not reported any emergencies.");
        load(() -> context.getEmergencyReportService().listMine(resident, value(status), null));
    }

    /**
     * The emergency action card: the hotline notice and one large button that opens the report
     * form directly (no extra steps before reporting).
     */
    private static JComponent emergencyCard(Runnable report) {
        Card card = new Card(
                new BorderLayout(18, 0), 0, Theme.RADIUS_LG);
        card.accent(Theme.DANGER).surface(Theme.tint(Theme.DANGER, 0.04)).border(Theme.tint(Theme.DANGER, 0.3));
        card.setPadding(20, 20, 18, 20);
        card.add(new JLabel(Icons.chip(
                Icons.Type.EMERGENCY, 56, Theme.DANGER)), BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        text.add(UiFactory.label("Need urgent help?", Theme.FONT_HEADING.deriveFont(17f), Theme.TEXT));
        text.add(Box.createVerticalStrut(4));
        WrappingLabel warning =
                new WrappingLabel(EmergencyReportService.WARNING);
        warning.setFont(Theme.FONT);
        warning.setForeground(Theme.GRAY_700);
        warning.setAlignmentX(LEFT_ALIGNMENT);
        text.add(warning);
        card.add(text, BorderLayout.CENTER);
        JButton button = UiFactory.button("Report an Emergency", UiFactory.ButtonStyle.DANGER);
        button.setIcon(Icons.get(
                Icons.Type.EMERGENCY, 18, Color.WHITE));
        button.setFont(Theme.FONT_BUTTON.deriveFont(14f));
        button.setBorder(BorderFactory.createEmptyBorder(12, 22, 12, 22));
        button.addActionListener(e -> report.run());
        JPanel holder = new JPanel(new GridBagLayout());
        holder.setOpaque(false);
        holder.add(button);
        card.add(holder, BorderLayout.EAST);
        return card;
    }

    /** Opens the emergency report form (used by the Dashboard's emergency shortcut). */
    public void startReport() {
        report(context, resident);
    }

    private void report(AppContext context, User resident) {
        if (!ResidentProfileGuard.ready(this, context, resident)) {
            return;
        }
        FormDialog form = new FormDialog(this, "Emergency Report", "Report an emergency");
        form.warning(EmergencyReportService.WARNING, Theme.ERROR);
        JComboBox<String> category = form.choose("Emergency category", true, EmergencyReportService.CATEGORIES, null);
        JTextArea description = form.area("What is happening?", true, 4, null);
        JTextField location = form.text("Incident location", true, "Street, purok or landmark", null);
        JTextField date = form.date("Date", true, LocalDate.now());
        JTextField time = form.time("Time", true, LocalTime.now().withSecond(0).withNano(0));
        String ownNumber = context.getResidentService().getOwnProfile(resident).getContactNumber();
        JTextField contact = form.text("Contact number", true, "09XXXXXXXXX", ownNumber);
        AttachmentPicker evidence = form.files("Photos or documents (optional)", context.getAttachmentService(), false, 3);
        LocalDateTime[] when = new LocalDateTime[1];
        form.confirmFirst(() -> {
            LocalDate d = FormDialog.parseDate(date, "Date", true);
            LocalTime t = FormDialog.parseTime(time, "Time", true);
            when[0] = LocalDateTime.of(d, t);
            if (description.getText().isBlank() || location.getText().isBlank()) {
                throw new ValidationException("Please describe the emergency and its location.");
            }
            return "Send this emergency report to the barangay office now?\n\n" + category.getSelectedItem()
                    + " at " + location.getText().trim();
        });
        form.onSubmit("Send Emergency Report", () -> context.getEmergencyReportService().submit(resident,
                (String) category.getSelectedItem(), description.getText(), location.getText(), when[0],
                contact.getText(), evidence.getFiles()), saved -> {
            UiFactory.showSuccess(this, "Your emergency report was sent to the barangay office.\nReference number: "
                    + saved.code() + "\n\nIf lives are in danger, call 911 now.");
            refresh();
        });
        form.open(680, 720);
    }
}
