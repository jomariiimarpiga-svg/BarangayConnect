package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ServiceRequestService;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.PagedTablePanel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.RecordViewer;
import com.barangayconnect.ui.dialogs.ServiceRequestFormDialog;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Admin page for service requests, with two views:
 * <ul>
 *   <li><b>All Requests</b> - filter, sort (Merge Sort) and find a request by its
 *       exact number (Binary Search on a list sorted by request number).</li>
 *   <li><b>Intake Queue</b> - newly submitted requests in FIFO order (circular
 *       queue). "Accept Next" always dequeues the oldest one and marks it Pending.</li>
 * </ul>
 */
public class ServiceRequestPanel extends JPanel
        implements DashboardShell.Refreshable, DashboardShell.DashboardFilterable {

    private static final String ALL = "All";
    private static final String[] COLUMNS =
            {"Request No.", "Resident", "Request Type", "Purpose", "Status", "Submitted"};
    private static final Function<ServiceRequest, Object[]> ROW = s -> new Object[]{s.getRequestCode(),
            s.getResidentName(), s.getRequestType(), s.getPurpose(), s.getStatus(), s.getSubmittedAt()};

    private final AppContext context;
    private final User admin;

    private final JTextField searchField = UiFactory.textField("Search requests");
    private final JComboBox<Object> statusFilter;
    private final JTextField fromField = UiFactory.dateField();
    private final JTextField toField = UiFactory.dateField();
    private final JComboBox<ServiceRequestService.SortOption> sortBox =
            UiFactory.comboBox(ServiceRequestService.SortOption.values());
    private final JButton searchButton = UiFactory.primaryButton("Search");
    private final JTextField codeField = UiFactory.textField("SR-000123");
    private final JButton findButton = UiFactory.secondaryButton("Find (Binary Search)");
    private final JLabel allInfo = UiFactory.secondaryText(" ");
    private final JLabel queueInfo = UiFactory.secondaryText(" ");
    private final PagedTablePanel<ServiceRequest> allTable = new PagedTablePanel<>(COLUMNS, ROW, 50);
    private final PagedTablePanel<ServiceRequest> queueTable = new PagedTablePanel<>(COLUMNS, ROW, 50, true);
    private final JButton acceptButton = UiFactory.button("Accept Next Request (dequeue)", UiFactory.ButtonStyle.SUCCESS);
    private final JTabbedPane tabs = new JTabbedPane();
    private final JPanel dashboardFilterBanner = new JPanel(new BorderLayout());
    private final JLabel dashboardFilterText = UiFactory.secondaryText(" ");
    private final JButton clearDashboardFilter = UiFactory.linkButton("Clear dashboard filter");
    private boolean applyingDashboardFilter;

    public ServiceRequestPanel(AppContext context, User admin) {
        this(context, admin, null);
    }

    public ServiceRequestPanel(AppContext context, User admin, String initialFilter) {
        super(new BorderLayout(0, Theme.SMALL_GAP));
        this.context = context;
        this.admin = admin;
        setOpaque(false);

        Object[] statusItems = new Object[RequestStatus.values().length + 1];
        statusItems[0] = ALL;
        System.arraycopy(RequestStatus.values(), 0, statusItems, 1, RequestStatus.values().length);
        statusFilter = UiFactory.comboBox(statusItems);

        allTable.setColumnWidths(100, 180, 190, 220, 100, 120);
        allTable.setEmptyMessage("No service requests match the filters.");
        allTable.onDoubleClick(this::viewDetails);
        queueTable.setColumnWidths(40, 100, 180, 190, 220, 100, 120);
        queueTable.setEmptyMessage("The intake queue is empty. All new requests have been accepted.");
        queueTable.onDoubleClick(this::viewDetails);

        tabs.addTab("All Requests", buildAllTab());
        tabs.addTab("Intake Queue (FIFO)", buildQueueTab());
        tabs.addTab("Services", new ServiceCatalogPanel(context, admin));
        if ("intake-pending".equals(initialFilter)) {
            tabs.setSelectedIndex(1);
        }
        tabs.addChangeListener(e -> {
            if (!applyingDashboardFilter) {
                refresh();
            }
        });

        dashboardFilterBanner.setOpaque(false);
        dashboardFilterBanner.add(dashboardFilterText, BorderLayout.CENTER);
        dashboardFilterBanner.add(clearDashboardFilter, BorderLayout.EAST);
        dashboardFilterBanner.setVisible("intake-pending".equals(initialFilter));
        dashboardFilterText.setText("Dashboard filter: Pending service requests in the FIFO intake queue");
        clearDashboardFilter.addActionListener(e -> {
            applyDashboardFilter(null);
            refresh();
        });
        JButton newButton = UiFactory.button("+ Record Request", UiFactory.ButtonStyle.SUCCESS);
        newButton.addActionListener(e -> recordWalkIn());
        JButton detailsButton = UiFactory.secondaryButton("View Details");
        detailsButton.addActionListener(e -> withSelection(this::viewDetails));
        JButton statusButton = UiFactory.primaryButton("Update Status");
        statusButton.addActionListener(e -> withSelection(this::updateStatus));

        add(dashboardFilterBanner, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.add(UiFactory.toolbar(detailsButton, statusButton), BorderLayout.WEST);
        actions.add(UiFactory.toolbar(newButton), BorderLayout.EAST);
        add(actions, BorderLayout.SOUTH);
        refresh();
    }

    private JPanel buildAllTab() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.SMALL_GAP));
        panel.setBackground(Theme.BACKGROUND);
        searchField.setColumns(20);
        codeField.setColumns(9);
        searchButton.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());
        sortBox.addActionListener(e -> refresh());
        findButton.addActionListener(e -> findByCode());
        codeField.addActionListener(e -> findByCode());

        JPanel filters = UiFactory.verticalBox();
        filters.add(UiFactory.toolbar(searchField, UiFactory.secondaryText("Status"), statusFilter,
                UiFactory.secondaryText("Sort"), sortBox, UiFactory.secondaryText("|  Request No."),
                codeField, findButton));
        filters.add(UiFactory.padded(UiFactory.toolbar(UiFactory.secondaryText("Submitted from"), fromField,
                UiFactory.secondaryText("to"), toField, searchButton, allInfo), 6, 0, 0, 0));
        panel.add(UiFactory.padded(filters, 8, 0, 0, 0), BorderLayout.NORTH);
        panel.add(allTable, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildQueueTab() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.SMALL_GAP));
        panel.setBackground(Theme.BACKGROUND);
        acceptButton.addActionListener(e -> acceptNext());
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(queueInfo, BorderLayout.CENTER);
        top.add(UiFactory.toolbar(acceptButton), BorderLayout.EAST);
        panel.add(UiFactory.padded(top, 8, 8, 0, 0), BorderLayout.NORTH);
        panel.add(queueTable, BorderLayout.CENTER);
        return panel;
    }

    @Override
    public void refresh() {
        if (tabs.getSelectedIndex() == 1) {
            loadQueue();
        } else if (tabs.getSelectedIndex() == 0) {
            loadAll();
        } else if (tabs.getSelectedComponent() instanceof DashboardShell.Refreshable page) {
            page.refresh();
        }
    }

    @Override
    public void applyDashboardFilter(String filter) {
        applyingDashboardFilter = true;
        try {
            if ("intake-pending".equals(filter)) {
                tabs.setSelectedIndex(1);
                dashboardFilterText.setText(
                        "Dashboard filter: Pending service requests in the FIFO intake queue");
            } else {
                tabs.setSelectedIndex(0);
                dashboardFilterText.setText(" ");
            }
            dashboardFilterBanner.setVisible("intake-pending".equals(filter));
        } finally {
            applyingDashboardFilter = false;
        }
        revalidate();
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
        RequestStatus status = statusFilter.getSelectedItem() instanceof RequestStatus s ? s : null;
        ServiceRequestService.SortOption sort = (ServiceRequestService.SortOption) sortBox.getSelectedItem();
        String text = searchField.getText();
        UiFactory.runAsync(searchButton,
                () -> context.getServiceRequestService().listAll(admin, status, text, from, to, sort),
                (List<ServiceRequest> list) -> {
                    allTable.setData(list);
                    allInfo.setText(UiFactory.plural(list.size(), list.size() + " request(s)") + ", sorted with Merge Sort by " + sort);
                });
    }

    private void loadQueue() {
        UiFactory.runAsync(acceptButton, () -> {
            context.getServiceRequestService().rebuildIntakeQueue(admin);
            return context.getServiceRequestService().getIntakeQueue(admin);
        }, (List<ServiceRequest> queue) -> {
            queueTable.setData(queue);
            queueInfo.setText("<html>" + UiFactory.plural(queue.size(), queue.size() + " request(s) waiting.") + " Row #1 is the <b>front</b> "
                    + "(oldest); new submissions join the <b>rear</b>. Enqueue and dequeue are O(1).</html>");
        });
    }

    private void acceptNext() {
        UiFactory.runAsync(acceptButton, () -> context.getServiceRequestService().acceptNextRequest(admin),
                (Optional<ServiceRequest> accepted) -> {
                    if (accepted.isEmpty()) {
                        UiFactory.showInfo(this, "The intake queue is empty.");
                    } else {
                        ServiceRequest s = accepted.get();
                        UiFactory.showSuccess(this, s.getRequestCode() + " (" + s.getRequestType() + " for "
                                + s.getResidentName() + ") was accepted and is now Under Review.");
                    }
                    queueTable.setData(context.getServiceRequestService().getIntakeQueue(admin));
                    queueInfo.setText(UiFactory.plural(queueTable.getData().size(),
                            queueTable.getData().size() + " request(s) waiting."));
                });
    }

    private void findByCode() {
        String code = codeField.getText();
        List<String> trace = new ArrayList<>();
        UiFactory.runAsync(findButton, () -> context.getServiceRequestService().findByCode(admin, code, trace),
                (Optional<ServiceRequest> found) -> {
                    allTable.setData(found.map(List::of).orElse(List.of()));
                    allInfo.setText(found.isPresent()
                            ? "Found " + found.get().getRequestCode() + " with Binary Search in "
                            + UiFactory.plural(trace.size(), trace.size() + " comparison(s).")
                            : "Request " + code.trim() + " not found ("
                            + UiFactory.plural(trace.size(), trace.size() + " comparison(s).)"));
                });
    }

    private void withSelection(java.util.function.Consumer<ServiceRequest> action) {
        PagedTablePanel<ServiceRequest> table = tabs.getSelectedIndex() == 1 ? queueTable : allTable;
        ServiceRequest selected = table.getSelected();
        if (selected == null) {
            UiFactory.showInfo(this, "Please select a request in the table first.");
            return;
        }
        action.accept(selected);
    }

    private void viewDetails(ServiceRequest request) {
        RecordViewer.request(this, context, admin, request.getId());
    }

    private void updateStatus(ServiceRequest request) {
        List<RequestStatus> allowed = request.getStatus().next();
        if (allowed.isEmpty()) {
            UiFactory.showInfo(this, request.getRequestCode() + " is already " + request.getStatus()
                    + " and can no longer be changed.");
            return;
        }
        StatusUpdateDialog<RequestStatus> dialog = new StatusUpdateDialog<>(SwingUtilities.getWindowAncestor(this),
                request.getRequestCode(), request.getStatus(), allowed, request.getAdminRemarks());
        dialog.setVisible(true);
        if (dialog.getChosenStatus() != null) {
            UiFactory.runAsync(this, () -> context.getServiceRequestService().updateStatus(admin, request.getId(),
                    dialog.getChosenStatus(), dialog.getChosenRemarks()), updated -> {
                UiFactory.showSuccess(this, updated.getRequestCode() + " is now " + updated.getStatus() + ".");
                refresh();
            });
        }
    }

    private void recordWalkIn() {
        ServiceRequestFormDialog dialog = new ServiceRequestFormDialog(SwingUtilities.getWindowAncestor(this),
                context, admin);
        dialog.setVisible(true);
        if (dialog.getSaved() != null) {
            refresh();
        }
    }
}
