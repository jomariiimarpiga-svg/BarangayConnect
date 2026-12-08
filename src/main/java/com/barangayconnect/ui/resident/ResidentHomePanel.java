package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Announcement;
import com.barangayconnect.model.CommunityEvent;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.Transaction;
import com.barangayconnect.model.User;
import com.barangayconnect.service.DashboardService.ResidentOverview;
import com.barangayconnect.service.EmergencyReportService;
import com.barangayconnect.service.TransactionService;
import com.barangayconnect.ui.components.Avatar;
import com.barangayconnect.ui.components.Card;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.RecordList;
import com.barangayconnect.ui.components.ResponsiveGridLayout;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.components.WrappingLabel;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.awt.GridBagLayout;
import java.awt.GridBagConstraints;

/**
 * Resident Dashboard: a welcome banner with the resident's photo, Resident ID, purok and how
 * complete the profile is; quick actions for the four main services; counters from the
 * resident's own records; the latest announcements, upcoming events and a timeline of the
 * resident's recent activity. Nothing here is fixed text: every number and list is read from
 * the database each time the page is shown, and only the logged-in resident's own data is
 * displayed.
 */
public class ResidentHomePanel extends JPanel implements DashboardShell.Refreshable {

    private record HomeData(Resident profile, ResidentOverview overview, List<Announcement> announcements,
                            List<CommunityEvent> events, List<Transaction> activity, byte[] photo) {
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final AppContext context;
    private final User resident;
    private final ResidentDashboardFrame frame;

    private final Avatar photo = new Avatar(76, Theme.RESIDENT_ACCENT).ring(true);
    private final JLabel greeting = new JLabel(" ");
    private final JLabel nameLine = new JLabel(" ");
    private final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JLabel completionText = new JLabel(" ");
    private final JLabel completionHint = new JLabel(" ");
    private final ProgressBar completionBar = new ProgressBar();
    private final JButton profileButton = UiFactory.button("Complete My Profile", UiFactory.ButtonStyle.SECONDARY);
    private final JLabel pendingComplaints = new JLabel("0");
    private final JLabel activeRequests = new JLabel("0");
    private final JLabel upcomingAppointments = new JLabel("0");
    private final JLabel activeEmergencies = new JLabel("0");
    private final JLabel unread = new JLabel("0");
    private final RecordList<Announcement> announcements;
    private final RecordList<CommunityEvent> events;
    private final RecordList<Transaction> activity;

    public ResidentHomePanel(AppContext context, User resident, ResidentDashboardFrame frame) {
        super(new BorderLayout());
        this.context = context;
        this.resident = resident;
        this.frame = frame;
        setOpaque(false);

        announcements = new RecordList<Announcement>(a -> new RecordList.Row(Icons.Type.ANNOUNCEMENT,
                a.important() ? Theme.DANGER : Theme.PRIMARY, a.title(),
                a.publishAt().toLocalDate().format(UiFactory.DATE_LONG) + (a.category() == null ? "" : "  ·  " + a.category()),
                a.important() ? "Important" : null, null), "No announcements yet", Icons.Type.ANNOUNCEMENT)
                .onOpen(a -> RecordViewer.announcement(this, context, resident, a.id()));
        events = new RecordList<CommunityEvent>(e -> new RecordList.Row(Icons.Type.CALENDAR, Theme.SUCCESS, e.title(),
                e.date().format(DAY) + (e.start() == null ? "" : "  ·  " + e.start().format(TIME))
                        + (e.location() == null ? "" : "  ·  " + e.location()), null, null),
                "No upcoming events", Icons.Type.EVENT)
                .onOpen(e -> RecordViewer.event(this, context, resident, e.id()));
        activity = new RecordList<Transaction>(t -> new RecordList.Row(null, null, t.title() == null ? t.code() : t.title(),
                t.code() + "  ·  " + t.kind() + "  ·  " + UiFactory.relative(t.updatedAt()), t.status(), null),
                "No activity yet", Icons.Type.CLOCK).timeline()
                .onOpen(t -> RecordViewer.transaction(this, context, resident, t));

        JPanel column = UiFactory.verticalBox();
        column.add(buildWelcome());
        column.add(Box.createVerticalStrut(Theme.GAP));
        column.add(buildEmergencyShortcut());
        column.add(Box.createVerticalStrut(Theme.GAP));
        column.add(buildQuickActions());
        column.add(Box.createVerticalStrut(Theme.GAP));
        column.add(buildStats());
        column.add(Box.createVerticalStrut(Theme.GAP));
        JPanel lists = new JPanel(new ResponsiveGridLayout(3, 300, Theme.GAP, Theme.GAP));
        lists.setOpaque(false);
        lists.add(listCard("Latest Announcements", announcements, ResidentDashboardFrame.ANNOUNCEMENTS));
        lists.add(listCard("Upcoming Events", events, ResidentDashboardFrame.EVENTS));
        lists.add(listCard("Recent Activities", activity, ResidentDashboardFrame.ACTIVITIES));
        lists.setAlignmentX(LEFT_ALIGNMENT);
        column.add(lists);

        JPanel holder = new WidthTracking();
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

    private JComponent buildWelcome() {
        JPanel banner = new JPanel(new BorderLayout(20, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, Theme.HERO_START, w, h, Theme.HERO_END));
                g2.fillRoundRect(0, 0, w, h, Theme.RADIUS_LG * 2, Theme.RADIUS_LG * 2);
                // Soft decorative circles on the right.
                g2.setColor(new Color(255, 255, 255, 18));
                g2.fillOval(w - 210, -90, 260, 260);
                g2.fillOval(w - 120, h - 70, 160, 160);
                g2.dispose();
            }
        };
        banner.setOpaque(false);
        banner.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));

        JPanel holder = new JPanel(new GridBagLayout());
        holder.setOpaque(false);
        holder.add(photo);
        banner.add(holder, BorderLayout.WEST);

        JPanel text = UiFactory.verticalBox();
        greeting.setFont(Theme.FONT_DISPLAY);
        greeting.setForeground(Color.WHITE);
        nameLine.setFont(Theme.FONT);
        nameLine.setForeground(new Color(0xDCE8F5));
        chips.setOpaque(false);
        chips.setAlignmentX(LEFT_ALIGNMENT);
        text.add(greeting);
        text.add(Box.createVerticalStrut(2));
        text.add(nameLine);
        text.add(Box.createVerticalStrut(10));
        text.add(chips);
        JPanel textHolder = new JPanel(new GridBagLayout());
        textHolder.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        textHolder.add(text, c);
        banner.add(textHolder, BorderLayout.CENTER);

        // Profile completion on the right.
        JPanel completion = new JPanel(new BorderLayout(0, 8)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, 30));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
                g2.dispose();
            }
        };
        completion.setOpaque(false);
        completion.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        completion.setPreferredSize(new Dimension(270, 130));
        JPanel top = UiFactory.verticalBox();
        completionText.setFont(Theme.FONT_BOLD);
        completionText.setForeground(Color.WHITE);
        completionHint.setFont(Theme.FONT_SMALL);
        completionHint.setForeground(new Color(0xDCE8F5));
        top.add(completionText);
        top.add(Box.createVerticalStrut(8));
        completionBar.setAlignmentX(LEFT_ALIGNMENT);
        top.add(completionBar);
        top.add(Box.createVerticalStrut(6));
        top.add(completionHint);
        completion.add(top, BorderLayout.CENTER);
        profileButton.addActionListener(e -> frame.showPage(ResidentDashboardFrame.PROFILE));
        completion.add(profileButton, BorderLayout.SOUTH);
        JPanel completionHolder = new JPanel(new GridBagLayout());
        completionHolder.setOpaque(false);
        completionHolder.add(completion);
        banner.add(completionHolder, BorderLayout.EAST);
        banner.setAlignmentX(LEFT_ALIGNMENT);
        return banner;
    }

    /**
     * Emergency shortcut: always on the Dashboard, so reporting needs no navigation. The button
     * opens the existing emergency report form directly (same validation, submission and
     * confirmation as on the Emergency Report page).
     */
    private JComponent buildEmergencyShortcut() {
        Card card = new Card(new BorderLayout(14, 0), 0, Theme.RADIUS_LG);
        card.setName("resident.emergencyShortcut");
        card.accent(Theme.DANGER).surface(Theme.tint(Theme.DANGER, 0.04)).border(Theme.tint(Theme.DANGER, 0.3));
        card.setPadding(12, 16, 12, 16);
        card.add(new JLabel(Icons.chip(Icons.Type.EMERGENCY, 38, Theme.DANGER)), BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        text.add(UiFactory.label("Emergency? Report it to the barangay right away.", Theme.FONT_BOLD, Theme.TEXT));
        WrappingLabel warning = new WrappingLabel(EmergencyReportService.WARNING);
        warning.setFont(Theme.FONT_SMALL);
        warning.setForeground(Theme.GRAY_600);
        warning.setAlignmentX(LEFT_ALIGNMENT);
        text.add(warning);
        JPanel textHolder = new JPanel(new GridBagLayout());
        textHolder.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        textHolder.add(text, c);
        card.add(textHolder, BorderLayout.CENTER);
        JButton report = UiFactory.button("Report an Emergency", UiFactory.ButtonStyle.DANGER);
        report.setName("resident.reportEmergency");
        report.setIcon(Icons.get(Icons.Type.EMERGENCY, 16, Color.WHITE));
        report.setToolTipText("Opens the emergency report form");
        report.addActionListener(e -> frame.openEmergencyReport());
        JPanel buttonHolder = new JPanel(new GridBagLayout());
        buttonHolder.setOpaque(false);
        buttonHolder.add(report);
        card.add(buttonHolder, BorderLayout.EAST);
        card.setAlignmentX(LEFT_ALIGNMENT);
        return card;
    }

    private JComponent buildQuickActions() {
        JPanel grid = new JPanel(new ResponsiveGridLayout(4, 190, Theme.GAP, Theme.GAP));
        grid.setOpaque(false);
        grid.add(actionTile("File a Complaint", "Report a concern", Icons.Type.COMPLAINTS,
                Theme.WARNING, ResidentDashboardFrame.COMPLAINTS));
        grid.add(actionTile("Request a Service", "Certificates and IDs", Icons.Type.REQUESTS,
                Theme.PRIMARY, ResidentDashboardFrame.REQUESTS));
        grid.add(actionTile("Book an Appointment", "Visit the barangay hall", Icons.Type.CALENDAR,
                Theme.SUCCESS, ResidentDashboardFrame.APPOINTMENTS));
        grid.add(actionTile("Emergency Report", "Report an incident now", Icons.Type.EMERGENCY,
                Theme.DANGER, ResidentDashboardFrame.EMERGENCY));
        grid.setAlignmentX(LEFT_ALIGNMENT);
        return grid;
    }

    private JComponent actionTile(String title, String subtitle, Icons.Type icon, Color color, String page) {
        Card card = new Card(new BorderLayout(12, 0), 0, Theme.RADIUS_LG);
        card.setPadding(14, 14, 14, 12);
        if (color.equals(Theme.DANGER)) {
            card.accent(Theme.DANGER);
        }
        card.add(new JLabel(Icons.chip(icon, 40, color)), BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        JLabel titleLabel = UiFactory.label(title, Theme.FONT_BOLD, Theme.TEXT);
        titleLabel.setToolTipText(title);
        text.add(titleLabel);
        JLabel sub = UiFactory.label(subtitle, Theme.FONT_SMALL, Theme.GRAY_500);
        sub.setToolTipText(subtitle);
        text.add(sub);
        text.setMinimumSize(new Dimension(10, text.getPreferredSize().height));
        JPanel textHolder = new JPanel(new GridBagLayout());
        textHolder.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        textHolder.add(text, c);
        card.add(textHolder, BorderLayout.CENTER);
        card.setName("quick." + title);
        return UiFactory.clickable(card, "Open " + page, () -> frame.showPage(page));
    }

    private JComponent buildStats() {
        JPanel stats = new JPanel(new ResponsiveGridLayout(5, 150, Theme.GAP, Theme.GAP));
        stats.setOpaque(false);
        stats.add(link(UiFactory.statCard("Pending Complaints", pendingComplaints, Theme.WARNING,
                Icons.Type.COMPLAINTS), ResidentDashboardFrame.COMPLAINTS));
        stats.add(link(UiFactory.statCard("Active Requests", activeRequests, Theme.PRIMARY,
                Icons.Type.REQUESTS), ResidentDashboardFrame.REQUESTS));
        stats.add(link(UiFactory.statCard("Appointments", upcomingAppointments, Theme.SUCCESS,
                Icons.Type.CALENDAR), ResidentDashboardFrame.APPOINTMENTS));
        stats.add(link(UiFactory.statCard("Emergencies", activeEmergencies, Theme.DANGER,
                Icons.Type.EMERGENCY), ResidentDashboardFrame.EMERGENCY));
        stats.add(link(UiFactory.statCard("Unread Alerts", unread, Theme.VIOLET,
                Icons.Type.BELL), ResidentDashboardFrame.NOTIFICATIONS));
        stats.setAlignmentX(LEFT_ALIGNMENT);
        return stats;
    }

    /** Clicking a counter opens the page behind it. */
    private JComponent link(JPanel card, String page) {
        String tooltip = switch (page) {
            case ResidentDashboardFrame.COMPLAINTS -> "Your complaints that are still Pending";
            case ResidentDashboardFrame.REQUESTS -> "Your service requests that are not yet completed";
            case ResidentDashboardFrame.APPOINTMENTS -> "Your upcoming appointments";
            case ResidentDashboardFrame.EMERGENCY -> "Your emergency reports that are still active";
            default -> "Your unread notifications";
        };
        return UiFactory.clickable(card, tooltip, () -> frame.showPage(page));
    }

    private JComponent listCard(String title, JComponent list, String page) {
        Card card = new Card(new BorderLayout(0, 10), 0, Theme.RADIUS_LG);
        card.setPadding(16, 18, 14, 18);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel heading = UiFactory.heading(title);
        heading.setMinimumSize(new Dimension(0, 0)); // shrinks with "..." instead of covering "View all"
        header.add(heading, BorderLayout.CENTER);
        JButton all = UiFactory.linkButton("View all");
        all.setIcon(Icons.get(Icons.Type.CHEVRON_RIGHT, 14, Theme.PRIMARY));
        all.setHorizontalTextPosition(JButton.LEFT);
        all.addActionListener(e -> frame.showPage(page));
        header.add(all, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);
        list.setPreferredSize(new Dimension(260, 300));
        card.add(list, BorderLayout.CENTER);
        return card;
    }

    // ------------------------------------------------------------------ data

    @Override
    public void refresh() {
        UiFactory.runAsync(this, () -> {
            Resident profile = context.getResidentService().getOwnProfile(resident);
            return new HomeData(profile, context.getDashboardService().getResidentOverview(resident),
                    context.getAnnouncementService().listPublished(resident, null, null, 5),
                    context.getEventService().listForResidents(resident, true, null).stream().limit(5).toList(),
                    context.getTransactionService().listMine(resident, null, null, null,
                            TransactionService.Sort.RECENTLY_UPDATED).stream().limit(6).toList(),
                    context.getResidentService().getProfilePhoto(resident, profile));
        }, this::show);
    }

    private void show(HomeData data) {
        Resident p = data.profile();
        int hour = LocalTime.now().getHour();
        String partOfDay = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        greeting.setText(partOfDay + ", " + (p.hasName() ? p.getFirstName() : resident.getUsername()) + "!");
        nameLine.setText(p.hasName() ? p.getFullName() + "  ·  Welcome to your Resident Portal"
                : "Welcome to your Resident Portal");
        photo.setPerson(p.hasName() ? p.getFullName() : resident.getUsername());
        photo.setPhoto(data.photo());

        chips.removeAll();
        chips.add(chip(Icons.Type.TAG, "Resident ID: " + p.getResidentCode()));
        if (p.getPurok() != null) {
            chips.add(chip(Icons.Type.MAP_PIN, p.getPurok()));
        }
        if (p.getContactNumber() != null) {
            chips.add(chip(Icons.Type.PHONE, p.getContactNumber()));
        }
        chips.revalidate();

        int percent = completion(p, data.photo() != null);
        boolean complete = p.isProfileCompleted() && p.hasName();
        completionText.setText("Profile " + percent + "% complete");
        completionBar.setValue(percent);
        completionHint.setText(!complete ? "Complete your profile to use the services."
                : percent < 100 ? "Add a profile picture or e-mail to finish." : "Your profile is complete.");
        profileButton.setText(complete ? "View My Profile" : "Complete My Profile");

        ResidentOverview o = data.overview();
        pendingComplaints.setText(String.valueOf(o.pendingComplaints()));
        activeRequests.setText(String.valueOf(o.activeRequests()));
        upcomingAppointments.setText(String.valueOf(o.upcomingAppointments()));
        activeEmergencies.setText(String.valueOf(o.activeEmergencies()));
        unread.setText(String.valueOf(o.unreadNotifications()));
        announcements.setData(data.announcements());
        events.setData(data.events());
        activity.setData(data.activity());
    }

    /**
     * Share of the profile that is filled in: the nine required fields plus e-mail and picture.
     * Calculated from the resident's own record, never estimated.
     */
    public static int completion(Resident p, boolean hasPhoto) {
        Object[] fields = {p.getFirstName(), p.getLastName(), p.getBirthDate(), p.getGender(), p.getCivilStatus(),
                p.getContactNumber(), p.getAddress(), p.getPurok(), p.getNationality(), p.getEmail(),
                hasPhoto ? Boolean.TRUE : null};
        int filled = 0;
        for (Object field : fields) {
            if (field != null && !field.toString().isBlank()) {
                filled++;
            }
        }
        return Math.round(100f * filled / fields.length);
    }

    private static JComponent chip(Icons.Type icon, String text) {
        JLabel label = new JLabel(text, Icons.get(icon, 14, Color.WHITE), JLabel.LEFT) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, 34));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        label.setIconTextGap(6);
        label.setFont(Theme.FONT_SMALL_BOLD);
        label.setForeground(Color.WHITE);
        label.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 12));
        return label;
    }

    /** Thin rounded progress bar on the banner. */
    private static final class ProgressBar extends JComponent {
        private int value;

        ProgressBar() {
            setPreferredSize(new Dimension(230, 8));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));
        }

        void setValue(int value) {
            this.value = Math.max(0, Math.min(100, value));
            setToolTipText("Profile " + this.value + "% complete");
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(255, 255, 255, 50));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            int width = (int) Math.round(getWidth() * value / 100.0);
            if (width > 0) {
                g2.setColor(value == 100 ? new Color(0x7BE0B0) : Color.WHITE);
                g2.fillRoundRect(0, 0, Math.max(width, getHeight()), getHeight(), getHeight(), getHeight());
            }
            g2.dispose();
        }
    }

    /** Grows vertically in the scroll pane but always fits the window width. */
    private static final class WidthTracking extends JPanel implements javax.swing.Scrollable {
        WidthTracking() {
            super(new BorderLayout());
            setOpaque(false);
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
}
