package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.shared.AccountSettingsPanel;

/**
 * Main window for Admins: the central management side of BarangayConnect. Every Resident
 * module has a management page here, and both sides use the same services and database.
 *
 * <p>Sidebar: the Overview on top, then four collapsible groups (Resident, Service, Community
 * and System Management). The groups open and close independently, so several can stay open
 * at the same time. Account Settings is not in the sidebar; it opens from the account menu in
 * the upper right. The DSA Demonstration screen is no longer part of the navigation (the data
 * structures and algorithms themselves are still used by the services and covered by tests).</p>
 */
public class AdminDashboardFrame extends DashboardShell {

    public static final String DASHBOARD = "Overview";
    public static final String RESIDENTS = "Residents";
    public static final String ACCOUNTS = "Resident Accounts";
    public static final String PROFILES = "Resident Profile Records";
    public static final String COMPLAINTS = "Complaint Management";
    public static final String REQUESTS = "Service Request Management";
    public static final String APPOINTMENTS = "Appointment Management";
    public static final String EMERGENCIES = "Emergency Reports";
    public static final String ANNOUNCEMENTS = "Announcements";
    public static final String EVENTS = "Events & Activities";
    public static final String LOST_FOUND = "Lost and Found";
    public static final String FEEDBACK = "Feedback & Suggestions";
    public static final String NOTIFICATIONS = "Notifications";
    public static final String REPORTS = "Reports and Analytics";
    public static final String AUDIT = "Audit Trail";
    public static final String SETTINGS = "Account Settings";

    public static final String GROUP_RESIDENTS = "Resident Management";
    public static final String GROUP_SERVICES = "Service Management";
    public static final String GROUP_COMMUNITY = "Community Management";
    public static final String GROUP_SYSTEM = "System Management";

    public AdminDashboardFrame(AppContext context, User admin) {
        super(context, admin, "BarangayConnect - Admin");
        setAccordionMode(AccordionMode.INDEPENDENT);
        addSection("Main Dashboard");
        addPage(DASHBOARD, Icons.Type.DASHBOARD, () -> new AdminHomePanel(context, admin, this));
        addGroup(GROUP_RESIDENTS, Icons.Type.ID_CARD);
        addPage(RESIDENTS, Icons.Type.RESIDENTS, () -> new ResidentManagementPanel(context, admin));
        addPage(ACCOUNTS, Icons.Type.KEY, () -> new ResidentAccountsPanel(context, admin));
        addPage(PROFILES, Icons.Type.PROFILE,
                () -> new ResidentProfileRecordsPanel(context, admin, getCreatingPageFilter()));
        addGroup(GROUP_SERVICES, Icons.Type.BRIEFCASE);
        addPage(COMPLAINTS, Icons.Type.COMPLAINTS,
                () -> new ComplaintManagementPanel(context, admin, getCreatingPageFilter()));
        addPage(REQUESTS, Icons.Type.REQUESTS,
                () -> new ServiceRequestPanel(context, admin, getCreatingPageFilter()));
        addPage(APPOINTMENTS, Icons.Type.CALENDAR,
                () -> new AppointmentManagementPanel(context, admin, getCreatingPageFilter()));
        addPage(EMERGENCIES, Icons.Type.EMERGENCY,
                () -> new EmergencyManagementPanel(context, admin, getCreatingPageFilter()));
        addGroup(GROUP_COMMUNITY, Icons.Type.RESIDENTS);
        addPage(ANNOUNCEMENTS, Icons.Type.ANNOUNCEMENT, () -> new AnnouncementManagementPanel(context, admin));
        addPage(EVENTS, Icons.Type.CALENDAR_CHECK, () -> new EventManagementPanel(context, admin));
        addPage(LOST_FOUND, Icons.Type.SEARCH, () -> new LostFoundManagementPanel(context, admin));
        addPage(FEEDBACK, Icons.Type.MESSAGE_SQUARE,
                () -> new FeedbackManagementPanel(context, admin, getCreatingPageFilter()));
        addGroup(GROUP_SYSTEM, Icons.Type.SLIDERS);
        addPage(NOTIFICATIONS, Icons.Type.BELL, () -> new AdminNotificationsPanel(context, admin, this));
        addPage(REPORTS, Icons.Type.REPORTS, () -> new ReportsPanel(context, admin));
        addPage(AUDIT, Icons.Type.AUDIT, () -> new AuditTrailPanel(context, admin));
        // Opened from the account menu (upper right), not from the sidebar.
        addAccountMenuPage(SETTINGS, Icons.Type.SETTINGS, () -> new AccountSettingsPanel(context, admin, this));
        setNotificationsPage(NOTIFICATIONS);
        // Initial state: the groups with the daily work are open; every group keeps its own state.
        setGroupExpanded(GROUP_SERVICES, true);
        setGroupExpanded(GROUP_COMMUNITY, true);
        showPage(DASHBOARD);
    }

    /** Opens a management module with the matching Overview shortcut filter applied. */
    public void showFilteredPage(String title, String filter) {
        showPage(title, filter);
    }
}
