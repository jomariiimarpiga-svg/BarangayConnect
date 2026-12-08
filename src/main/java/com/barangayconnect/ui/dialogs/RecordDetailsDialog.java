package com.barangayconnect.ui.dialogs;

import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.Notification;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.ui.components.PagedTablePanel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.awt.Color;

/**
 * Read-only details of one record: its fields, optional extra sections (attached files,
 * related notifications) and its status history from the audit trail.
 */
public class RecordDetailsDialog extends JDialog {

    /** A titled extra section, for example "Evidence" with an AttachmentListPanel. */
    public record Section(String title, JComponent content) {
    }

    private final List<JButton> extraButtons = new ArrayList<>();
    private final JPanel footer;

    private RecordDetailsDialog(Window owner, String title, Map<String, String> fields, List<AuditLog> history,
                                List<Section> sections) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        JPanel content = UiFactory.verticalBox();
        content.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        content.setBackground(Theme.SURFACE);
        content.setOpaque(true);
        Object[] icon = UiFactory.iconFor(title);
        String code = fields.values().stream().filter(v -> v != null && v.matches("[A-Z]{2,4}-\\d{3,6}"))
                .findFirst().orElse(null);
        JPanel heading = new JPanel(new BorderLayout(12, 0));
        heading.setOpaque(false);
        heading.add(UiFactory.dialogHeader((Icons.Type) icon[0], (Color) icon[1], title, code), BorderLayout.CENTER);
        String status = fields.get("Status");
        if (status != null && UiFactory.badgeColor(status) != null) {
            JPanel badgeHolder = new JPanel(new GridBagLayout());
            badgeHolder.setOpaque(false);
            badgeHolder.add(UiFactory.badge(status));
            heading.add(badgeHolder, BorderLayout.EAST);
        }
        heading.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(0, 0, 14, 0)));
        heading.setAlignmentX(LEFT_ALIGNMENT);
        heading.setMaximumSize(new Dimension(Integer.MAX_VALUE, heading.getPreferredSize().height));
        content.add(heading);

        JPanel details = new JPanel(new GridBagLayout());
        details.setOpaque(false);
        details.setAlignmentX(LEFT_ALIGNMENT);
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(5, 0, 5, 20);
        int row = 0;
        for (Map.Entry<String, String> field : fields.entrySet()) {
            c.gridy = row++;
            c.gridx = 0;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            JLabel key = UiFactory.label(field.getKey(), Theme.FONT_SMALL_BOLD, Theme.GRAY_500);
            key.setPreferredSize(new Dimension(150, key.getPreferredSize().height));
            details.add(key, c);
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            details.add(valueArea(field.getValue()), c);
        }
        details.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        content.add(details);

        for (Section section : sections) {
            content.add(sectionTitle(section.title()));
            section.content().setAlignmentX(LEFT_ALIGNMENT);
            content.add(section.content());
        }

        if (history != null) {
            PagedTablePanel<AuditLog> historyTable = new PagedTablePanel<>(
                    new String[]{"Date", "By", "Action", "Details"},
                    log -> new Object[]{log.getCreatedAt(), log.getUsername(), log.getAction(), log.getDetails()}, 20);
            historyTable.setColumnWidths(120, 90, 150, 300);
            historyTable.setEmptyMessage("No history recorded yet.");
            historyTable.setData(history);
            historyTable.setPreferredSize(new Dimension(600, history.isEmpty() ? 190 : 210));
            historyTable.setMaximumSize(new Dimension(Integer.MAX_VALUE, history.isEmpty() ? 190 : 210));
            historyTable.setEmptyState(Icons.Type.CLOCK, "Status changes will be listed here.");
            historyTable.setFooterVisible(history.size() > 20);
            historyTable.setAlignmentX(LEFT_ALIGNMENT);
            content.add(sectionTitle("Status history"));
            content.add(historyTable);
        }

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        JButton close = UiFactory.primaryButton("Close");
        close.addActionListener(e -> dispose());
        footer = UiFactory.dialogFooter(close);
        setLayout(new BorderLayout());
        add(scroll, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        setSize(760, 660);
        setLocationRelativeTo(owner);
    }

    private static JLabel sectionTitle(String title) {
        JLabel label = UiFactory.overline(title);
        label.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(16, 0, 8, 0),
                BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.GRAY_100),
                        BorderFactory.createEmptyBorder(12, 0, 0, 0))));
        label.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private static JTextArea valueArea(String text) {
        JTextArea area = new JTextArea(text == null || text.isBlank() ? "-" : text);
        area.setEditable(false);
        area.setFocusable(false); // read-only value: no text caret
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(Theme.FONT);
        area.setForeground(Theme.TEXT);
        area.setBorder(BorderFactory.createEmptyBorder());
        return area;
    }

    /** Adds a button next to Close (for example "Open confidential details"). */
    public JButton addButton(String text, Runnable action) {
        JButton button = UiFactory.secondaryButton(text);
        button.addActionListener(e -> action.run());
        footer.add(button, 0);
        extraButtons.add(button);
        return button;
    }

    /**
     * General factory used by every module.
     *
     * @param history  status history, or null to leave the section out
     * @param sections extra sections such as attached files or related notifications
     */
    public static RecordDetailsDialog of(Window owner, String title, Map<String, String> fields,
                                         List<AuditLog> history, Section... sections) {
        return new RecordDetailsDialog(owner, title, fields, history, List.of(sections));
    }

    /** A list of notifications as a small table (for transaction details). */
    public static JComponent notificationsTable(List<Notification> notifications) {
        PagedTablePanel<Notification> table = new PagedTablePanel<>(new String[]{"Date", "Title", "Message"},
                n -> new Object[]{n.createdAt(), n.title(), n.message()}, 20);
        table.setColumnWidths(120, 180, 360);
        table.setEmptyMessage("No notifications about this record.");
        table.setData(notifications);
        table.setPreferredSize(new Dimension(600, 140));
        table.setMaximumSize(new Dimension(Integer.MAX_VALUE, 140));
        return table;
    }

    public static Map<String, String> complaintFields(Complaint c) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Resident", c.getResidentCode() + " - " + c.getResidentName());
        fields.put("Category", c.getDisplayCategory());
        fields.put("Title", c.getSubject());
        fields.put("Description", c.getDescription());
        fields.put("Location", c.getLocation());
        fields.put("Incident date", String.valueOf(c.getIncidentDate()));
        fields.put("Confidential", c.isConfidential() ? "Yes - handle with restricted access" : "No");
        fields.put("Priority", c.getPriority().toString());
        fields.put("Status", c.getStatus().toString());
        fields.put("Handled by", c.getAssignedAdminName() == null ? "Not assigned" : c.getAssignedAdminName());
        fields.put("Submitted", UiFactory.format(c.getSubmittedAt()));
        fields.put("Closed", UiFactory.format(c.getResolvedAt()));
        fields.put(c.getStatus() == com.barangayconnect.model.ComplaintStatus.REJECTED ? "Reason for rejection"
                : "Barangay remarks", c.getAdminRemarks());
        return fields;
    }

    public static Map<String, String> requestFields(ServiceRequest s) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Resident", s.getResidentCode() + " - " + s.getResidentName());
        fields.put("Service", s.getRequestType());
        fields.put("Purpose", s.getPurpose());
        fields.put("Details", s.getDetails());
        fields.put("Status", s.getStatus().toString());
        fields.put("Submitted", UiFactory.format(s.getSubmittedAt()));
        fields.put("Completed / closed", UiFactory.format(s.getCompletedAt()));
        fields.put(s.getStatus() == com.barangayconnect.model.RequestStatus.REJECTED ? "Reason for rejection"
                : "Barangay remarks", s.getAdminRemarks());
        return fields;
    }

    public static RecordDetailsDialog forComplaint(Window owner, Complaint c, List<AuditLog> history,
                                                   Section... sections) {
        return of(owner, "Complaint " + c.getComplaintCode(), complaintFields(c), history, sections);
    }

    public static RecordDetailsDialog forRequest(Window owner, ServiceRequest s, List<AuditLog> history,
                                                 Section... sections) {
        return of(owner, "Service Request " + s.getRequestCode(), requestFields(s), history, sections);
    }
}
