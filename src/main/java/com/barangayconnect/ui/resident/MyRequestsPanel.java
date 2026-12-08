package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.ServiceType;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ServiceRequestService;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.RecordViewer;
import com.barangayconnect.ui.dialogs.ServiceRequestFormDialog;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;

/**
 * Request Service: "Available Services" (what the barangay offers, with requirements, fee and
 * processing time) and "My Requests" (status tracking, rejection reasons, documents, history).
 */
public class MyRequestsPanel extends JPanel implements DashboardShell.Refreshable {

    private final ListPage<ServiceType> services;
    private final ListPage<ServiceRequest> mine;

    public MyRequestsPanel(AppContext context, User resident) {
        super(new BorderLayout());
        setOpaque(false);

        services = new ListPage<>(new String[]{"Service", "Description", "Requirements", "Fee", "Processing"},
                s -> new Object[]{s.name(), s.description(), s.requirements() == null ? "To be confirmed" : s.requirements(),
                        s.feeText(), s.processingText()}, 25);
        services.command("Request Selected Service", UiFactory.ButtonStyle.SUCCESS, () -> {
            ServiceType chosen = services.table().getSelected();
            openForm(context, resident, chosen);
        });
        services.onOpen(s -> openForm(context, resident, s));
        services.columns(190, 230, 260, 120, 130);
        services.emptyMessage("No services are available at the moment.");
        services.load(() -> context.getServiceRequestService().listAvailableServices(resident));

        mine = new ListPage<>(new String[]{"Request No.", "Service", "Purpose", "Status", "Submitted", "Remarks"},
                s -> new Object[]{s.getRequestCode(), s.getRequestType(), s.getPurpose(), s.getStatus(),
                        s.getSubmittedAt(), s.getAdminRemarks()}, 25);
        JTextField search = mine.search("Request No., service or purpose");
        JComboBox<Object> status = mine.filter("Status", (Object[]) RequestStatus.values());
        mine.command("+ New Request", UiFactory.ButtonStyle.SUCCESS, () -> openForm(context, resident, null));
        mine.action("View Details", UiFactory.ButtonStyle.SECONDARY,
                s -> RecordViewer.request(this, context, resident, s.getId()));
        mine.onOpen(s -> RecordViewer.request(this, context, resident, s.getId()));
        mine.columns(100, 190, 220, 120, 130, 220);
        mine.emptyMessage("You have not submitted any requests.");
        mine.load(() -> context.getServiceRequestService().listMine(resident, ListPage.value(status), search.getText(),
                ServiceRequestService.SortOption.NEWEST));

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BOLD);
        tabs.addTab("My Requests", mine);
        tabs.addTab("Available Services", services);
        add(tabs, BorderLayout.CENTER);
    }

    private void openForm(AppContext context, User resident, ServiceType service) {
        if (!ResidentProfileGuard.ready(this, context, resident)) {
            return;
        }
        ServiceRequestFormDialog dialog = new ServiceRequestFormDialog(SwingUtilities.getWindowAncestor(this),
                context, resident).preselect(service);
        dialog.setVisible(true);
        if (dialog.getSaved() != null) {
            mine.refresh();
        }
    }

    @Override
    public void refresh() {
        services.refresh();
        mine.refresh();
    }
}
