package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.User;
import com.barangayconnect.service.DashboardDateRange;
import com.barangayconnect.service.DashboardService.AdminAnalytics;
import com.barangayconnect.service.DashboardService.AdminMetrics;
import com.barangayconnect.ui.components.Card;
import com.barangayconnect.ui.components.Charts;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.RecordList;
import com.barangayconnect.ui.components.ResponsiveGridLayout;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.components.WrapLayout;
import com.barangayconnect.ui.components.WrappingLabel;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.plaf.basic.BasicProgressBarUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Admin Overview. Figures and visualizations come from database/API aggregates, with a bounded
 * preview for recent records. The page refreshes on demand, when reopened, and periodically while
 * active.
 *
 * <p>Layout, top to bottom:</p>
 * <ol>
 *   <li><b>Needs attention</b> shortcuts for operational work, with matching destination filters.</li>
 *   <li><b>Summary</b> cards for residents, complaints, requests, appointments and emergencies.</li>
 *   <li><b>Performance</b> rates for resolved complaints and completed requests.</li>
 *   <li><b>Analytics</b>: date-bounded status charts, activity trend and selectable Purok counts.</li>
 *   <li><b>Recent records</b> and the audit activity timeline, alongside common quick actions.</li>
 * </ol>
 *
 * <p>All rows use {@link ResponsiveGridLayout}: cards keep a readable minimum width and move to
 * the next row when the window is narrow, so nothing is clipped, overlapped or scrolled
 * sideways. Clicking a card, chart, row, chip or action opens the matching page or record.</p>
 */
