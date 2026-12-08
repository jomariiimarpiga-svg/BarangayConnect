package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.AppointmentStatus;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ComplaintService;
import com.barangayconnect.service.DashboardService.AdminOverview;
import com.barangayconnect.service.DashboardService.AdminSummary;
import com.barangayconnect.service.ServiceRequestService;
import com.barangayconnect.ui.components.Card;
import com.barangayconnect.ui.components.Charts;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.RecordList;
import com.barangayconnect.ui.components.ResponsiveGridLayout;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.components.WrapLayout;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Admin Overview. Every number, chart and list is read from the database each time the page
 * is shown (nothing is fixed or invented).
 *
 * <p>Layout, top to bottom:</p>
 * <ol>
 *   <li><b>Needs attention</b> banner: one clickable chip per pending task (active emergencies,
 *   urgent complaints, complaints waiting for review, requests in the intake queue and the
 *   other existing counters); the chips wrap to new lines on narrow windows.</li>
 *   <li><b>Summary cards</b>: Residents, Complaints, Requests, Appointments, Emergencies.</li>
 *   <li><b>Analytics</b>: complaints donut, service request status bars and "At a Glance".</li>
 *   <li><b>Recent records</b>: complaints, service requests, upcoming appointments and
 *   emergency reports (two cards per row).</li>
 *   <li><b>Activity and actions</b>: the recent activity timeline and the quick actions.</li>
 * </ol>
 *
 * <p>All rows use {@link ResponsiveGridLayout}: cards keep a readable minimum width and move to
 * the next row when the window is narrow, so nothing is clipped, overlapped or scrolled
 * sideways. Clicking a card, chart, row, chip or action opens the matching page or record.</p>
 */
public class AdminHomePanel extends JPanel implements DashboardShell.Refreshable {

