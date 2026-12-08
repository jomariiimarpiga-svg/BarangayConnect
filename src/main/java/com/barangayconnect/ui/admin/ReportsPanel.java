package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.reporting.Report;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.validation.InputValidator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.print.PrinterException;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.time.LocalDate;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.Card;

/**
 * Admin page for generating, printing and exporting the six reports,
 * with optional date filters.
 */
public class ReportsPanel extends JPanel implements DashboardShell.Refreshable {

    private final AppContext context;
    private final User admin;
    private final JComboBox<Report.Type> typeBox = UiFactory.comboBox(Report.Type.values());
    private final JTextField statusField = UiFactory.textField("e.g. Pending (optional)");
    private final JTextField fromField = UiFactory.dateField();
    private final JTextField toField = UiFactory.dateField();
    private final JButton generateButton = UiFactory.primaryButton("Generate");
    private final JButton printButton = UiFactory.secondaryButton("Print");
    private final JButton exportButton = UiFactory.secondaryButton("Export CSV");
    private final JLabel titleLabel = UiFactory.heading("Report");
    private final JLabel metaLabel = UiFactory.secondaryText(" ");
    private final DefaultTableModel model = new DefaultTableModel() {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = UiFactory.table(model);
    private final JTextArea summaryArea = new JTextArea(3, 40);
    private final java.awt.CardLayout resultCards = new java.awt.CardLayout();
    private final JPanel resultBody = new JPanel(resultCards);
    private Report current;

    public ReportsPanel(AppContext context, User admin) {
        super(new BorderLayout(0, Theme.SMALL_GAP));
        this.context = context;
        this.admin = admin;
        setOpaque(false);

        generateButton.addActionListener(e -> generate());
        printButton.addActionListener(e -> print());
        exportButton.addActionListener(e -> export());
        printButton.setEnabled(false);
        exportButton.setEnabled(false);

        // Report options: what to report, optional filters, then Generate / Print / Export.
        Card options = new Card(
                new BorderLayout(0, 10), 0, Theme.RADIUS_LG);
        options.setPadding(14, 16, 14, 16);
        JPanel optionsHeader = new JPanel(new BorderLayout());
        optionsHeader.setOpaque(false);
        optionsHeader.add(UiFactory.dialogHeader(Icons.Type.REPORTS, Theme.PRIMARY,
                "Report options", "Leave the dates empty to include all records. Status keeps only rows with that "
                        + "status (for example Pending, Resolved)."), BorderLayout.CENTER);
        options.add(optionsHeader, BorderLayout.NORTH);
        JPanel controls = new JPanel(new BorderLayout(12, 0));
        controls.setOpaque(false);
        controls.add(UiFactory.toolbar(UiFactory.secondaryText("Report"), typeBox, UiFactory.secondaryText("Status"),
                statusField, UiFactory.secondaryText("From"), fromField, UiFactory.secondaryText("To"), toField),
                BorderLayout.CENTER);
        controls.add(UiFactory.toolbar(generateButton, printButton, exportButton), BorderLayout.SOUTH);
        options.add(controls, BorderLayout.CENTER);
        JPanel north = new JPanel(new BorderLayout());
        north.setOpaque(false);
        north.setBorder(BorderFactory.createEmptyBorder(0, 0, Theme.GAP, 0));
        north.add(options);
        add(north, BorderLayout.NORTH);

        JPanel card = UiFactory.card(16);
        JPanel header = UiFactory.verticalBox();
        header.add(titleLabel);
        header.add(metaLabel);
        card.add(header, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        resultBody.add(new com.barangayconnect.ui.components.PagedTablePanel.EmptyState(
                Icons.Type.REPORTS, "No report generated yet",
                "Choose a report, then click Generate. You can print it or export it to CSV."), "empty");
        resultBody.add(scroll, "table");
        resultBody.setOpaque(false);
        card.add(resultBody, BorderLayout.CENTER);
        summaryArea.setEditable(false);
        summaryArea.setFont(Theme.FONT_BOLD);
        summaryArea.setForeground(Theme.TEXT);
        summaryArea.setBackground(Theme.SURFACE);
        card.add(summaryArea, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);
        add(UiFactory.secondaryText("Dates filter by registration, submission, appointment or event date."),
                BorderLayout.SOUTH);
    }

    @Override
    public void refresh() {
        // Reports are generated on demand; nothing to reload automatically.
    }

    private void generate() {
        LocalDate from;
        LocalDate to;
        try {
            from = InputValidator.optionalDate(fromField.getText(), "From date");
            to = InputValidator.optionalDate(toField.getText(), "To date");
        } catch (RuntimeException e) {
            UiFactory.showError(this, e);
            return;
        }
        Report.Type type = (Report.Type) typeBox.getSelectedItem();
        String status = statusField.getText().isBlank() ? null : statusField.getText();
        UiFactory.runAsync(generateButton, () -> context.getReportService().generate(admin, type, from, to, status),
                this::show);
    }

    private void show(Report report) {
        current = report;
        titleLabel.setText(report.getTitle() + "  -  " + context.getConfig().getBarangayName());
        metaLabel.setText("Period: " + report.getPeriod() + "     Generated: "
                + UiFactory.format(report.getGeneratedAt()) + " by " + admin.getFullName()
                + "     Rows: " + report.getRows().size());
        model.setDataVector(report.getRows().toArray(new Object[0][]), report.getColumns().toArray());
        // Narrow the numeric "Order" column so text columns get more room.
        int orderColumn = report.getColumns().indexOf("Order");
        if (orderColumn >= 0) {
            table.getColumnModel().getColumn(orderColumn).setPreferredWidth(50);
            table.getColumnModel().getColumn(orderColumn).setMaxWidth(70);
        }
        summaryArea.setText(String.join("\n", report.getSummaryLines()));
        printButton.setEnabled(true);
        resultCards.show(resultBody, "table");
        exportButton.setEnabled(true);
    }

    /** Opens the system print dialog for the current report table. */
    private void print() {
        if (current == null) {
            return;
        }
        try {
            MessageFormat header = new MessageFormat(current.getTitle() + " (" + current.getPeriod() + ")");
            MessageFormat footer = new MessageFormat("BarangayConnect - Page {0}");
            table.print(JTable.PrintMode.FIT_WIDTH, header, footer);
        } catch (PrinterException e) {
            UiFactory.showError(this, e);
        }
    }

    private void export() {
        if (current == null) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(current.getType().name().toLowerCase() + "_"
                + LocalDate.now() + ".csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        Report report = current;
        UiFactory.runAsync(exportButton, () -> {
            try {
                report.exportCsv(file.toPath());
            } catch (IOException e) {
                throw new IllegalStateException("Could not save the file: " + e.getMessage(), e);
            }
            return file;
        }, saved -> UiFactory.showSuccess(this, "Report saved to\n" + saved.getAbsolutePath()));
    }
}
