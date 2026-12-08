package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.shared.AccountSettingsPanel;
import com.barangayconnect.ui.shared.NotificationsPanel;

/**
 * Main window for Residents. Every page uses the resident's own records only
 * (the services enforce this; the screens never receive other residents' data).
 *
 * <p>Sidebar: the Dashboard under Main Menu, then three collapsible groups (Resident Services,
 * Community and My Account). Only one group is open at a time: opening a group closes the
 * group that was open. Account Settings is not in the sidebar; it opens from the account menu
 * in the upper right.</p>
 */
public class ResidentDashboardFrame extends DashboardShell {

    public static final String HOME = "Dashboard";
    public static final String COMPLAINTS = "File a Complaint";
    public static final String REQUESTS = "Request Service";
    public static final String APPOINTMENTS = "Appointments";
    public static final String EMERGENCY = "Emergency Report";
    public static final String ANNOUNCEMENTS = "Announcements";
    public static final String EVENTS = "Events & Activities";
    public static final String LOST_FOUND = "Lost and Found";
    public static final String FEEDBACK = "Feedback & Suggestions";
    /** The resident's activity history (formerly "My Transactions"). */
    public static final String ACTIVITIES = "My Activities";
    /** @deprecated renamed to {@link #ACTIVITIES}; kept so older references still compile. */
    @Deprecated
    public static final String TRANSACTIONS = ACTIVITIES;
    public static final String NOTIFICATIONS = "Notifications";
    public static final String PROFILE = "My Profile";
    public static final String SETTINGS = "Account Settings";

    public static final String GROUP_SERVICES = "Resident Services";
    public static final String GROUP_COMMUNITY = "Community";
    public static final String GROUP_ACCOUNT = "My Account";

    public ResidentDashboardFrame(AppContext context, User resident) {
        super(context, resident, "BarangayConnect - Resident");
        setAccordionMode(AccordionMode.SINGLE_EXPAND);
        addSection("Main Menu");
        addPage(HOME, Icons.Type.DASHBOARD, () -> new ResidentHomePanel(context, resident, this));
        addGroup(GROUP_SERVICES, Icons.Type.FOLDER_OPEN);
        addPage(COMPLAINTS, Icons.Type.COMPLAINTS, () -> new MyComplaintsPanel(context, resident));
        addPage(REQUESTS, Icons.Type.REQUESTS, () -> new MyRequestsPanel(context, resident));
        addPage(APPOINTMENTS, Icons.Type.CALENDAR, () -> new ResidentAppointmentsPanel(context, resident));
        addPage(EMERGENCY, Icons.Type.EMERGENCY, () -> new EmergencyReportPanel(context, resident));
        addGroup(GROUP_COMMUNITY, Icons.Type.RESIDENTS);
        addPage(ANNOUNCEMENTS, Icons.Type.ANNOUNCEMENT, () -> new AnnouncementsPanel(context, resident));
        addPage(EVENTS, Icons.Type.CALENDAR_CHECK, () -> new EventsPanel(context, resident));
        addPage(LOST_FOUND, Icons.Type.SEARCH, () -> new LostFoundPanel(context, resident));
        addPage(FEEDBACK, Icons.Type.MESSAGE_SQUARE, () -> new FeedbackPanel(context, resident));
        addGroup(GROUP_ACCOUNT, Icons.Type.USER_ROUND);
        addPage(ACTIVITIES, Icons.Type.ACTIVITY, () -> new TransactionsPanel(context, resident));
        addPage(NOTIFICATIONS, Icons.Type.BELL, () -> new NotificationsPanel(context, resident, this));
        addPage(PROFILE, Icons.Type.PROFILE, () -> new ResidentProfilePanel(context, resident, this));
        // Opened from the account menu (upper right), not from the sidebar.
        addAccountMenuPage(SETTINGS, Icons.Type.SETTINGS, () -> new AccountSettingsPanel(context, resident, this));
        setNotificationsPage(NOTIFICATIONS);
        showPage(HOME);
    }

    /**
     * Emergency shortcut of the Dashboard: opens the Emergency Report page and, in the same
     * step, its existing report form (no extra navigation before reporting).
     */
    public void openEmergencyReport() {
        showPage(EMERGENCY);
        if (getPageComponent(EMERGENCY) instanceof EmergencyReportPanel panel) {
            panel.startReport();
        }
    }
}