public class AdminHomePanel extends JPanel
        implements DashboardShell.Refreshable, DashboardShell.PageLifecycle {

    private record HomeData(AdminMetrics metrics, AdminAnalytics analytics, List<Complaint> complaints,
                            List<ServiceRequest> requests, List<Appointment> appointments,
                            List<EmergencyReport> emergencies, List<AuditLog> activity) {
    }

    private enum PurokSeries {
        COMPLAINTS("Complaints"),
        REQUESTS("Service requests"),
        RESIDENTS("Current residents");

        private final String label;

        PurokSeries(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final Logger LOGGER = Logger.getLogger(AdminHomePanel.class.getName());
    private static final int REFRESH_INTERVAL_MS = 60_000;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter UPDATED = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a",
            Locale.ENGLISH);

    private final AppContext context;
    private final User admin;
    private final AdminDashboardFrame frame;

    private final JPanel attention = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 6));
    private final JPanel attentionHeader = new JPanel(new BorderLayout(12, 0));
    private final JLabel attentionIcon = new JLabel();
    private final JLabel attentionTitle = new JLabel(" ");
    private final WrappingLabel attentionHint = new WrappingLabel(" ");
    private final JLabel lastUpdated = overviewSecondaryText("Last updated: not yet");
    private final JLabel refreshState = overviewSecondaryText("Loading dashboard data…");
    private final JButton refreshButton = UiFactory.secondaryButton("Refresh");
    private final JButton retryButton = UiFactory.linkButton("Retry");
    private final JComboBox<DashboardDateRange.Preset> rangeFilter =
            UiFactory.comboBox(DashboardDateRange.Preset.values());
    private final JTextField customFrom = UiFactory.dateField();
    private final JTextField customTo = UiFactory.dateField();
    private final JButton applyRange = UiFactory.secondaryButton("Apply");
    private final JPanel customRange = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 0));
    private final WrappingLabel analyticsPeriod = new WrappingLabel(
            "Status reflects records submitted in All Time.");
    private final JLabel[] kpiValues = new JLabel[5];
    private final JLabel[] kpiNotes = new JLabel[5];
    private final JLabel[] glanceValues = new JLabel[8];
    private final Charts.Donut complaintChart = new Charts.Donut();
    private final Charts.Bars requestChart = new Charts.Bars();
    private final Charts.Line activityChart = new Charts.Line();
    private final Charts.Bars purokChart = new Charts.Bars();
    private final JComboBox<PurokSeries> purokSeries = UiFactory.comboBox(PurokSeries.values());
    private final WrappingLabel purokNote = new WrappingLabel(" ");
    private final WrappingLabel complaintTotal = new WrappingLabel(" ");
    private final WrappingLabel requestTotal = new WrappingLabel(" ");
    private final JProgressBar complaintProgress = new JProgressBar(0, 100);
    private final JProgressBar requestProgress = new JProgressBar(0, 100);
    private final JLabel complaintRate = UiFactory.label("–", Theme.FONT_BOLD, Theme.TEXT);
    private final JLabel requestRate = UiFactory.label("–", Theme.FONT_BOLD, Theme.TEXT);
    private final JLabel complaintPerformance = UiFactory.secondaryText(" ");
    private final JLabel requestPerformance = UiFactory.secondaryText(" ");
    private final JLabel complaintOpen = UiFactory.secondaryText("Open complaints: waiting for dashboard data…");
    private final JLabel requestOpen = UiFactory.secondaryText("Open service requests: waiting for dashboard data…");
    private final RecordList<Complaint> complaints;
    private final RecordList<ServiceRequest> requests;
    private final RecordList<Appointment> appointments;
    private final RecordList<EmergencyReport> emergencies;
    private final RecordList<AuditLog> activity;
    private boolean pageActive;
    private final Timer automaticRefresh = new Timer(REFRESH_INTERVAL_MS, e -> {
        if (pageActive && hasActiveSession() && !hasUnappliedCustomRange()) {
            loadDashboard();
        }
    });
    private SwingWorker<HomeData, Void> activeRefresh;
    private HomeData currentData;
    private DashboardDateRange currentRange = DashboardDateRange.allTime();
    private LocalDateTime lastSuccessfulUpdate;
    private DashboardDateRange queuedRange;
    private final Runnable themeChangeListener = this::refreshHtmlTextRenderers;
    private boolean themeListenerAttached;

    public AdminHomePanel(AppContext context, User admin, AdminDashboardFrame frame) {
        this(context, admin, frame, true);
    }

    /**
     * Builds the Overview UI, optionally starting its initial data request.
     *
     * <p>The no-load form is package-private so component tests can exercise the complete page
     * without connecting to a production or test database.</p>
     */
    AdminHomePanel(AppContext context, User admin, AdminDashboardFrame frame, boolean loadInitialData) {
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
                .secondaryTextColor(Theme.GRAY_600)
                .onOpen(c -> RecordViewer.complaint(this, context, admin, c.getId()));
        requests = new RecordList<ServiceRequest>(s -> new RecordList.Row(Icons.Type.REQUESTS, Theme.PRIMARY,
                s.getRequestType(), s.getRequestCode() + "  ·  " + s.getResidentName(), s.getStatus().toString(), null),
                "No service requests yet", Icons.Type.REQUESTS)
                .secondaryTextColor(Theme.GRAY_600)
                .onOpen(s -> RecordViewer.request(this, context, admin, s.getId()));
        appointments = new RecordList<Appointment>(a -> new RecordList.Row(Icons.Type.CALENDAR, Theme.SUCCESS,
                a.residentName(), a.date().format(DAY) + "  ·  " + a.start().format(TIME), a.status().toString(), null),
                "No upcoming appointments", Icons.Type.CALENDAR)
                .secondaryTextColor(Theme.GRAY_600)
                .onOpen(a -> RecordViewer.appointment(this, context, admin, a.id()));
        emergencies = new RecordList<EmergencyReport>(e -> new RecordList.Row(Icons.Type.EMERGENCY, Theme.DANGER,
                e.category(), e.code() + "  ·  " + UiFactory.relative(e.submittedAt()), e.status().toString(), null),
                "No emergency reports", Icons.Type.SHIELD)
                .secondaryTextColor(Theme.GRAY_600)
                .onOpen(e -> RecordViewer.emergency(this, context, admin, e.id()));
        activity = new RecordList<AuditLog>(l -> new RecordList.Row(null, null, describeAction(l.getAction()),
                l.getUsername() + (l.getEntityRef() == null ? "" : "  ·  " + l.getEntityRef()), null,
                UiFactory.relative(l.getCreatedAt())), "No activity yet", Icons.Type.CLOCK)
                .secondaryTextColor(Theme.GRAY_600)
                .timeline().timelineColor(l -> actionColor(l.getAction()));
        List.of(complaints, requests, appointments, emergencies, activity).forEach(RecordList::showLoading);
        complaintChart.showLoading();
        requestChart.showLoading();
        activityChart.showLoading();
        purokChart.showLoading();

        JPanel column = UiFactory.verticalBox();
        column.setName("admin.overview.content");
        addFullWidth(column, buildOverviewHeader());
        column.add(Box.createVerticalStrut(Theme.SPACE_MD));
        addFullWidth(column, buildAttention());
        column.add(Box.createVerticalStrut(Theme.SPACE_XL - 4));
        addFullWidth(column, sectionTitle("Summary"));
        addFullWidth(column, buildKpis());
        column.add(Box.createVerticalStrut(Theme.SPACE_XL));
        addFullWidth(column, sectionTitle("Performance Overview"));
        addFullWidth(column, buildPerformanceOverview());
        column.add(Box.createVerticalStrut(Theme.SPACE_XL));
        addFullWidth(column, buildAnalyticsHeader());
        column.add(Box.createVerticalStrut(Theme.SPACE_SM));
        addFullWidth(column, grid(3, 280,
                chartCard("Complaints", "Current status for records in this period", complaintChart, complaintTotal,
                        AdminDashboardFrame.COMPLAINTS),
                chartCard("Service Requests", "Bar lengths are relative to the highest status count",
                        requestChart, requestTotal,
                        AdminDashboardFrame.REQUESTS),
                buildGlance()));
        column.add(Box.createVerticalStrut(Theme.SPACE_MD));
        UiFactory.setAccessibleName(complaintChart, "Complaint status distribution");
        UiFactory.setAccessibleName(requestChart, "Service request status distribution");
        UiFactory.setAccessibleName(activityChart, "Complaint and service request activity trend");
        UiFactory.setAccessibleDescription(activityChart,
                "Chronological monthly, weekly, or daily counts of submitted complaints and service requests. "
                        + "The latest period may be incomplete.");
        UiFactory.setAccessibleName(purokChart, "Purok distribution");
        addFullWidth(column, grid(2, 380,
                sectionCard("Activity Trend", "Submission volume by period; the latest interval may be partial",
                        activityChart, null),
                buildPurokAnalytics()));
        column.add(Box.createVerticalStrut(Theme.SPACE_XL));
        addFullWidth(column, sectionTitle("Recent Records"));
        addFullWidth(column, grid(2, 380,
                listCard("Recent Complaints", "Latest five, newest first", complaints, AdminDashboardFrame.COMPLAINTS),
                listCard("Recent Service Requests", "Latest five, newest first", requests,
                        AdminDashboardFrame.REQUESTS),
                listCard("Upcoming Appointments", "From today onward", appointments,
                        AdminDashboardFrame.APPOINTMENTS, "upcoming-appointments"),
                listCard("Emergency Reports", "Latest five reports", emergencies, AdminDashboardFrame.EMERGENCIES)));
        column.add(Box.createVerticalStrut(Theme.SPACE_XL));
        addFullWidth(column, sectionTitle("Activity and Actions"));
        addFullWidth(column, grid(2, 380,
                listCard("Recent Activities", "From the audit trail", activity, AdminDashboardFrame.AUDIT),
                buildQuickActions()));
        column.add(Box.createVerticalStrut(Theme.SPACE_SM));

        JPanel holder = new WidthTrackingPanel();
        holder.setOpaque(false);
        holder.add(column, BorderLayout.NORTH);
        JScrollPane dashboardScroll = new JScrollPane(holder, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        dashboardScroll.setBorder(BorderFactory.createEmptyBorder());
        dashboardScroll.setOpaque(false);
        dashboardScroll.getViewport().setOpaque(false);
        dashboardScroll.getVerticalScrollBar().setUnitIncrement(18);
        add(dashboardScroll, BorderLayout.CENTER);
        refreshButton.addActionListener(e -> refresh());
        retryButton.addActionListener(e -> refresh());
        retryButton.setVisible(false);
        rangeFilter.setSelectedItem(DashboardDateRange.Preset.ALL_TIME);
        rangeFilter.addActionListener(e -> selectedRangeChanged());
        applyRange.addActionListener(e -> applyCustomRange());
        customFrom.addActionListener(e -> applyCustomRange());
        customTo.addActionListener(e -> applyCustomRange());
        purokSeries.addActionListener(e -> updatePurokChart());
        automaticRefresh.setRepeats(true);
        describeRange();
        attentionTitle.setText("Loading dashboard data…");
        attentionHint.setText("Retrieving the latest operational counts.");
        attentionIcon.setIcon(Icons.chip(Icons.Type.CLOCK, 36, Theme.PRIMARY));
        if (loadInitialData) {
            refresh();
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (!themeListenerAttached) {
            Theme.addChangeListener(themeChangeListener);
            themeListenerAttached = true;
        }
        refreshHtmlTextRenderers();
    }

    @Override
    public void removeNotify() {
        if (themeListenerAttached) {
            Theme.removeChangeListener(themeChangeListener);
            themeListenerAttached = false;
        }
        super.removeNotify();
    }

    /**
     * Swing's HTML label renderer can retain the resolved foreground from when the label was
     * created. Rebuilding only this Overview's wrapped labels keeps their HTML colors in sync with
     * the live theme tokens without changing shared label behavior elsewhere.
     */
    private void refreshHtmlTextRenderers() {
        if (!javax.swing.SwingUtilities.isEventDispatchThread()) {
            javax.swing.SwingUtilities.invokeLater(this::refreshHtmlTextRenderers);
            return;
        }
        refreshHtmlTextRenderers(this);
        revalidate();
        repaint();
    }

    private static void refreshHtmlTextRenderers(java.awt.Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof WrappingLabel label) {
                String text = label.getText();
                // JLabel may skip the renderer update when setText receives an equal string.
                label.setText("");
                label.setText(text);
                label.revalidate();
                label.repaint();
            }
            if (child instanceof java.awt.Container nested) {
                refreshHtmlTextRenderers(nested);
            }
        }
    }

    // ------------------------------------------------------------------ sections

    private JComponent buildOverviewHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        JPanel description = UiFactory.verticalBox();
        description.add(UiFactory.heading("Barangay services at a glance"));
        description.add(Box.createVerticalStrut(3));
        description.add(overviewSecondaryText("Live operational snapshot and historical performance."));
        header.add(description, BorderLayout.CENTER);

        JPanel status = UiFactory.verticalBox();
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        actions.add(lastUpdated);
        actions.add(refreshButton);
        status.add(actions);
        JPanel state = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        state.setOpaque(false);
        state.add(refreshState);
        state.add(retryButton);
        status.add(state);
        header.add(status, BorderLayout.EAST);
        return header;
    }

    private JComponent buildPerformanceOverview() {
        configureProgress(complaintProgress, "Complaint resolution rate", Theme.SUCCESS);
        configureProgress(requestProgress, "Service request completion rate", Theme.TEAL);
        complaintPerformance.setForeground(Theme.GRAY_600);
        complaintPerformance.setText("Waiting for dashboard data…");
        requestPerformance.setForeground(Theme.GRAY_600);
        requestPerformance.setText("Waiting for dashboard data…");
        complaintOpen.setForeground(Theme.GRAY_600);
        requestOpen.setForeground(Theme.GRAY_600);
        return grid(2, 380,
                sectionCard("Complaint Resolution Rate", "Resolved / submitted in selected period",
                        performanceBody(complaintProgress, complaintRate, complaintPerformance, complaintOpen), null),
                sectionCard("Service Completion Rate", "Completed / submitted in selected period",
                        performanceBody(requestProgress, requestRate, requestPerformance, requestOpen), null));
    }

    private static void configureProgress(JProgressBar progress, String accessibleName, Color color) {
        progress.setUI(new RoundedProgressBarUI());
        progress.setStringPainted(false);
        progress.setForeground(color);
        progress.setBackground(Theme.GRAY_100);
        progress.setBorderPainted(false);
        progress.setPreferredSize(new Dimension(240, 14));
        progress.setMinimumSize(new Dimension(80, 14));
        UiFactory.setAccessibleName(progress, accessibleName);
        UiFactory.setAccessibleDescription(progress,
                "Percentage of records resolved or completed in the selected period.");
    }

    /** Theme-token progress meter with a rounded track; the percentage is kept outside the fill. */
    private static final class RoundedProgressBarUI extends BasicProgressBarUI {

        @Override
        protected void paintDeterminate(Graphics graphics, javax.swing.JComponent component) {
            Insets insets = progressBar.getInsets();
            int x = insets.left;
            int y = insets.top;
            int width = Math.max(0, progressBar.getWidth() - insets.left - insets.right);
            int height = Math.max(0, progressBar.getHeight() - insets.top - insets.bottom);
            if (width == 0 || height == 0) {
                return;
            }
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int arc = height;
            g2.setColor(progressBar.getBackground());
            g2.fillRoundRect(x, y, width, height, arc, arc);
            int range = progressBar.getMaximum() - progressBar.getMinimum();
            double fraction = range <= 0 ? 0
                    : (progressBar.getValue() - progressBar.getMinimum()) / (double) range;
            int filled = (int) Math.round(width * Math.max(0, Math.min(1, fraction)));
            if (filled > 0) {
                g2.setColor(progressBar.getForeground());
                g2.fillRoundRect(x, y, filled, height, arc, arc);
            }
            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(x, y, width - 1, height - 1, arc, arc);
            g2.dispose();
        }

        @Override
        public Dimension getPreferredSize(javax.swing.JComponent component) {
            return new Dimension(240, 14);
        }
    }

    private static JComponent performanceBody(JProgressBar progress, JLabel rate,
                                              JLabel details, JLabel openCount) {
        JPanel body = UiFactory.verticalBox();
        JPanel meter = new JPanel(new BorderLayout(12, 0));
        meter.setOpaque(false);
        meter.add(progress, BorderLayout.CENTER);
        meter.setAlignmentX(LEFT_ALIGNMENT);
        meter.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        rate.setHorizontalAlignment(SwingConstants.RIGHT);
        rate.setToolTipText("Completion percentage for the selected historical period");
        meter.add(rate, BorderLayout.EAST);
        body.add(meter);
        body.add(Box.createVerticalStrut(8));
        details.setAlignmentX(LEFT_ALIGNMENT);
        details.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        body.add(details);
        body.add(Box.createVerticalStrut(2));
        openCount.setAlignmentX(LEFT_ALIGNMENT);
        openCount.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        body.add(openCount);
        return body;
    }

    private JComponent buildAnalyticsHeader() {
        JPanel controls = UiFactory.verticalBox();
        JPanel row = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        JLabel title = UiFactory.overline("Analytics");
        title.setBorder(BorderFactory.createEmptyBorder(0, 2, 2, 4));
        row.add(title);
        row.add(overviewSecondaryText("Period"));
        UiFactory.setAccessibleName(rangeFilter, "Analytics date range");
        row.add(rangeFilter);
        customFrom.setColumns(10);
        customTo.setColumns(10);
        UiFactory.setAccessibleName(customFrom, "Custom analytics start date");
        UiFactory.setAccessibleName(customTo, "Custom analytics end date");
        customRange.setOpaque(false);
        customRange.add(overviewSecondaryText("From"));
        customRange.add(customFrom);
        customRange.add(overviewSecondaryText("To"));
        customRange.add(customTo);
        customRange.add(applyRange);
        customRange.setVisible(false);
        row.add(customRange);
        controls.add(row);
        analyticsPeriod.setFont(Theme.FONT_SMALL);
        analyticsPeriod.setForeground(Theme.GRAY_600);
        analyticsPeriod.setName("analyticsPeriod");
        analyticsPeriod.setBorder(BorderFactory.createEmptyBorder(2, 2, 0, 0));
        analyticsPeriod.setAlignmentX(LEFT_ALIGNMENT);
        analyticsPeriod.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        controls.add(analyticsPeriod);
        return controls;
    }

    private JComponent buildPurokAnalytics() {
        Card card = new Card(new BorderLayout(0, 8), 0, Theme.RADIUS_LG);
        card.setPadding(16, 18, 16, 18);
        JPanel header = UiFactory.verticalBox();
        header.setOpaque(false);
        JLabel title = UiFactory.heading("Purok Distribution");
        title.setName("heading.Purok Distribution");
        title.setAlignmentX(LEFT_ALIGNMENT);
        header.add(title);
        purokSeries.setToolTipText("Choose which aggregate distribution to display");
        UiFactory.setAccessibleName(purokSeries, "Purok distribution series");
        UiFactory.setAccessibleDescription(purokSeries,
                "Select complaints, service requests, or current residents grouped by the resident's current Purok.");
        purokSeries.setMaximumRowCount(PurokSeries.values().length);
        purokSeries.setAlignmentX(LEFT_ALIGNMENT);
        purokSeries.setMaximumSize(new Dimension(Integer.MAX_VALUE, purokSeries.getPreferredSize().height));
        header.add(purokSeries);
        purokNote.setFont(Theme.FONT_SMALL);
        purokNote.setForeground(Theme.GRAY_600);
        card.add(header, BorderLayout.NORTH);
        card.add(purokChart, BorderLayout.CENTER);
        card.add(purokNote, BorderLayout.SOUTH);
        return card;
    }

    private void selectedRangeChanged() {
        DashboardDateRange.Preset preset = (DashboardDateRange.Preset) rangeFilter.getSelectedItem();
        if (preset == null) {
            return;
        }
        boolean custom = preset == DashboardDateRange.Preset.CUSTOM;
        customRange.setVisible(custom);
        if (custom) {
            analyticsPeriod.setText("Enter an inclusive start and end date, then apply.");
            refreshState.setText(currentData == null ? "Awaiting a custom date range."
                    : "Showing the last applied range until you apply custom dates.");
            retryButton.setVisible(false);
            revalidate();
            return;
        }
        currentRange = DashboardDateRange.resolve(preset, LocalDate.now(), null, null);
        describeRange();
        loadDashboard();
    }

    private void applyCustomRange() {
        try {
            LocalDate from = LocalDate.parse(customFrom.getText().trim());
            LocalDate to = LocalDate.parse(customTo.getText().trim());
            currentRange = DashboardDateRange.resolve(DashboardDateRange.Preset.CUSTOM, LocalDate.now(), from, to);
            customRange.setVisible(true);
            describeRange();
            loadDashboard();
        } catch (RuntimeException error) {
            refreshState.setText(error instanceof ValidationException
                    ? error.getMessage() : "Enter dates in yyyy-MM-dd format.");
            customFrom.requestFocusInWindow();
        }
    }

    private void describeRange() {
        analyticsPeriod.setText("Historical analytics for " + currentRange.label()
                + ". Status charts show current statuses of records submitted in this period.");
    }

    private void updatePurokChart() {
        if (currentData == null) {
            return;
        }
        PurokSeries selected = (PurokSeries) purokSeries.getSelectedItem();
        if (selected == null) {
            return;
        }
        Map<String, Integer> values = switch (selected) {
            case COMPLAINTS -> currentData.analytics().complaintsByResidentPurok();
            case REQUESTS -> currentData.analytics().requestsByResidentPurok();
            case RESIDENTS -> currentData.analytics().residentsByPurok();
        };
        purokNote.setText(switch (selected) {
            case RESIDENTS ->
                    "Current resident records grouped by registered Purok; this is not a historical population estimate.";
            case COMPLAINTS, REQUESTS ->
                    "Submissions are grouped by each resident's currently registered Purok, not the incident or service location.";
        });
        java.util.ArrayList<Charts.Slice> slices = new java.util.ArrayList<>();
        values.forEach((label, count) -> slices.add(new Charts.Slice(label, count, Theme.PRIMARY)));
        purokChart.setData(slices);
    }

    private JComponent buildAttention() {
        Card card = new Card(new BorderLayout(), 0, Theme.RADIUS_LG);
        card.setName("admin.attention");
        card.setPadding(14, 18, 14, 18);
        attention.setOpaque(false);
        attentionHeader.setOpaque(false);
        attentionIcon.setVerticalAlignment(SwingConstants.TOP);
        attentionHeader.add(attentionIcon, BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        attentionTitle.setFont(Theme.FONT_HEADING);
        attentionTitle.setForeground(Theme.TEXT);
        attentionHint.setFont(Theme.FONT_SMALL);
        attentionHint.setForeground(Theme.GRAY_600);
        text.add(attentionTitle);
        text.add(Box.createVerticalStrut(2));
        text.add(attentionHint);
        attentionHeader.add(text, BorderLayout.CENTER);
        attention.add(attentionHeader);
        card.add(attention, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildKpis() {
        Object[][] kpis = {
                {"Residents", Icons.Type.RESIDENTS, Theme.NAVY_LIGHT, AdminDashboardFrame.RESIDENTS, null},
                {"Complaints", Icons.Type.COMPLAINTS, Theme.WARNING, AdminDashboardFrame.COMPLAINTS, null},
                {"Requests", Icons.Type.REQUESTS, Theme.PRIMARY, AdminDashboardFrame.REQUESTS, null},
                {"Appointments", Icons.Type.CALENDAR, Theme.SUCCESS, AdminDashboardFrame.APPOINTMENTS,
                        "upcoming-appointments"},
                {"Emergencies", Icons.Type.EMERGENCY, Theme.DANGER, AdminDashboardFrame.EMERGENCIES,
                        "active-emergencies"}};
        JComponent[] cards = new JComponent[kpis.length];
        for (int i = 0; i < kpis.length; i++) {
            kpiValues[i] = new JLabel("–");
            kpiNotes[i] = UiFactory.label(" ", Theme.FONT_SMALL, Theme.GRAY_600);
            String page = (String) kpis[i][3];
            String filter = (String) kpis[i][4];
            Card card = kpiCard((String) kpis[i][0], kpiValues[i], kpiNotes[i], (Color) kpis[i][2],
                    (Icons.Type) kpis[i][1]);
            card.setName("kpi." + kpis[i][0]);
            String tooltip = filter == null ? "Open " + page
                    : "Open " + page + " with the matching dashboard filter";
            cards[i] = UiFactory.clickable(card, tooltip, () -> {
                if (filter == null) {
                    frame.showPage(page);
                } else {
                    frame.showFilteredPage(page, filter);
                }
            });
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
        JPanel list = new JPanel(new ResponsiveGridLayout(2, 190, Theme.SPACE_SM + 2, Theme.SPACE_SM + 2));
        list.setOpaque(false);
        for (Object[] action : actions) {
            list.add(actionButton((String) action[0], (String) action[1], (Icons.Type) action[2], (Color) action[3],
                    (String) action[4]));
        }
        list.setName("admin.overview.quickActions");
        return sectionCard("Quick Actions", "Common administrative tasks", list, null);
    }

    private JComponent actionButton(String title, String subtitle, Icons.Type icon, Color color, String page) {
        WrappingLabel t = new WrappingLabel(title);
        t.setFont(Theme.FONT_BOLD);
        t.setForeground(Theme.TEXT);
        WrappingLabel s = new WrappingLabel(subtitle);
        s.setFont(Theme.FONT_SMALL);
        s.setForeground(Theme.GRAY_600);
        t.setName("actionTitle." + title);
        s.setName("actionDescription." + title);
        t.setMinimumSize(new Dimension(0, 0));
        s.setMinimumSize(new Dimension(0, 0));
        JPanel text = UiFactory.verticalBox();
        text.add(t);
        text.add(s);
        text.setMinimumSize(new Dimension(0, 0));
        JLabel actionIcon = new JLabel(Icons.chip(icon, 32, color));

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

            @Override
            public Dimension getPreferredSize() {
                Dimension preferred = super.getPreferredSize();
                if (getWidth() <= 0) {
                    return preferred;
                }
                Insets insets = getInsets();
                Dimension iconSize = actionIcon.getPreferredSize();
                int textWidth = Math.max(1, getWidth() - insets.left - insets.right - iconSize.width - 10);
                // WrappingLabel recalculates its height for the actual grid cell, so wrapped
                // titles/descriptions also increase the row height instead of being clipped.
                t.setSize(textWidth, Math.max(1, t.getHeight()));
                s.setSize(textWidth, Math.max(1, s.getHeight()));
                int textHeight = t.getPreferredSize().height + s.getPreferredSize().height;
                int contentHeight = Math.max(iconSize.height, textHeight);
                int neededHeight = insets.top + insets.bottom + contentHeight;
                return new Dimension(preferred.width, Math.max(preferred.height, neededHeight));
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
        button.setMinimumSize(new Dimension(0, 58));
        button.add(actionIcon, BorderLayout.WEST);
        button.add(text, BorderLayout.CENTER);
        button.setToolTipText(title + " – opens " + page);
        UiFactory.setAccessibleName(button, title);
        UiFactory.setAccessibleDescription(button, subtitle + ". Opens " + page + ".");
        button.addActionListener(e -> frame.showPage(page));
        button.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent event) {
                button.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent event) {
                button.repaint();
            }
        });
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

    private static JLabel overviewSecondaryText(String text) {
        JLabel label = UiFactory.secondaryText(text);
        label.setForeground(Theme.GRAY_600);
        return label;
    }

    /**
     * BoxLayout's vertical axis otherwise honors each child panel's preferred width. Giving every
     * Overview section an unbounded maximum width lets the viewport, not a nested preferred size,
     * determine the section width.
     */
    private static void addFullWidth(JPanel column, JComponent component) {
        component.setAlignmentX(LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        column.add(component);
    }

    private static JComponent grid(int maxColumns, int minWidth, JComponent... cards) {
        JPanel row = new JPanel(new ResponsiveGridLayout(maxColumns, minWidth, Theme.GAP, Theme.GAP));
        row.setOpaque(false);
        row.setName("admin.overview.grid");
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
        total.setForeground(Theme.GRAY_600);
        total.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.GRAY_100),
                BorderFactory.createEmptyBorder(8, 0, 0, 0)));
        holder.add(total, BorderLayout.SOUTH);
        return sectionCard(title, subtitle, holder, page);
    }

    private JComponent listCard(String title, String subtitle, JComponent list, String page) {
        return sectionCard(title, subtitle, list, page);
    }

    private JComponent listCard(String title, String subtitle, JComponent list, String page, String filter) {
        return sectionCard(title, subtitle, list, page, filter);
    }

    private JComponent sectionCard(String title, String subtitle, JComponent body, String page) {
        return sectionCard(title, subtitle, body, page, null);
    }

    private JComponent sectionCard(String title, String subtitle, JComponent body, String page, String filter) {
        Card card = new Card(new BorderLayout(0, 12), 0, Theme.RADIUS_LG);
        card.setName("card." + title);
        card.setPadding(16, 18, 16, 18);
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JPanel titles = UiFactory.verticalBox();
        titles.add(UiFactory.heading(title));
        if (subtitle != null) {
            titles.add(Box.createVerticalStrut(2));
            WrappingLabel description = new WrappingLabel(subtitle);
            description.setFont(Theme.FONT_SMALL);
            description.setForeground(Theme.GRAY_600);
            description.setMinimumSize(new Dimension(0, 0));
            titles.add(description);
        }
        titles.setMinimumSize(new Dimension(0, 0)); // shrinks instead of covering "View all"
        header.add(titles, BorderLayout.CENTER);
        if (page != null) {
            JButton open = UiFactory.linkButton("View all");
            open.setName("viewAll." + title);
            open.setIcon(Icons.get(Icons.Type.CHEVRON_RIGHT, 14, Theme.PRIMARY));
            open.setHorizontalTextPosition(JButton.LEFT);
            open.setToolTipText("Open " + page);
            open.addActionListener(e -> {
                if (filter == null) {
                    frame.showPage(page);
                } else {
                    frame.showFilteredPage(page, filter);
                }
            });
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
        if (rangeFilter.getSelectedItem() == DashboardDateRange.Preset.CUSTOM) {
            applyCustomRange();
        } else {
            loadDashboard();
        }
    }

    private boolean hasUnappliedCustomRange() {
        return rangeFilter.getSelectedItem() == DashboardDateRange.Preset.CUSTOM
                && currentRange.preset() != DashboardDateRange.Preset.CUSTOM;
    }

    @Override
    public void onPageShown() {
        pageActive = true;
        boolean refreshRunning = activeRefresh != null && !activeRefresh.isDone();
        boolean stale = lastSuccessfulUpdate == null
                || lastSuccessfulUpdate.isBefore(LocalDateTime.now().minusMinutes(1));
        boolean rangeChanged = currentData == null || !currentData.analytics().range().equals(currentRange);
        if (hasActiveSession() && !hasUnappliedCustomRange() && !refreshRunning && (rangeChanged || stale)) {
            loadDashboard();
        }
        automaticRefresh.start();
    }

    @Override
    public void onPageHidden() {
        pageActive = false;
        automaticRefresh.stop();
        queuedRange = null;
    }

    private void loadDashboard() {
        if (currentRange.preset() != DashboardDateRange.Preset.ALL_TIME
                && currentRange.preset() != DashboardDateRange.Preset.CUSTOM) {
            currentRange = DashboardDateRange.resolve(currentRange.preset(), LocalDate.now(), null, null);
            describeRange();
        }
        DashboardDateRange requestedRange = currentRange;
        if (activeRefresh != null && !activeRefresh.isDone()) {
            // Coalesce refreshes and filter changes; cancelling a SwingWorker does not reliably
            // stop an in-progress JDBC/API call and can otherwise cause overlapping requests.
            queuedRange = requestedRange;
            refreshButton.setEnabled(false);
            retryButton.setVisible(false);
            refreshState.setText(currentData == null ? "Loading dashboard data…"
                    : "Refreshing dashboard data…");
            return;
        }
        startDashboardLoad(requestedRange);
    }

    private void startDashboardLoad(DashboardDateRange requestedRange) {
        refreshButton.setEnabled(false);
        retryButton.setVisible(false);
        if (currentData == null) {
            complaintChart.showLoading();
            requestChart.showLoading();
            activityChart.showLoading();
            purokChart.showLoading();
            List.of(complaints, requests, appointments, emergencies, activity).forEach(RecordList::showLoading);
        }
        refreshState.setText(currentData == null ? "Loading dashboard data…" : "Refreshing dashboard data…");

        SwingWorker<HomeData, Void> worker = new SwingWorker<>() {
            @Override
            protected HomeData doInBackground() {
                AdminMetrics metrics = context.getDashboardService().getAdminMetrics(admin);
                AdminAnalytics analytics = context.getDashboardService().getAdminAnalytics(admin, requestedRange);
                List<Complaint> recentComplaints = context.getComplaintService().listRecent(admin, 5);
                List<ServiceRequest> recentRequests = context.getServiceRequestService().listRecent(admin, 5);
                List<Appointment> upcomingAppointments = context.getAppointmentService().listUpcoming(admin, 5);
                List<EmergencyReport> recentEmergencies = context.getEmergencyReportService().listRecent(admin, 5);
                List<AuditLog> recentActivity = context.getDashboardService().getRecentActivity(admin, 6);
                return new HomeData(metrics, analytics, recentComplaints, recentRequests,
                        upcomingAppointments, recentEmergencies, recentActivity);
            }

            @Override
            protected void done() {
                if (activeRefresh != this) {
                    return;
                }
                activeRefresh = null;
                boolean requestedRangeStillSelected = requestedRange.equals(currentRange);
                try {
                    HomeData result = get();
                    if (requestedRangeStillSelected) {
                        currentData = result;
                        lastSuccessfulUpdate = LocalDateTime.now();
                        show(currentData);
                        describeRange();
                        lastUpdated.setText("Last updated: " + UPDATED.format(lastSuccessfulUpdate));
                        lastUpdated.setToolTipText("Dashboard data was last refreshed at "
                                + UPDATED.format(lastSuccessfulUpdate) + ".");
                        refreshState.setText(hasUnappliedCustomRange()
                                ? "Showing the last applied range; apply custom dates to update."
                                : "Up to date");
                        refreshState.setToolTipText("Automatic refresh runs while Overview is open.");
                    }
                } catch (java.util.concurrent.CancellationException ignored) {
                    // The worker is only cancelled when the application is disposed.
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    if (requestedRangeStillSelected) {
                        showRefreshFailure(error);
                    }
                } catch (java.util.concurrent.ExecutionException error) {
                    if (requestedRangeStillSelected) {
                        showRefreshFailure(error.getCause() == null ? error : error.getCause());
                    }
                }

                DashboardDateRange next = queuedRange;
                queuedRange = null;
                if (next == null && !requestedRangeStillSelected && pageActive) {
                    // A filter can be changed while Overview is hidden; reload the current range
                    // as soon as the in-flight request finishes instead of showing stale results.
                    next = currentRange;
                }
                if (next != null && (pageActive || requestedRange.equals(currentRange))) {
                    startDashboardLoad(next);
                } else {
                    refreshButton.setEnabled(true);
                }
            }
        };
        activeRefresh = worker;
        worker.execute();
    }

    private boolean hasActiveSession() {
        return admin.isActive();
    }

    private void showRefreshFailure(Throwable error) {
        LOGGER.log(Level.WARNING, "Could not refresh Admin Overview.", error);
        String message = currentData == null
                ? "Could not load dashboard data. Check the connection and try again."
                : "Refresh failed. Showing the last successfully loaded data.";
        refreshState.setText(message);
        refreshState.setToolTipText("Check the database/API connection and retry.");
        if (currentData != null && !currentData.analytics().range().equals(currentRange)) {
            analyticsPeriod.setText("Showing previously loaded analytics for "
                    + currentData.analytics().range().label() + "; the selected range "
                    + currentRange.label() + " could not be loaded.");
        }
        if (currentData == null) {
            complaintChart.showUnavailable();
            requestChart.showUnavailable();
            activityChart.showUnavailable();
            purokChart.showUnavailable();
            List.of(complaints, requests, appointments, emergencies, activity).forEach(RecordList::showUnavailable);
        }
        retryButton.setVisible(true);
    }

    private void show(HomeData d) {
        AdminMetrics metrics = d.metrics();
        var o = metrics.overview();
        AdminAnalytics analytics = d.analytics();
        int[] kpi = {o.registeredResidents(), o.totalComplaints(), o.totalRequests(), o.upcomingAppointments(),
                o.activeEmergencies()};
        String[] notes = {
                o.incompleteProfiles() + " incomplete",
                o.pendingComplaints() + " pending",
                o.pendingRequests() + " in intake queue",
                metrics.pendingAppointmentApprovals() + " pending approval",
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
        complaintChart.setData(Charts.slices(analytics.complaintsByStatus()), "Complaints");
        requestChart.setData(Charts.slices(analytics.requestsByStatus()));
        complaintTotal.setText(UiFactory.plural(analytics.totalComplaints(),
                String.format("%,d complaint(s) submitted in %s", analytics.totalComplaints(),
                        analytics.range().label())));
        requestTotal.setText(UiFactory.plural(analytics.totalRequests(),
                String.format("%,d request(s) submitted in %s", analytics.totalRequests(),
                        analytics.range().label())));
        updatePerformance(complaintProgress, complaintRate, complaintPerformance, complaintOpen,
                analytics.resolvedComplaints(),
                analytics.totalComplaints(), analytics.openComplaints(), "resolved", "complaints");
        updatePerformance(requestProgress, requestRate, requestPerformance, requestOpen,
                analytics.completedRequests(),
                analytics.totalRequests(), analytics.openRequests(), "completed", "service requests");
        activityChart.setData(analytics.activity().stream()
                        .map(point -> new Charts.TimePoint(point.period(), point.complaints(), point.serviceRequests()))
                        .toList(),
                switch (analytics.range().aggregation()) {
                    case DAILY -> Charts.Line.DashboardPeriod.DAILY;
                    case WEEKLY -> Charts.Line.DashboardPeriod.WEEKLY;
                    case MONTHLY -> Charts.Line.DashboardPeriod.MONTHLY;
                });
        updatePurokChart();

        Object[][] tasks = {
                {o.activeEmergencies(), "active emergency report(s)", Theme.DANGER, Icons.Type.EMERGENCY,
                        AdminDashboardFrame.EMERGENCIES, "active-emergencies"},
                {o.urgentComplaints(), "urgent open complaint(s)", Theme.DANGER, Icons.Type.ALERT_CIRCLE,
                        AdminDashboardFrame.COMPLAINTS, "urgent-open"},
                {o.pendingComplaints(), "complaint(s) waiting for review", Theme.WARNING, Icons.Type.COMPLAINTS,
                        AdminDashboardFrame.COMPLAINTS, "complaints-review"},
                {o.pendingRequests(), "request(s) in the intake queue", Theme.PRIMARY, Icons.Type.REQUESTS,
                        AdminDashboardFrame.REQUESTS, "intake-pending"},
                {metrics.pendingAppointmentApprovals(), "appointment(s) to approve", Theme.SUCCESS, Icons.Type.CALENDAR,
                        AdminDashboardFrame.APPOINTMENTS, "pending-appointments"},
                {o.pendingFeedback(), "feedback to review", Theme.VIOLET, Icons.Type.MESSAGE_SQUARE,
                        AdminDashboardFrame.FEEDBACK, "feedback-review"},
                {o.incompleteProfiles(), "incomplete resident profile(s)", Theme.GRAY_500, Icons.Type.PROFILE,
                        AdminDashboardFrame.PROFILES, "incomplete-profiles"}};
        attention.removeAll();
        attention.add(attentionHeader);
        int shown = 0;
        boolean critical = false;
        for (Object[] task : tasks) {
            int count = (int) task[0];
            if (count > 0) {
                shown++;
                critical |= task[2] == Theme.DANGER;
                attention.add(attentionChip(count, UiFactory.plural(count, (String) task[1]), (Color) task[2], (Icons.Type) task[3],
                        (String) task[4], (String) task[5]));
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

    private static void updatePerformance(JProgressBar progress, JLabel rate, JLabel details, JLabel openCount,
                                          int completed, int total, int open, String completionWord,
                                          String recordLabel) {
        double percentage = percentage(completed, total);
        progress.setValue((int) Math.round(percentage));
        String formattedRate = total == 0 ? "N/A" : String.format(Locale.US, "%.1f%%", percentage);
        rate.setText(formattedRate);
        rate.setToolTipText(total == 0 ? "No records were submitted in the selected period."
                : completed + " of " + total + " records are currently " + completionWord + ".");
        UiFactory.setAccessibleDescription(progress, total == 0
                ? "No records were submitted in the selected period."
                : completed + " of " + total + " records are currently " + completionWord + " ("
                + String.format(Locale.US, "%.1f%%", percentage) + ").");
        details.setText(total == 0
                ? "No records were submitted in this period."
                : String.format(Locale.US, "%,d of %,d records are currently %s (%.1f%%).",
                completed, total, completionWord, percentage));
        openCount.setText(String.format(Locale.US, "Open %s in this period: %,d", recordLabel, open));
    }

    static double percentage(int completed, int total) {
        if (total <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(100.0, completed * 100.0 / total));
    }

    /** Pill with the module icon, the count and what it counts; opens the module. */
    private JComponent attentionChip(int count, String text, Color color, Icons.Type icon, String page,
                                     String filter) {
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
                if (isFocusOwner()) {
                    g2.setColor(Theme.tint(Theme.PRIMARY, 0.55));
                    g2.setStroke(new java.awt.BasicStroke(2f));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, getHeight(), getHeight());
                }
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
        chip.setToolTipText("Open " + filterDescription(filter, page));
        UiFactory.setAccessibleName(chip, String.format("%,d %s", count, text));
        UiFactory.setAccessibleDescription(chip, "Open " + filterDescription(filter, page));
        chip.addActionListener(e -> {
            if (filter == null) {
                frame.showPage(page);
            } else {
                frame.showFilteredPage(page, filter);
            }
        });
        return chip;
    }

    private static String filterDescription(String filter, String page) {
        return switch (filter) {
            case "active-emergencies" -> "active emergency reports";
            case "urgent-open" -> "urgent and open complaints";
            case "complaints-review" -> "pending complaints awaiting review";
            case "intake-pending" -> "pending service requests in the intake queue";
            case "pending-appointments" -> "upcoming appointments pending approval";
            case "feedback-review" -> "feedback awaiting review";
            case "incomplete-profiles" -> "incomplete resident profiles";
            default -> page;
        };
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
