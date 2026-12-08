package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.PagedTablePanel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.validation.InputValidator;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;

/**
 * Admin page for reviewing the audit trail (logins, registrations,
 * record changes and other important actions).
 */
public class AuditTrailPanel extends JPanel implements DashboardShell.Refreshable {

    /** Upper limit on rows loaded at once, to keep the screen responsive. */
    private static final int MAX_ROWS = 2000;

    private final AppContext context;
    private final User admin;
    private final JTextField searchField = UiFactory.textField("User, action, reference or details");
    private final JTextField fromField = UiFactory.dateField();
    private final JTextField toField = UiFactory.dateField();
    private final JButton searchButton = UiFactory.primaryButton("Search");
    private final JLabel infoLabel = UiFactory.secondaryText(" ");
    private final PagedTablePanel<AuditLog> table;

    public AuditTrailPanel(AppContext context, User admin) {
        super(new BorderLayout(0, Theme.SMALL_GAP));
        this.context = context;
        this.admin = admin;
        setOpaque(false);

        table = new PagedTablePanel<>(new String[]{"Date and Time", "User", "Action", "Module", "Reference",
                "Previous", "New", "Details"},
                log -> new Object[]{log.getCreatedAt(), log.getUsername(), log.getAction(), log.getEntityType(),
                        log.getEntityRef(), log.getOldValue(), log.getNewValue(), log.getDetails()}, 50);
        table.setColumnWidths(125, 90, 150, 95, 95, 95, 95, 330);
        table.setEmptyMessage("No audit entries match the filters.");

        searchField.setColumns(24);
        searchButton.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());

        add(UiFactory.toolbar(searchField, UiFactory.secondaryText("From"), fromField,
                UiFactory.secondaryText("To"), toField, searchButton, infoLabel), BorderLayout.NORTH);
        add(table, BorderLayout.CENTER);
        refresh();
    }

    @Override
    public void refresh() {
        LocalDate from;
        LocalDate to;
        try {
            from = InputValidator.optionalDate(fromField.getText(), "From date");
            to = InputValidator.optionalDate(toField.getText(), "To date");
            InputValidator.requireDateRange(from, to);
        } catch (RuntimeException e) {
            UiFactory.showError(this, e);
            return;
        }
        String text = searchField.getText();
        UiFactory.runAsync(searchButton,
                () -> context.getAuditService().search(admin, text, from, to, MAX_ROWS),
                (List<AuditLog> logs) -> {
                    table.setData(logs);
                    infoLabel.setText(logs.size() + " entr" + (logs.size() == 1 ? "y" : "ies")
                            + (logs.size() == MAX_ROWS ? " (showing the newest " + MAX_ROWS + ")" : ""));
                });
    }
}