    private record HomeData(AdminOverview o, AdminSummary summary, List<Complaint> complaints,
                            List<ServiceRequest> requests, List<Appointment> appointments,
                            List<EmergencyReport> emergencies, List<AuditLog> activity) {
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final AppContext context;
    private final User admin;
    private final AdminDashboardFrame frame;

    private final JPanel attention = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 6));
    private final JLabel attentionIcon = new JLabel();
    private final JLabel attentionTitle = new JLabel(" ");
    private final JLabel attentionHint = new JLabel(" ");
    private final JLabel[] kpiValues = new JLabel[5];
    private final JLabel[] kpiNotes = new JLabel[5];
    private final JLabel[] glanceValues = new JLabel[8];
    private final Charts.Donut complaintChart = new Charts.Donut();
    private final Charts.Bars requestChart = new Charts.Bars();
    private final JLabel complaintTotal = new JLabel(" ");
    private final JLabel requestTotal = new JLabel(" ");
    private final RecordList<Complaint> complaints;
    private final RecordList<ServiceRequest> requests;
    private final RecordList<Appointment> appointments;
    private final RecordList<EmergencyReport> emergencies;
    private final RecordList<AuditLog> activity;

    public AdminHomePanel(AppContext context, User admin, AdminDashboardFrame frame) {
        super(new BorderLayout());
        this.context = context;
        this.admin = admin;
        this.frame = frame;
        setOpaque(false);
        setName("admin.overview");

        complaints = new RecordList<Complaint>(c -> new RecordList.Row(Icons.Type.COMPLAINTS, Theme.WARNING,
                c.isConfidential() ? "Confidential complaint" : c.getSubject(),
                c.getComplaintCode() + "  ·  " + c.getDisplayCategory(), c.getStatus().toString(), null),
                "No complaints yet", Icons.Type.COMPLAINTS)
                .onOpen(c -> RecordViewer.complaint(this, context, admin, c.getId()));
        requests = new RecordList<ServiceRequest>(s -> new RecordList.Row(Icons.Type.REQUESTS, Theme.PRIMARY,
                s.getRequestType(), s.getRequestCode() + "  ·  " + s.getResidentName(), s.getStatus().toString(), null),
                "No service requests yet", Icons.Type.REQUESTS)
                .onOpen(s -> RecordViewer.request(this, context, admin, s.getId()));
        appointments = new RecordList<Appointment>(a -> new RecordList.Row(Icons.Type.CALENDAR, Theme.SUCCESS,
                a.residentName(), a.date().format(DAY) + "  ·  " + a.start().format(TIME), a.status().toString(), null),
                "No upcoming appointments", Icons.Type.CALENDAR)
                .onOpen(a -> RecordViewer.appointment(this, context, admin, a.id()));
        emergencies = new RecordList<EmergencyReport>(e -> new RecordList.Row(Icons.Type.EMERGENCY, Theme.DANGER,
                e.category(), e.code() + "  ·  " + UiFactory.relative(e.submittedAt()), e.status().toString(), null),
                "No emergency reports", Icons.Type.SHIELD)
                .onOpen(e -> RecordViewer.emergency(this, context, admin, e.id()));
        activity = new RecordList<AuditLog>(l -> new RecordList.Row(null, null, describeAction(l.getAction()),
                l.getUsername() + (l.getEntityRef() == null ? "" : "  ·  " + l.getEntityRef()), null,
                UiFactory.relative(l.getCreatedAt())), "No activity yet", Icons.Type.CLOCK)
                .timeline().timelineColor(l -> actionColor(l.getAction()));

        JPanel column = UiFactory.verticalBox();
        column.add(buildAttention());
        column.add(Box.createVerticalStrut(Theme.SPACE_XL - 4));
        column.add(sectionTitle("Summary"));
        column.add(buildKpis());
        column.add(Box.createVerticalStrut(Theme.SPACE_XL));
        column.add(sectionTitle("Analytics"));
        column.add(grid(3, 300,
                chartCard("Complaints", "By status, all records", complaintChart, complaintTotal,
                        AdminDashboardFrame.COMPLAINTS),
                chartCard("Service Requests", "By status, all records", requestChart, requestTotal,
                        AdminDashboardFrame.REQUESTS),
                buildGlance()));
        column.add(Box.createVerticalStrut(Theme.SPACE_XL));
        column.add(sectionTitle("Recent Records"));
        column.add(grid(2, 380,
                listCard("Recent Complaints", "Latest five, newest first", complaints, AdminDashboardFrame.COMPLAINTS),
                listCard("Recent Service Requests", "Latest five, newest first", requests,
                        AdminDashboardFrame.REQUESTS),
                listCard("Upcoming Appointments", "From today onward", appointments, AdminDashboardFrame.APPOINTMENTS),
                listCard("Emergency Reports", "Latest five reports", emergencies, AdminDashboardFrame.EMERGENCIES)));
        column.add(Box.createVerticalStrut(Theme.SPACE_XL));
        column.add(sectionTitle("Activity and Actions"));
        column.add(grid(2, 380,
                listCard("Recent Activities", "From the audit trail", activity, AdminDashboardFrame.AUDIT),
                buildQuickActions()));
        column.add(Box.createVerticalStrut(Theme.SPACE_SM));

        JPanel holder = new WidthTrackingPanel();
        holder.setOpaque(false);
        holder.add(column, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(holder, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll, BorderLayout.CENTER);
        refresh();
    }

    // ------------------------------------------------------------------ sections

    private JComponent buildAttention() {
        Card card = new Card(new BorderLayout(18, 0), 0, Theme.RADIUS_LG);
        card.setName("admin.attention");
        card.setPadding(14, 18, 14, 18);
        JPanel left = new JPanel(new BorderLayout(12, 0));
        left.setOpaque(false);
        attentionIcon.setVerticalAlignment(SwingConstants.TOP);
        left.add(attentionIcon, BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        attentionTitle.setFont(Theme.FONT_HEADING);
        attentionTitle.setForeground(Theme.TEXT);
        attentionHint.setFont(Theme.FONT_SMALL);
        attentionHint.setForeground(Theme.GRAY_500);
        text.add(attentionTitle);
        text.add(Box.createVerticalStrut(2));
        text.add(attentionHint);
        left.add(text, BorderLayout.CENTER);
        left.setPreferredSize(new Dimension(230, left.getPreferredSize().height));
        card.add(left, BorderLayout.WEST);
        attention.setOpaque(false);
        card.add(attention, BorderLayout.CENTER);
        card.setAlignmentX(LEFT_ALIGNMENT);
        return card;
    }

    private JComponent buildKpis() {
        Object[][] kpis = {
                {"Residents", Icons.Type.RESIDENTS, Theme.NAVY_LIGHT, AdminDashboardFrame.RESIDENTS},
                {"Complaints", Icons.Type.COMPLAINTS, Theme.WARNING, AdminDashboardFrame.COMPLAINTS},
                {"Requests", Icons.Type.REQUESTS, Theme.PRIMARY, AdminDashboardFrame.REQUESTS},
                {"Appointments", Icons.Type.CALENDAR, Theme.SUCCESS, AdminDashboardFrame.APPOINTMENTS},
                {"Emergencies", Icons.Type.EMERGENCY, Theme.DANGER, AdminDashboardFrame.EMERGENCIES}};
        JComponent[] cards = new JComponent[kpis.length];
        for (int i = 0; i < kpis.length; i++) {
            kpiValues[i] = new JLabel("–");
            kpiNotes[i] = UiFactory.label(" ", Theme.FONT_SMALL, Theme.GRAY_500);
            String page = (String) kpis[i][3];
            Card card = kpiCard((String) kpis[i][0], kpiValues[i], kpiNotes[i], (Color) kpis[i][2],
                    (Icons.Type) kpis[i][1]);
            card.setName("kpi." + kpis[i][0]);
            cards[i] = UiFactory.clickable(card, "Open " + page, () -> frame.showPage(page));
        }
        return grid(5, 148, cards);
    }

    /** Summary card: caption and icon on top, the large figure, then a one-line explanation. */
    private static Card kpiCard(String title, JLabel value, JLabel note, Color color, Icons.Type icon) {
        Card card = new Card(new BorderLayout(0, 6), 0, Theme.RADIUS_LG);
        card.setPadding(16, 16, 16, 14);
        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.setOpaque(false);
        JLabel caption = UiFactory.label(title, Theme.FONT_SMALL_BOLD, Theme.GRAY_600);
        caption.setMinimumSize(new Dimension(0, 0));
        top.add(caption, BorderLayout.CENTER);
        top.add(new JLabel(Icons.chip(icon, 30, color)), BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);
        value.setFont(Theme.FONT_STAT.deriveFont(30f));
        value.setForeground(Theme.TEXT);
        JPanel bottom = UiFactory.verticalBox();
        bottom.add(value);
        bottom.add(Box.createVerticalStrut(2));
        note.setMinimumSize(new Dimension(0, 0));
        bottom.add(note);
        card.add(bottom, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildGlance() {
        Object[][] items = {
                {"Pending complaints", Theme.WARNING, AdminDashboardFrame.COMPLAINTS},
                {"Under review", Theme.WARNING, AdminDashboardFrame.COMPLAINTS},
                {"Resolved complaints", Theme.SUCCESS, AdminDashboardFrame.COMPLAINTS},
                {"Pending requests", Theme.PRIMARY, AdminDashboardFrame.REQUESTS},
                {"Published announcements", Theme.NAVY_LIGHT, AdminDashboardFrame.ANNOUNCEMENTS},
                {"Upcoming events", Theme.SUCCESS, AdminDashboardFrame.EVENTS},
                {"Feedback to review", Theme.VIOLET, AdminDashboardFrame.FEEDBACK},
                {"Unresolved lost and found", Theme.TEAL, AdminDashboardFrame.LOST_FOUND}};
        JPanel list = new JPanel(new GridLayout(0, 1, 0, 0));
        list.setOpaque(false);
        for (int i = 0; i < items.length; i++) {
            glanceValues[i] = UiFactory.label("–", Theme.FONT_BOLD, Theme.TEXT);
            glanceValues[i].setHorizontalAlignment(SwingConstants.RIGHT);
            Color color = (Color) items[i][1];
            String page = (String) items[i][2];
            boolean last = i == items.length - 1;
            JPanel line = new JPanel(new BorderLayout(10, 0)) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(color);
                    g2.fillOval(4, getHeight() / 2 - 4, 8, 8);
                    if (!last) {
                        g2.setColor(Theme.GRAY_100);
                        g2.fillRect(0, getHeight() - 1, getWidth(), 1);
                    }
                    g2.dispose();
                }
            };
            line.setOpaque(false);
            line.setBorder(BorderFactory.createEmptyBorder(6, 22, 6, 4));
            JLabel label = UiFactory.label((String) items[i][0], Theme.FONT, Theme.GRAY_700);
            label.setMinimumSize(new Dimension(0, 0));
            line.add(label, BorderLayout.CENTER);
            line.add(glanceValues[i], BorderLayout.EAST);
            list.add(UiFactory.clickable(line, "Open " + page, () -> frame.showPage(page)));
        }
        return sectionCard("At a Glance", "Figures that need follow-up", list, null);
    }

    private JComponent buildQuickActions() {
        Object[][] actions = {
                {"Accept Service Requests", "Review the intake queue", Icons.Type.REQUESTS, Theme.PRIMARY,
                        AdminDashboardFrame.REQUESTS},
                {"Handle Complaints", "Review and update status", Icons.Type.COMPLAINTS, Theme.WARNING,
                        AdminDashboardFrame.COMPLAINTS},
                {"Appointment Schedules", "Slots and bookings", Icons.Type.CALENDAR, Theme.SUCCESS,
                        AdminDashboardFrame.APPOINTMENTS},
                {"Publish Announcement", "Inform all residents", Icons.Type.ANNOUNCEMENT, Theme.NAVY_LIGHT,
                        AdminDashboardFrame.ANNOUNCEMENTS},
                {"Message Residents", "Send a notification", Icons.Type.SEND, Theme.TEAL,
                        AdminDashboardFrame.NOTIFICATIONS},
                {"Generate Reports", "Summaries and exports", Icons.Type.REPORTS, Theme.VIOLET,
                        AdminDashboardFrame.REPORTS}};
        // Two equal columns: every action button has the same size.
        JPanel list = new JPanel(new GridLayout(0, 2, Theme.SPACE_SM + 2, Theme.SPACE_SM + 2));
        list.setOpaque(false);
        for (Object[] action : actions) {
            list.add(actionButton((String) action[0], (String) action[1], (Icons.Type) action[2], (Color) action[3],
                    (String) action[4]));
        }
        // Kept at their natural height (top of the card) when the row is taller than the buttons.
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(list, BorderLayout.NORTH);
        return sectionCard("Quick Actions", "Common administrative tasks", top, null);
    }

    private JComponent actionButton(String title, String subtitle, Icons.Type icon, Color color, String page) {
        JButton button = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean hover = getModel().isRollover();
                g2.setColor(getModel().isPressed() ? Theme.GRAY_100 : hover ? Theme.GRAY_50 : Theme.SURFACE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.RADIUS * 2, Theme.RADIUS * 2);
                g2.setColor(hover ? Theme.tint(color, 0.45) : Theme.BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.RADIUS * 2, Theme.RADIUS * 2);
                if (isFocusOwner()) {
                    g2.setColor(Theme.tint(Theme.PRIMARY, 0.5));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, Theme.RADIUS * 2 - 2, Theme.RADIUS * 2 - 2);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        button.setName("action." + title);
        button.setLayout(new BorderLayout(10, 0));
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setOpaque(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 10));
        button.add(new JLabel(Icons.chip(icon, 32, color)), BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        JLabel t = UiFactory.label(title, Theme.FONT_BOLD, Theme.TEXT);
        JLabel s = UiFactory.label(subtitle, Theme.FONT_SMALL, Theme.GRAY_500);
        t.setMinimumSize(new Dimension(0, 0));
        s.setMinimumSize(new Dimension(0, 0));
        text.add(t);
        text.add(s);
        text.setMinimumSize(new Dimension(0, 0));
        JPanel textHolder = new JPanel(new java.awt.GridBagLayout());
        textHolder.setOpaque(false);
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.weightx = 1;
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        textHolder.add(text, c);
        textHolder.setMinimumSize(new Dimension(0, 0));
        button.add(textHolder, BorderLayout.CENTER);
        button.setToolTipText(title + " – opens " + page);
        button.getAccessibleContext().setAccessibleName(title);
        button.addActionListener(e -> frame.showPage(page));
        return button;
    }

    // ------------------------------------------------------------------ layout helpers

    private static JComponent sectionTitle(String text) {
        JLabel label = UiFactory.overline(text);
        label.setBorder(BorderFactory.createEmptyBorder(0, 2, Theme.SPACE_SM + 2, 0));
        label.setAlignmentX(LEFT_ALIGNMENT);
        label.setMaximumSize(new Dimension(Integer.MAX_VALUE, label.getPreferredSize().height));
        return label;
    }

    private static JComponent grid(int maxColumns, int minWidth, JComponent... cards) {
        JPanel row = new JPanel(new ResponsiveGridLayout(maxColumns, minWidth, Theme.GAP, Theme.GAP));
        row.setOpaque(false);
        for (JComponent card : cards) {
            row.add(card);
        }
        row.setAlignmentX(LEFT_ALIGNMENT);
        return row;
    }

    private JComponent chartCard(String title, String subtitle, JComponent chart, JLabel total, String page) {
        JPanel holder = new JPanel(new BorderLayout(0, 6));
        holder.setOpaque(false);
        chart.setPreferredSize(new Dimension(280, 200));
        holder.add(chart, BorderLayout.CENTER);
        total.setFont(Theme.FONT_SMALL);
        total.setForeground(Theme.GRAY_500);
        total.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.GRAY_100),
                BorderFactory.createEmptyBorder(8, 0, 0, 0)));
        holder.add(total, BorderLayout.SOUTH);
        return sectionCard(title, subtitle, holder, page);
    }

    private JComponent listCard(String title, String subtitle, JComponent list, String page) {
        list.setPreferredSize(new Dimension(320, 290));
        return sectionCard(title, subtitle, list, page);
    }

    private JComponent sectionCard(String title, String subtitle, JComponent body, String page) {
        Card card = new Card(new BorderLayout(0, 12), 0, Theme.RADIUS_LG);
        card.setName("card." + title);
        card.setPadding(16, 18, 16, 18);
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JPanel titles = UiFactory.verticalBox();
        titles.add(UiFactory.heading(title));
        if (subtitle != null) {
            titles.add(Box.createVerticalStrut(2));
            titles.add(UiFactory.secondaryText(subtitle));
        }
        titles.setMinimumSize(new Dimension(0, 0)); // shrinks instead of covering "View all"
        header.add(titles, BorderLayout.CENTER);
        if (page != null) {
            JButton open = UiFactory.linkButton("View all");
            open.setName("viewAll." + title);
            open.setIcon(Icons.get(Icons.Type.CHEVRON_RIGHT, 14, Theme.PRIMARY));
            open.setHorizontalTextPosition(JButton.LEFT);
            open.setToolTipText("Open " + page);
            open.addActionListener(e -> frame.showPage(page));
            JPanel openHolder = new JPanel(new java.awt.GridBagLayout());
            openHolder.setOpaque(false);
            openHolder.add(open);
            header.add(openHolder, BorderLayout.EAST);
        }
        card.add(header, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    /** Grows vertically in the scroll pane but always fits the window width (no horizontal scrolling). */
    private static final class WidthTrackingPanel extends JPanel implements javax.swing.Scrollable {
        WidthTrackingPanel() {
            super(new BorderLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return visible.height - 32;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    // ------------------------------------------------------------------ data

    @Override
    public void refresh() {
        UiFactory.runAsync(this, () -> new HomeData(
                context.getDashboardService().getAdminOverview(admin),
                context.getDashboardService().getAdminSummary(admin),
                context.getComplaintService().listAll(admin, null, null, null, null, null,
                        ComplaintService.SortOption.NEWEST).stream().limit(5).toList(),
                context.getServiceRequestService().listAll(admin, null, null, null, null,
                        ServiceRequestService.SortOption.NEWEST).stream().limit(5).toList(),
                context.getAppointmentService().listUpcoming(admin).stream().limit(5).toList(),
                context.getEmergencyReportService().listAll(admin, null, null, null, null).stream().limit(5).toList(),
                context.getDashboardService().getRecentActivity(admin, 6)), this::show);
    }

    private void show(HomeData d) {
        AdminOverview o = d.o();
        int[] kpi = {o.registeredResidents(), o.totalComplaints(), o.totalRequests(), o.upcomingAppointments(),
                o.activeEmergencies()};
        String[] notes = {
                o.incompleteProfiles() + " incomplete",
                o.pendingComplaints() + " pending",
                o.pendingRequests() + " in intake queue",
                "From today onward",
                o.activeEmergencies() == 0 ? "No active reports" : "Active reports"};
        for (int i = 0; i < kpi.length; i++) {
            kpiValues[i].setText(String.format("%,d", kpi[i]));
            kpiNotes[i].setText(notes[i]);
            kpiNotes[i].setToolTipText(notes[i]);
        }
        kpiValues[4].setForeground(o.activeEmergencies() > 0 ? Theme.DANGER : Theme.TEXT);
        int[] glance = {o.pendingComplaints(), o.underReviewComplaints(), o.resolvedComplaints(), o.pendingRequests(),
                o.publishedAnnouncements(), o.upcomingEvents(), o.pendingFeedback(), o.unresolvedLostFound()};
        for (int i = 0; i < glance.length; i++) {
            glanceValues[i].setText(String.format("%,d", glance[i]));
        }
        complaintChart.setData(Charts.slices(d.summary().complaintsByStatus()), "Complaints");
        requestChart.setData(Charts.slices(d.summary().requestsByStatus()));
        complaintTotal.setText(UiFactory.plural(o.totalComplaints(),
                String.format("%,d complaint record(s) in total", o.totalComplaints())));
        requestTotal.setText(UiFactory.plural(o.totalRequests(),
                String.format("%,d service request record(s) in total", o.totalRequests())));

        long pendingAppointments = d.appointments().stream().filter(a -> a.status() == AppointmentStatus.PENDING).count();
        Object[][] tasks = {
                {o.activeEmergencies(), "active emergency report(s)", Theme.DANGER, Icons.Type.EMERGENCY,
                        AdminDashboardFrame.EMERGENCIES},
                {o.urgentComplaints(), "urgent open complaint(s)", Theme.DANGER, Icons.Type.ALERT_CIRCLE,
                        AdminDashboardFrame.COMPLAINTS},
                {o.pendingComplaints(), "complaint(s) waiting for review", Theme.WARNING, Icons.Type.COMPLAINTS,
                        AdminDashboardFrame.COMPLAINTS},
                {o.pendingRequests(), "request(s) in the intake queue", Theme.PRIMARY, Icons.Type.REQUESTS,
                        AdminDashboardFrame.REQUESTS},
                {(int) pendingAppointments, "appointment(s) to approve", Theme.SUCCESS, Icons.Type.CALENDAR,
                        AdminDashboardFrame.APPOINTMENTS},
                {o.pendingFeedback(), "feedback to review", Theme.VIOLET, Icons.Type.MESSAGE_SQUARE,
                        AdminDashboardFrame.FEEDBACK},
                {o.incompleteProfiles(), "incomplete resident profile(s)", Theme.GRAY_500, Icons.Type.PROFILE,
                        AdminDashboardFrame.PROFILES}};
        attention.removeAll();
        int shown = 0;
        boolean critical = false;
        for (Object[] task : tasks) {
            int count = (int) task[0];
            if (count > 0) {
                shown++;
                critical |= task[2] == Theme.DANGER;
                attention.add(attentionChip(count, UiFactory.plural(count, (String) task[1]), (Color) task[2], (Icons.Type) task[3],
                        (String) task[4]));
            }
        }
        Color tone = shown == 0 ? Theme.SUCCESS : critical ? Theme.DANGER : Theme.WARNING;
        attentionIcon.setIcon(Icons.chip(shown == 0 ? Icons.Type.CHECK_CIRCLE : Icons.Type.BELL, 40, tone));
        attentionTitle.setText(shown == 0 ? "Everything is up to date" : "Needs attention");
        attentionHint.setText(shown == 0 ? "No pending tasks right now." : UiFactory.plural(shown, shown + " item(s)  ·  click one to open it"));
        attention.revalidate();
        attention.repaint();

        complaints.setData(d.complaints());
        requests.setData(d.requests());
        appointments.setData(d.appointments());
        emergencies.setData(d.emergencies());
        activity.setData(d.activity());
    }

    /** Pill with the module icon, the count and what it counts; opens the module. */
    private JComponent attentionChip(int count, String text, Color color, Icons.Type icon, String page) {
        Color ink = Theme.ink(color, 0.3);
        JButton chip = new JButton("<html><b>" + String.format("%,d", count) + "</b>&nbsp;" + text + "</html>") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.tint(color, getModel().isRollover() ? 0.16 : 0.09));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.setColor(Theme.tint(color, getModel().isRollover() ? 0.45 : 0.25));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        chip.setName("attention." + page);
        chip.setIcon(Icons.get(icon, 15, color));
        chip.setIconTextGap(7);
        chip.setFont(Theme.FONT_SMALL);
        chip.setForeground(ink);
        chip.setContentAreaFilled(false);
        chip.setBorderPainted(false);
        chip.setFocusPainted(false);
        chip.setOpaque(false);
        chip.setRolloverEnabled(true);
        chip.setBorder(BorderFactory.createEmptyBorder(6, 11, 6, 13));
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.setToolTipText("Open " + page);
        chip.addActionListener(e -> frame.showPage(page));
        return chip;
    }

    /** Readable label of an audit action: "EMERGENCY_CREATE" becomes "Emergency report created". */
    static String describeAction(String action) {
        if (action == null || action.isBlank()) {
            return "Activity";
        }
        String a = action.toUpperCase(Locale.ROOT);
        switch (a) {
            case "LOGIN":
                return "Signed in";
            case "LOGOUT":
                return "Signed out";
            case "LOGIN_FAILED":
                return "Failed sign-in attempt";
            case "REGISTER":
                return "New resident registered";
            case "PASSWORD_CHANGE":
                return "Password changed";
            case "PASSWORD_RESET":
                return "Password reset";
            case "CONFIDENTIAL_VIEW":
                return "Confidential complaint viewed";
            case "REQUEST_ACCEPT":
                return "Service request accepted";
            case "NOTIFICATION_SEND":
                return "Message sent to residents";
            case "REPORT_GENERATE":
                return "Report generated";
            case "FILE_UPLOAD":
                return "File uploaded";
            default:
                break;
        }
        String[][] verbs = {{"_CREATE", "created"}, {"_STATUS", "status updated"}, {"_UPDATE", "updated"},
                {"_SAVE", "saved"}, {"_DELETE", "deleted"}, {"_ACTIVATE", "activated"},
                {"_DEACTIVATE", "deactivated"}, {"_PHOTO", "photo changed"}};
        for (String[] verb : verbs) {
            if (a.endsWith(verb[0]) && a.length() > verb[0].length()) {
                return subject(a.substring(0, a.length() - verb[0].length())) + " " + verb[1];
            }
        }
        String text = a.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String subject(String module) {
        return switch (module) {
            case "EMERGENCY" -> "Emergency report";
            case "REQUEST" -> "Service request";
            case "LOST_FOUND" -> "Lost and found report";
            case "SERVICE_TYPE" -> "Service type";
            case "SLOT" -> "Appointment slot";
            case "SETTINGS" -> "Settings";
            default -> {
                String text = module.toLowerCase(Locale.ROOT).replace('_', ' ');
                yield Character.toUpperCase(text.charAt(0)) + text.substring(1);
            }
        };
    }

    /** Timeline dot color of an audit action. */
    static Color actionColor(String action) {
        String a = action == null ? "" : action.toUpperCase(Locale.ROOT);
        if (a.contains("FAILED") || a.contains("DELETE") || a.startsWith("EMERGENCY")) {
            return Theme.DANGER;
        }
        if (a.equals("LOGIN") || a.equals("REGISTER") || a.endsWith("_CREATE")) {
            return Theme.SUCCESS;
        }
        if (a.equals("LOGOUT")) {
            return Theme.GRAY_400;
        }
        if (a.endsWith("_STATUS") || a.endsWith("_ACCEPT")) {
            return Theme.WARNING;
        }
        return Theme.PRIMARY;
    }
}
