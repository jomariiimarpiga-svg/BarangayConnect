package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ComplaintService;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.PagedTablePanel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.ComplaintFormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;
import com.barangayconnect.ui.dialogs.StatusUpdateDialog;
import com.barangayconnect.validation.InputValidator;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import com.barangayconnect.ui.components.Dialogs;

/**
 * Admin page for complaints, with two views:
 * <ul>
 *   <li><b>All Complaints</b> - search and filter by status, priority and date,
 *       sorted with Merge Sort.</li>
 *   <li><b>Priority Queue</b> - every open complaint in the exact order it should
 *       be handled, produced by extracting from the binary heap. "Handle Next"
 *       always opens the top of the heap.</li>
 * </ul>
 */
public class ComplaintManagementPanel extends JPanel
        implements DashboardShell.Refreshable, DashboardShell.DashboardFilterable {

    private static final String ALL = "All";
    private static final String[] COLUMNS =
            {"Complaint No.", "Resident", "Category", "Title", "Confidential", "Priority", "Status", "Handled by",
                    "Submitted"};
    private static final Function<Complaint, Object[]> ROW = c -> new Object[]{c.getComplaintCode(),
            c.getResidentName(), c.getDisplayCategory(), c.getSubject(), c.isConfidential() ? "Confidential" : "",
            c.getPriority(), c.getStatus(), c.getAssignedAdminName() == null ? "-" : c.getAssignedAdminName(),
            c.getSubmittedAt()};

    private final AppContext context;
    private final User admin;

    private final JTextField searchField = UiFactory.textField("Complaint No., subject or resident");
    private final JComboBox<Object> statusFilter = filterBox(ComplaintStatus.values());
    private final JComboBox<Object> priorityFilter = filterBox(PriorityLevel.values());
    private final JTextField fromField = UiFactory.dateField();
    private final JTextField toField = UiFactory.dateField();
    private final JComboBox<ComplaintService.SortOption> sortBox = UiFactory.comboBox(ComplaintService.SortOption.values());
    private final JButton searchButton = UiFactory.primaryButton("Search");
    private final JLabel allInfo = UiFactory.secondaryText(" ");
    private final JLabel queueInfo = UiFactory.secondaryText(" ");
    private final JLabel dashboardFilterText = UiFactory.secondaryText(" ");
    private final JButton clearDashboardFilter = UiFactory.linkButton("Clear dashboard filter");
    private final JPanel dashboardFilterBanner = new JPanel(new BorderLayout());
    private final PagedTablePanel<Complaint> allTable = new PagedTablePanel<>(COLUMNS, ROW, 50);
    private final PagedTablePanel<Complaint> queueTable;
    private final JTabbedPane tabs = new JTabbedPane();
    private String dashboardFilter;
    private boolean applyingDashboardFilter;

    public ComplaintManagementPanel(AppContext context, User admin) {
        this(context, admin, null);
    }

    public ComplaintManagementPanel(AppContext context, User admin, String initialFilter) {
        super(new BorderLayout(0, Theme.SMALL_GAP));
        this.context = context;
        this.admin = admin;
        setOpaque(false);

        // The "#" column shows the handling order produced by the heap.
        queueTable = new PagedTablePanel<>(COLUMNS, ROW, 50, true);
        queueTable.setColumnWidths(38, 105, 130, 140, 170, 110, 92, 128, 105, 125);
        queueTable.setEmptyMessage("No open complaints.");
        queueTable.onDoubleClick(this::viewDetails);
        allTable.setColumnWidths(120, 125, 125, 160, 110, 92, 128, 100, 128);
        allTable.setEmptyMessage("No complaints match the filters.");
        allTable.onDoubleClick(this::viewDetails);

        tabs.addTab("All Complaints", buildAllTab());
        tabs.addTab("Priority Queue (Binary Heap)", buildQueueTab());
        tabs.addChangeListener(e -> {
            if (!applyingDashboardFilter) {
                refresh();
            }
        });
        dashboardFilterBanner.setOpaque(false);
        dashboardFilterBanner.add(dashboardFilterText, BorderLayout.CENTER);
        dashboardFilterBanner.add(clearDashboardFilter, BorderLayout.EAST);
        clearDashboardFilter.addActionListener(e -> {
            applyDashboardFilter(null);
            refresh();
        });
        dashboardFilterBanner.setVisible(false);

        JButton newButton = UiFactory.button("+ Record Complaint", UiFactory.ButtonStyle.SUCCESS);
        newButton.addActionListener(e -> recordWalkIn());
        JButton detailsButton = UiFactory.secondaryButton("View Details");
        detailsButton.addActionListener(e -> withSelection(this::viewDetails));
        JButton priorityButton = UiFactory.secondaryButton("Set Priority");
        priorityButton.addActionListener(e -> withSelection(this::setPriority));
        JButton assignButton = UiFactory.secondaryButton("Assign Handler");
        assignButton.addActionListener(e -> withSelection(this::assign));
        JButton statusButton = UiFactory.primaryButton("Update Status");
        statusButton.addActionListener(e -> withSelection(this::updateStatus));

        add(tabs, BorderLayout.CENTER);
        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(UiFactory.toolbar(detailsButton, priorityButton, assignButton, statusButton), BorderLayout.WEST);
        actions.add(UiFactory.toolbar(newButton), BorderLayout.EAST);
        add(dashboardFilterBanner, BorderLayout.NORTH);
        add(actions, BorderLayout.SOUTH);
        applyDashboardFilter(initialFilter);
        refresh();
    }

    private JPanel buildAllTab() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.SMALL_GAP));
        panel.setBackground(Theme.BACKGROUND);
        searchField.setColumns(20);
        searchButton.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());
        sortBox.addActionListener(e -> refresh());
        JPanel filters = UiFactory.verticalBox();
        filters.add(UiFactory.toolbar(searchField, UiFactory.secondaryText("Status"), statusFilter,
                UiFactory.secondaryText("Priority"), priorityFilter, UiFactory.secondaryText("Sort"), sortBox));
        filters.add(UiFactory.padded(UiFactory.toolbar(UiFactory.secondaryText("Submitted from"), fromField,
                UiFactory.secondaryText("to"), toField, searchButton, allInfo), 6, 0, 0, 0));
        panel.add(UiFactory.padded(filters, 8, 0, 0, 0), BorderLayout.NORTH);
        panel.add(allTable, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildQueueTab() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.SMALL_GAP));
        panel.setBackground(Theme.BACKGROUND);
        JButton handleNext = UiFactory.button("Handle Next (top of heap)", UiFactory.ButtonStyle.DANGER);
        handleNext.addActionListener(e -> handleNext());
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(queueInfo, BorderLayout.CENTER);
        top.add(UiFactory.toolbar(handleNext), BorderLayout.EAST);
        panel.add(UiFactory.padded(top, 8, 8, 0, 0), BorderLayout.NORTH);
        panel.add(queueTable, BorderLayout.CENTER);
        return panel;
    }

    private static JComboBox<Object> filterBox(Object[] values) {
        Object[] items = new Object[values.length + 1];
        items[0] = ALL;
        System.arraycopy(values, 0, items, 1, values.length);
        return UiFactory.comboBox(items);
    }

    private boolean queueTabSelected() {
        return tabs.getSelectedIndex() == 1;
    }

    @Override
    public void refresh() {
        if (queueTabSelected()) {
            loadQueue();
        } else {
            loadAll();
        }
    }

    private void loadAll() {
        LocalDate from;
        LocalDate to;
        try {
            from = InputValidator.optionalDate(fromField.getText(), "From date");
            to = InputValidator.optionalDate(toField.getText(), "To date");
        } catch (RuntimeException e) {
            UiFactory.showError(this, e);
            return;
        }
        ComplaintStatus status = statusFilter.getSelectedItem() instanceof ComplaintStatus s ? s : null;
        PriorityLevel priority = priorityFilter.getSelectedItem() instanceof PriorityLevel p ? p : null;
        ComplaintService.SortOption sort = (ComplaintService.SortOption) sortBox.getSelectedItem();
        String text = searchField.getText();
        UiFactory.runAsync(searchButton,
                () -> {
                    List<Complaint> records = context.getComplaintService()
                            .listAll(admin, status, priority, text, from, to, sort);
                    return "urgent-open".equals(dashboardFilter)
                            ? records.stream().filter(Complaint::isOpen).toList() : records;
                },
                (List<Complaint> list) -> {
                    allTable.setData(list);
                    allInfo.setText(UiFactory.plural(list.size(), list.size() + " complaint(s)"));
                });
    }

    @Override
    public void applyDashboardFilter(String filter) {
        dashboardFilter = filter;
        boolean urgentOpen = "urgent-open".equals(filter);
        boolean review = "complaints-review".equals(filter);
        applyingDashboardFilter = true;
        try {
            tabs.setSelectedIndex(0);
            statusFilter.setSelectedItem(review ? ComplaintStatus.PENDING : ALL);
            priorityFilter.setSelectedItem(urgentOpen ? PriorityLevel.URGENT : ALL);
        } finally {
            applyingDashboardFilter = false;
        }
        dashboardFilterText.setText(switch (filter == null ? "" : filter) {
            case "urgent-open" -> "Dashboard filter: Urgent and open complaints";
            case "complaints-review" -> "Dashboard filter: Pending complaints awaiting review";
            default -> "";
        });
        dashboardFilterBanner.setVisible(urgentOpen || review);
        revalidate();
    }

    private void loadQueue() {
        UiFactory.runAsync(this, () -> context.getComplaintService().getTriageOrder(admin),
                (List<Complaint> ordered) -> {
                    queueTable.setData(ordered);
                    queueInfo.setText("<html>" + ordered.size() + " open complaints, ordered by the binary heap: "
                            + "<b>Urgent &gt; High &gt; Normal &gt; Low</b>, then oldest first. "
                            + "Insert and extract are O(log n); peek is O(1).</html>");
                });
    }

    private PagedTablePanel<Complaint> activeTable() {
        return queueTabSelected() ? queueTable : allTable;
    }

    private void withSelection(java.util.function.Consumer<Complaint> action) {
        Complaint selected = activeTable().getSelected();
        if (selected == null) {
            UiFactory.showInfo(this, "Please select a complaint in the table first.");
            return;
        }
        action.accept(selected);
    }

    private void handleNext() {
        UiFactory.runAsync(this, () -> context.getComplaintService().peekMostUrgent(admin), top -> {
            if (top == null) {
                UiFactory.showInfo(this, "There are no open complaints.");
            } else {
                updateStatus(top);
            }
        });
    }

    private void viewDetails(Complaint complaint) {
        RecordViewer.complaint(this, context, admin, complaint.getId());
    }

    /** Assigns the complaint to an Admin account (or clears the assignment). */
    private void assign(Complaint complaint) {
        UiFactory.runAsync(this, () -> context.getComplaintService().listHandlers(admin), (List<User> handlers) -> {
            Object[] choices = new Object[handlers.size() + 1];
            choices[0] = "(Not assigned)";
            for (int i = 0; i < handlers.size(); i++) {
                choices[i + 1] = handlers.get(i).getFullName() + " (" + handlers.get(i).getUsername() + ")";
            }
            Object choice = Dialogs.choose(this, "Assign Handler",
                    "Who handles " + complaint.getComplaintCode() + "?", choices, choices[0]);
            if (choice == null) {
                return;
            }
            int index = java.util.Arrays.asList(choices).indexOf(choice);
            Integer userId = index <= 0 ? null : handlers.get(index - 1).getId();
            UiFactory.runAsync(this, () -> context.getComplaintService().assign(admin, complaint.getId(), userId),
                    updated -> {
                        UiFactory.showSuccess(this, complaint.getComplaintCode() + (userId == null
                                ? " is no longer assigned." : " is now handled by " + choice + "."));
                        refresh();
                    });
        });
    }

    private void setPriority(Complaint complaint) {
        if (!complaint.isOpen()) {
            UiFactory.showInfo(this, "The priority of a closed complaint cannot be changed.");
            return;
        }
        PriorityLevel priority = Dialogs.choose(this, "Set Priority",
                "Priority for " + complaint.getComplaintCode() + ": " + complaint.getSubject(),
                PriorityLevel.values(), complaint.getPriority());
        if (priority != null) {
            UiFactory.runAsync(this,
                    () -> context.getComplaintService().setPriority(admin, complaint.getId(), priority),
                    updated -> {
                        UiFactory.showSuccess(this, complaint.getComplaintCode() + " priority set to " + priority + ".");
                        refresh();
                    });
        }
    }

    private void updateStatus(Complaint complaint) {
        List<ComplaintStatus> allowed = complaint.getStatus().next();
        if (allowed.isEmpty()) {
            UiFactory.showInfo(this, complaint.getComplaintCode() + " is already " + complaint.getStatus()
                    + " and can no longer be changed.");
            return;
        }
        StatusUpdateDialog<ComplaintStatus> dialog = new StatusUpdateDialog<>(
                SwingUtilities.getWindowAncestor(this), complaint.getComplaintCode(), complaint.getStatus(),
                allowed, complaint.getAdminRemarks());
        dialog.setVisible(true);
        if (dialog.getChosenStatus() != null) {
            UiFactory.runAsync(this, () -> context.getComplaintService().updateStatus(admin, complaint.getId(),
                    dialog.getChosenStatus(), dialog.getChosenRemarks()), updated -> {
                UiFactory.showSuccess(this, updated.getComplaintCode() + " is now " + updated.getStatus() + ".");
                refresh();
            });
        }
    }

    private void recordWalkIn() {
        ComplaintFormDialog dialog = new ComplaintFormDialog(SwingUtilities.getWindowAncestor(this), context, admin);
        dialog.setVisible(true);
        if (dialog.getSaved() != null) {
            refresh();
        }
    }
}
