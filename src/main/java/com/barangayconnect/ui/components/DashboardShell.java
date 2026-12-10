package com.barangayconnect.ui.components;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Notification;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.auth.LoginFrame;
import com.barangayconnect.ui.components.laf.ModernScrollBarUI;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Common window layout for both portals.
 *
 * <ul>
 *   <li><b>Sidebar</b>: logo and portal name, the pages of the role, an unread badge on
 *   Notifications, the signed-in user, Logout and the version. Pages are either top-level
 *   entries under a plain heading ({@link #addSection}) or children of a collapsible group
 *   ({@link #addGroup}). How the groups open and close is set per portal with
 *   {@link #setAccordionMode}: the Admin portal opens groups independently (several may be
 *   open), the Resident portal opens one group at a time. The sidebar can be collapsed to
 *   icons only; a group icon then opens a small flyout menu with the group's pages. The Admin
 *   portal uses a dark navy sidebar with a blue accent, the Resident portal a light sidebar
 *   with a green accent (the colors of the two sides of the Login Page).</li>
 *   <li><b>Account menu pages</b> ({@link #addAccountMenuPage}) such as Account Settings are
 *   registered like any other page but have no sidebar button; they open from the account
 *   menu in the upper right.</li>
 *   <li><b>Header</b>: collapse button, breadcrumb and page title, today's date, the
 *   notification bell with its dropdown, and the account menu.</li>
 * </ul>
 *
 * <p>Pages are created the first time they are opened. A page that implements
 * {@link Refreshable} reloads its data every time it is shown again, so it always shows the
 * current database state (for example after the Admin changed a status).</p>
 */
public abstract class DashboardShell extends JFrame {

    /** Pages that reload their data when they are shown again. */
    public interface Refreshable {
        void refresh();
    }

    /** Optional lifecycle hooks for page-scoped resources such as refresh timers. */
    public interface PageLifecycle {
        /** Called after this page becomes the visible card. */
        default void onPageShown() {
        }

        /** Called when navigation leaves this page. */
        default void onPageHidden() {
        }
    }

    /** Optional receiver for a concise filter requested by a dashboard shortcut. */
    public interface DashboardFilterable {
        void applyDashboardFilter(String filter);
    }

    /** Colors of one portal's sidebar. */
    private record SidebarStyle(Color background, Color text, Color muted, Color hover, Color active,
                                Color activeText, Color accent, Color divider, boolean dark) {
    }

    /*
     * Both portals use the official Navy Blue sidebar (deep navy in Dark Mode). The portal is
     * told apart by its accent: Royal Blue for the Admin portal, Teal Green for the Resident
     * portal (active indicator, active icon, avatar). All colors are theme tokens.
     */
    private static final SidebarStyle ADMIN_STYLE = new SidebarStyle(Theme.SIDEBAR, Theme.SIDEBAR_TEXT,
            Theme.SIDEBAR_MUTED, Theme.alpha(Color.WHITE, 16), Theme.alpha(Theme.SIDEBAR_HIGHLIGHT, 46), Color.WHITE,
            Theme.SIDEBAR_HIGHLIGHT, Theme.alpha(Color.WHITE, 30), true);
    private static final SidebarStyle RESIDENT_STYLE = new SidebarStyle(Theme.SIDEBAR, Theme.SIDEBAR_TEXT,
            Theme.SIDEBAR_MUTED, Theme.alpha(Color.WHITE, 16), Theme.alpha(Theme.SIDEBAR_TEAL, 46), Color.WHITE,
            Theme.SIDEBAR_TEAL, Theme.alpha(Color.WHITE, 30), true);

    /** How the collapsible navigation groups of the sidebar open and close. */
    public enum AccordionMode {
        /** Every group opens and closes on its own; several groups can stay open (Admin portal). */
        INDEPENDENT,
        /** Opening a group closes the group that was open; only one is open at a time (Resident portal). */
        SINGLE_EXPAND
    }

    private static final class PageEntry {
        private final Supplier<JComponent> factory;
        /** The sidebar button, or null for a page that opens only from the account menu. */
        private final NavButton button;
        private final Icons.Type icon;
        private final String section;
        /** The collapsible group that holds the button, or null for a top-level entry. */
        private final NavGroup group;
        private JComponent component;

        PageEntry(Supplier<JComponent> factory, NavButton button, Icons.Type icon, String section, NavGroup group) {
            this.factory = factory;
            this.button = button;
            this.icon = icon;
            this.section = section;
            this.group = group;
        }
    }

    protected final AppContext context;
    protected final User currentUser;

    private final SidebarStyle style;
    private final Color accent;
    private final Map<String, PageEntry> pages = new LinkedHashMap<>();
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final JPanel navPanel = UiFactory.verticalBox();
    private final JPanel sidebar = new JPanel(new BorderLayout());
    private final JLabel pageTitle = new JLabel();
    private final JLabel breadcrumb = new JLabel();
    private final BellButton bell = new BellButton();
    private ThemeToggleButton themeToggle;
    private final JLabel userName = new JLabel();
    private final JLabel userRole = new JLabel();
    private final Avatar headerAvatar;
    private final Avatar sidebarAvatar;
    private final JLabel sidebarName = new JLabel();
    private final JLabel sidebarRole = new JLabel();
    private final JPanel brandText = UiFactory.verticalBox();
    private final JPanel userCardText = UiFactory.verticalBox();
    private final JLabel versionLabel = new JLabel();
    private final List<JComponent> sectionHeadings = new java.util.ArrayList<>();
    private final Map<String, NavGroup> groups = new LinkedHashMap<>();
    private NavGroup currentGroup;
    private AccordionMode accordionMode = AccordionMode.INDEPENDENT;
    private NavButton logoutButton;
    private String currentSection = "";
    private String notificationsPage;
    private String currentPage;
    private boolean collapsed;
    private Timer collapseAnimation;
    private String creatingPageFilter;

    protected DashboardShell(AppContext context, User currentUser, String windowTitle) {
        super(windowTitle);
        this.context = context;
        this.currentUser = currentUser;
        this.style = currentUser.isAdmin() ? ADMIN_STYLE : RESIDENT_STYLE;
        this.accent = currentUser.isAdmin() ? Theme.ADMIN_ACCENT : Theme.RESIDENT_ACCENT;
        this.headerAvatar = new Avatar(34, accent);
        this.sidebarAvatar = new Avatar(34, style.accent());
        // The account's own Appearance setting (Light, Dark or System default) applies from here on.
        ThemeManager.apply(currentUser.getThemePreference());

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                // Closing the window is treated as a logout so it is recorded in the audit trail.
                context.getAuthenticationService().logout(currentUser);
                System.exit(0);
            }
        });
        setMinimumSize(new Dimension(1180, 700));
        setSize(1320, 820);
        setLocationRelativeTo(null);
        Image logo = loadLogo(64);
        if (logo != null) {
            setIconImage(logo);
        }

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildSidebar(), BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BACKGROUND);
        main.add(buildHeader(), BorderLayout.NORTH);
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_XL - 4, Theme.SPACE_XL, Theme.SPACE_LG,
                Theme.SPACE_XL));
        main.add(content, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);

        // The unread counter is refreshed every minute and whenever a page is opened.
        Timer timer = new Timer(60_000, e -> refreshUnreadCount());
        timer.start();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                timer.stop();
                PageEntry active = pages.get(currentPage);
                if (active != null && active.component instanceof PageLifecycle lifecycle) {
                    lifecycle.onPageHidden();
                }

                if (collapseAnimation != null) {
                    collapseAnimation.stop();
                }
                groups.values().forEach(NavGroup::stopAnimation);
            }
        });
        refreshAvatar();
    }

    // ------------------------------------------------------------------ pages

    /**
     * Adds a plain (not collapsible) heading such as "MAIN MENU". The next pages are top-level
     * sidebar entries until {@link #addGroup} starts a group.
     */
    protected void addSection(String title) {
        currentSection = title;
        currentGroup = null;
        navPanel.add(heading(title, navPanel.getComponentCount() == 0 ? 4 : 18));
    }

    /**
     * Starts a collapsible navigation group (heading button with an icon and a chevron). The
     * next pages added with {@link #addPage} become its submenu items.
     */
    protected void addGroup(String title, Icons.Type icon) {
        if (groups.isEmpty()) {
            navPanel.add(heading("Navigation", navPanel.getComponentCount() == 0 ? 4 : 18));
        }
        currentSection = title;
        NavGroup group = new NavGroup(title, icon);
        groups.put(title, group);
        currentGroup = group;
        navPanel.add(group.header);
        navPanel.add(group.body);
        navPanel.add(Box.createVerticalStrut(2));
    }

    private JComponent heading(String title, int top) {
        JLabel heading = new JLabel(title.toUpperCase(Locale.ROOT));
        heading.setFont(Theme.FONT_CAPTION);
        heading.setForeground(style.muted());
        heading.setBorder(BorderFactory.createEmptyBorder(top, 12, 6, 0));
        heading.setAlignmentX(LEFT_ALIGNMENT);
        heading.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        sectionHeadings.add(heading);
        return heading;
    }

    /** Sets how the collapsible groups behave (call before the first page is shown). */
    protected void setAccordionMode(AccordionMode mode) {
        this.accordionMode = mode == null ? AccordionMode.INDEPENDENT : mode;
    }

    public AccordionMode getAccordionMode() {
        return accordionMode;
    }

    /**
     * Registers a page and its sidebar button (inside the current group, if any). The page is
     * built when it is first opened.
     */
    protected void addPage(String title, Icons.Type icon, Supplier<JComponent> factory) {
        NavButton button = new NavButton(title, icon, currentGroup != null);
        button.addActionListener(e -> showPage(title));
        JPanel target = currentGroup == null ? navPanel : currentGroup.body.inner;
        target.add(button);
        target.add(Box.createVerticalStrut(2));
        PageEntry entry = new PageEntry(factory, button, icon, currentSection, currentGroup);
        pages.put(title, entry);
        if (currentGroup != null) {
            currentGroup.entries.add(entry);
        }
    }

    /**
     * Registers a page that has no sidebar button and opens from the account menu in the upper
     * right (for example Account Settings). It is otherwise a normal page: same lazy creation,
     * same refresh and same {@link #showPage} navigation.
     */
    protected void addAccountMenuPage(String title, Icons.Type icon, Supplier<JComponent> factory) {
        pages.put(title, new PageEntry(factory, null, icon, "Account", null));
    }

    /** The created component of a page, or null if the page was not opened yet. */
    protected JComponent getPageComponent(String title) {
        PageEntry entry = pages.get(title);
        return entry == null ? null : entry.component;
    }

    /** Whether the page has a button in the sidebar (false for account menu pages). */
    public boolean isInSidebar(String title) {
        PageEntry entry = pages.get(title);
        return entry != null && entry.button != null;
    }

    /** Titles of the collapsible navigation groups, in sidebar order. */
    public List<String> getGroupTitles() {
        return List.copyOf(groups.keySet());
    }

    /** Titles of the pages inside one navigation group, in sidebar order. */
    public List<String> getGroupPages(String group) {
        NavGroup g = groups.get(group);
        return g == null ? List.of() : g.entries.stream().map(e -> e.button.title).toList();
    }

    /** The group that holds the page in the sidebar, or null for a top-level or account menu page. */
    public String getGroupOf(String page) {
        PageEntry entry = pages.get(page);
        return entry == null || entry.group == null ? null : entry.group.title;
    }

    public boolean isGroupExpanded(String group) {
        NavGroup g = groups.get(group);
        return g != null && g.expanded;
    }

    /**
     * Opens or closes a navigation group, as a click on its heading does. With the sidebar
     * collapsed to icons, a click opens the group's flyout menu instead.
     */
    public void toggleGroup(String group) {
        NavGroup g = groups.get(group);
        if (g == null) {
            return;
        }
        if (collapsed) {
            showFlyout(g);
            return;
        }
        setGroupExpanded(g, !g.expanded, true);
    }

    /** Opens or closes a group without animation (initial state of a portal). */
    protected void setGroupExpanded(String group, boolean expand) {
        NavGroup g = groups.get(group);
        if (g != null) {
            setGroupExpanded(g, expand, false);
        }
    }

    private void setGroupExpanded(NavGroup group, boolean expand, boolean animate) {
        if (expand && accordionMode == AccordionMode.SINGLE_EXPAND) {
            for (NavGroup other : groups.values()) {
                if (other != group && other.expanded) {
                    other.expanded = false;
                    other.animateTo(0, animate);
                }
            }
        }
        if (group.expanded == expand) {
            return;
        }
        group.expanded = expand;
        group.animateTo(expand ? 1 : 0, animate);
    }

    /** Flyout used in icon-only mode: the group's pages in a small menu next to the group icon. */
    private void showFlyout(NavGroup group) {
        JPopupMenu menu = new JPopupMenu();
        menu.setName("bc.navFlyout");
        JLabel head = UiFactory.label(group.title.toUpperCase(Locale.ROOT), Theme.FONT_CAPTION, Theme.GRAY_500);
        head.setBorder(BorderFactory.createEmptyBorder(8, 14, 6, 18));
        menu.add(head);
        for (PageEntry entry : group.entries) {
            String title = entry.button.title;
            boolean active = title.equals(currentPage);
            JMenuItem item = new JMenuItem(entry.button.badge > 0 ? title + "  (" + entry.button.badge + ")" : title,
                    Icons.get(entry.icon, 16, active ? accent : Theme.GRAY_600));
            item.setName("flyout." + title);
            item.setIconTextGap(10);
            item.setFont(active ? Theme.FONT_BOLD : Theme.FONT);
            item.setForeground(active ? Theme.ink(accent, 0.25) : Theme.TEXT);
            item.addActionListener(e -> showPage(title));
            menu.add(item);
        }
        menu.show(group.header, group.header.getWidth() + 10, 0);
    }

    /** The page opened by the notification bell. */
    protected void setNotificationsPage(String title) {
        this.notificationsPage = title;
    }

    public void showPage(String title) {
        showPage(title, null);
    }

    /**
     * Opens a page and optionally applies a dashboard shortcut filter before it refreshes.
     *
     * @param title page title already registered in this shell
     * @param filter short module-specific filter key, or null for ordinary navigation
     */
    public void showPage(String title, String filter) {
        PageEntry entry = pages.get(title);
        if (entry == null) {
            return;
        }
        PageEntry previous = pages.get(currentPage);
        if (previous != null && previous != entry && previous.component instanceof PageLifecycle lifecycle) {
            lifecycle.onPageHidden();
        }
        boolean created = entry.component == null;
        if (created) {
            creatingPageFilter = filter;
            try {
                entry.component = entry.factory.get();
            } finally {
                creatingPageFilter = null;
            }
            content.add(entry.component, title);
        } else {
            if (filter != null && entry.component instanceof DashboardFilterable filterable) {
                filterable.applyDashboardFilter(filter);
            }
            if (entry.component instanceof Refreshable refreshable) {
                refreshable.refresh();
            }
        }
        pages.values().forEach(p -> {
            if (p.button != null) {
                p.button.setActive(p == entry);
            }
        });
        for (NavGroup group : groups.values()) {
            group.header.setContainsActive(group == entry.group);
        }
        if (entry.group != null) {
            // The parent group of the active page is always opened (in single-expand mode
            // this closes the group that was open before).
            setGroupExpanded(entry.group, true, !collapsed && isShowing());
        }
        pageTitle.setText(title);
        breadcrumb.setText((currentUser.isAdmin() ? "Admin Portal" : "Resident Portal")
                + (entry.section.isBlank() ? "" : "  /  " + capitalize(entry.section)));
        currentPage = title;
        cardLayout.show(content, title);
        if (entry.component instanceof PageLifecycle lifecycle) {
            lifecycle.onPageShown();
        }
        refreshUnreadCount();
    }

    /** Filter requested while a lazily created page is being constructed. */
    protected String getCreatingPageFilter() {
        return creatingPageFilter;
    }

    /** The title of the page on screen. */
    public String getCurrentPage() {
        return currentPage;
    }

    /** Titles of all pages, in sidebar order (used by tests that open every page). */
    public java.util.List<String> getPageTitles() {
        return java.util.List.copyOf(pages.keySet());
    }

    /** Reloads the unread notification count shown on the bell and in the sidebar. */
    public void refreshUnreadCount() {
        UiFactory.runAsync(null, () -> context.getNotificationService().countUnread(currentUser), count -> {
            bell.setCount(count);
            bell.setToolTipText(count == 0 ? "No unread notifications" : UiFactory.plural(count, count + " unread notification(s)"));
            PageEntry entry = notificationsPage == null ? null : pages.get(notificationsPage);
            if (entry != null && entry.button != null) {
                entry.button.setBadge(count);
                if (entry.group != null) {
                    entry.group.header.repaint();
                }
            }
        });
    }

    /** Updates the name shown in the header and sidebar (after a resident completes the profile). */
    public void refreshUserName() {
        String name = currentUser.getFullName();
        String role = currentUser.isAdmin() ? "Administrator" : "Resident";
        userName.setText(name);
        userRole.setText(role);
        sidebarName.setText(name);
        sidebarRole.setText(role + "  ·  @" + currentUser.getUsername());
        headerAvatar.setPerson(name);
        sidebarAvatar.setPerson(name);
    }

    /** Reloads the profile picture of a resident (after it was changed in My Profile). */
    public void refreshAvatar() {
        refreshUserName();
        if (!currentUser.isResident()) {
            return;
        }
        UiFactory.runAsync(null, () -> {
            var profile = context.getResidentService().getOwnProfile(currentUser);
            return context.getResidentService().getProfilePhoto(currentUser, profile);
        }, photo -> {
            headerAvatar.setPhoto(photo);
            sidebarAvatar.setPhoto(photo);
        });
    }

    // ------------------------------------------------------------------ sidebar

    private JComponent buildSidebar() {
        sidebar.setBackground(style.background());
        sidebar.setPreferredSize(new Dimension(Theme.SIDEBAR_WIDTH, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, style.dark() ? 0 : 1, Theme.BORDER),
                BorderFactory.createEmptyBorder(16, 12, 12, 12)));

        // Brand: logo, application name and portal.
        JPanel brand = new JPanel(new BorderLayout(10, 0));
        brand.setOpaque(false);
        Image logo = loadLogo(36);
        JLabel logoLabel = new JLabel(logo == null ? Icons.chip(Icons.Type.HOME, 36, accent) : new ImageIcon(logo));
        brand.add(logoLabel, BorderLayout.WEST);
        JLabel name = new JLabel("BarangayConnect");
        name.setFont(Theme.FONT_HEADING.deriveFont(16f));
        name.setForeground(style.dark() ? Color.WHITE : Theme.NAVY);
        JLabel portal = new JLabel((currentUser.isAdmin() ? "Admin Portal" : "Resident Portal") + "  ·  "
                + context.getConfig().getBarangayName().replace("Barangay ", ""));
        portal.setFont(Theme.FONT_SMALL);
        portal.setForeground(style.muted());
        brandText.add(name);
        brandText.add(portal);
        brand.add(brandText, BorderLayout.CENTER);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 6, 16, 0));
        sidebar.add(brand, BorderLayout.NORTH);

        // Scrollable that follows the viewport width, so the menu buttons are never
        // partly hidden behind the scrollbar when the menu is taller than the window.
        JPanel navHolder = new ViewportWidthPanel();
        navHolder.setOpaque(false);
        navHolder.add(navPanel, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(navHolder, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(6, 0));
        scroll.getVerticalScrollBar().setUI(style.dark()
                ? new ModernScrollBarUI(Theme.alpha(Color.WHITE, 40), Theme.alpha(Color.WHITE, 70), null)
                : new ModernScrollBarUI(Theme.GRAY_200, Theme.GRAY_300, null));
        sidebar.add(scroll, BorderLayout.CENTER);

        // Bottom: signed-in user, Logout and the version.
        JPanel bottom = UiFactory.verticalBox();
        bottom.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, style.divider()),
                BorderFactory.createEmptyBorder(12, 0, 0, 0)));
        JPanel userCard = new JPanel(new BorderLayout(10, 0));
        userCard.setOpaque(false);
        userCard.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 0));
        userCard.setAlignmentX(LEFT_ALIGNMENT);
        userCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        userCard.add(sidebarAvatar, BorderLayout.WEST);
        sidebarName.setFont(Theme.FONT_BOLD);
        sidebarName.setForeground(style.dark() ? Color.WHITE : Theme.TEXT);
        sidebarRole.setFont(Theme.FONT_SMALL);
        sidebarRole.setForeground(style.muted());
        userCardText.add(sidebarName);
        userCardText.add(sidebarRole);
        userCard.add(userCardText, BorderLayout.CENTER);
        bottom.add(userCard);
        logoutButton = new NavButton("Logout", Icons.Type.LOGOUT, false);
        logoutButton.addActionListener(e -> logout());
        bottom.add(logoutButton);
        versionLabel.setText("Version " + context.getConfig().getAppVersion());
        versionLabel.setFont(Theme.FONT_SMALL);
        versionLabel.setForeground(style.muted());
        versionLabel.setBorder(BorderFactory.createEmptyBorder(8, 12, 0, 0));
        bottom.add(versionLabel);
        sidebar.add(bottom, BorderLayout.SOUTH);
        return sidebar;
    }

    /** Collapses the sidebar to icons only, or expands it again. */
    public void toggleSidebar() {
        setSidebarCollapsed(!collapsed);
    }

    public void setSidebarCollapsed(boolean collapse) {
        if (collapse == collapsed) {
            return;
        }
        collapsed = collapse;
        int from = sidebar.getPreferredSize().width;
        int to = collapse ? Theme.SIDEBAR_COLLAPSED_WIDTH : Theme.SIDEBAR_WIDTH;
        if (!collapse) {
            applyCollapsed(false);
        }
        if (collapseAnimation != null) {
            collapseAnimation.stop();
        }
        long start = System.currentTimeMillis();
        collapseAnimation = new Timer(12, null);
        collapseAnimation.addActionListener(e -> {
            double t = Math.min(1, (System.currentTimeMillis() - start) / 160.0);
            double eased = 1 - Math.pow(1 - t, 3);
            sidebar.setPreferredSize(new Dimension((int) Math.round(from + (to - from) * eased), 0));
            sidebar.revalidate();
            if (t >= 1) {
                collapseAnimation.stop();
                if (collapse) {
                    applyCollapsed(true);
                }
            }
        });
        collapseAnimation.start();
    }

    public boolean isSidebarCollapsed() {
        return collapsed;
    }

    private void applyCollapsed(boolean collapse) {
        brandText.setVisible(!collapse);
        userCardText.setVisible(!collapse);
        versionLabel.setVisible(!collapse);
        for (JComponent heading : sectionHeadings) {
            heading.setVisible(!collapse);
        }
        for (PageEntry entry : pages.values()) {
            if (entry.button != null && entry.group == null) {
                entry.button.setCompact(collapse);
            }
        }
        for (NavGroup group : groups.values()) {
            group.header.setCompact(collapse);
            group.body.setHiddenByCompactMode(collapse);
        }
        logoutButton.setCompact(collapse);
        sidebar.revalidate();
        sidebar.repaint();
    }

    private static Image loadLogo(int size) {
        try {
            java.net.URL url = DashboardShell.class.getResource("/images/logo.png");
            if (url == null) {
                return null;
            }
            Image image = javax.imageio.ImageIO.read(url);
            return image == null ? null : image.getScaledInstance(size, size, Image.SCALE_SMOOTH);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ header

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(Theme.HEADER);
        header.setPreferredSize(new Dimension(0, Theme.HEADER_HEIGHT));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(0, 14, 0, 20)));

        JButton toggle = UiFactory.iconButton(Icons.Type.MENU, "Collapse or expand the menu");
        toggle.setName("bc.sidebarToggle");
        toggle.addActionListener(e -> toggleSidebar());
        JPanel left = new JPanel(new BorderLayout(10, 0));
        left.setOpaque(false);
        JPanel toggleHolder = new JPanel(new java.awt.GridBagLayout());
        toggleHolder.setOpaque(false);
        toggleHolder.add(toggle);
        left.add(toggleHolder, BorderLayout.WEST);
        JPanel titles = new JPanel(new java.awt.GridBagLayout());
        titles.setOpaque(false);
        JPanel titleColumn = UiFactory.verticalBox();
        breadcrumb.setFont(Theme.FONT_SMALL);
        breadcrumb.setForeground(Theme.GRAY_500);
        pageTitle.setFont(Theme.FONT_TITLE);
        pageTitle.setForeground(Theme.TEXT);
        titleColumn.add(breadcrumb);
        titleColumn.add(pageTitle);
        titles.add(titleColumn);
        left.add(titles, BorderLayout.CENTER);
        header.add(left, BorderLayout.WEST);

        JLabel today = new JLabel(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy",
                Locale.ENGLISH)));
        today.setIcon(Icons.get(Icons.Type.CALENDAR, 16, Theme.GRAY_400));
        today.setIconTextGap(6);
        today.setFont(Theme.FONT_SMALL);
        today.setForeground(Theme.GRAY_500);

        themeToggle = new ThemeToggleButton();
        themeToggle.setName("bc.themeToggle");

        bell.addActionListener(e -> showNotificationDropdown());
        bell.getAccessibleContext().setAccessibleName("Notifications");
        bell.setName("bc.bell");

        JPanel account = buildAccountChip();

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);
        right.add(today);
        right.add(divider());
        right.add(themeToggle);
        right.add(bell);
        right.add(divider());
        right.add(account);
        JPanel rightHolder = new JPanel(new java.awt.GridBagLayout());
        rightHolder.setOpaque(false);
        rightHolder.add(right);
        header.add(rightHolder, BorderLayout.EAST);
        return header;
    }

    private static JComponent divider() {
        JPanel line = new JPanel();
        line.setBackground(Theme.BORDER);
        line.setPreferredSize(new Dimension(1, 26));
        return line;
    }

    private JPanel buildAccountChip() {
        JPanel chip = new JPanel(new BorderLayout(10, 0)) {
            private boolean hover;

            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hover = false;
                        repaint();
                    }

                    @Override
                    public void mouseClicked(MouseEvent e) {
                        showAccountMenu((Component) e.getSource());
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (hover) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.GRAY_100);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                    g2.dispose();
                }
            }
        };
        chip.setName("bc.accountMenu");
        chip.setOpaque(false);
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.setToolTipText("Account menu");
        chip.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 8));
        chip.add(headerAvatar, BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        userName.setFont(Theme.FONT_BOLD);
        userName.setForeground(Theme.TEXT);
        userRole.setFont(Theme.FONT_SMALL);
        userRole.setForeground(Theme.GRAY_500);
        text.add(userName);
        text.add(userRole);
        chip.add(text, BorderLayout.CENTER);
        chip.add(new JLabel(Icons.get(Icons.Type.CHEVRON_DOWN, 16, Theme.GRAY_400)), BorderLayout.EAST);
        return chip;
    }

    private void showAccountMenu(Component anchor) {
        JPopupMenu menu = new JPopupMenu();
        menu.setName("bc.accountPopup");
        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(8, 14, 10, 18));
        Avatar avatar = new Avatar(40, accent);
        avatar.setPerson(currentUser.getFullName());
        top.add(avatar, BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        text.add(UiFactory.label(currentUser.getFullName(), Theme.FONT_BOLD, Theme.TEXT));
        text.add(UiFactory.label("@" + currentUser.getUsername() + "  ·  "
                + (currentUser.isAdmin() ? "Administrator" : "Resident"), Theme.FONT_SMALL, Theme.GRAY_500));
        top.add(text, BorderLayout.CENTER);
        menu.add(top);
        menu.addSeparator();
        for (String page : new String[]{"My Profile", "Account Settings", notificationsPage}) {
            if (page != null && pages.containsKey(page)) {
                PageEntry entry = pages.get(page);
                JMenuItem item = new JMenuItem(page, Icons.get(entry.icon, 16, Theme.GRAY_500));
                item.setName("account." + page);
                item.setIconTextGap(10);
                item.addActionListener(e -> showPage(page));
                menu.add(item);
            }
        }
        menu.addSeparator();
        JMenuItem logout = new JMenuItem("Log out", Icons.get(Icons.Type.LOGOUT, 16, Theme.DANGER));
        logout.setForeground(Theme.DANGER);
        logout.setIconTextGap(10);
        logout.addActionListener(e -> logout());
        menu.add(logout);
        menu.show(anchor, anchor.getWidth() - menu.getPreferredSize().width, anchor.getHeight() + 6);
    }

    /** Dropdown under the bell: the latest notifications, "Mark all as read" and "View all". */
    private void showNotificationDropdown() {
        UiFactory.runAsync(bell, () -> context.getNotificationService().listMine(currentUser, false, null),
                list -> {
                    JPopupMenu popup = new JPopupMenu();
                    popup.setName("bc.notificationPopup");
                    popup.setBorder(BorderFactory.createLineBorder(Theme.BORDER_STRONG));
                    popup.add(new NotificationDropdown(list.stream().limit(6).toList(),
                            list.stream().filter(n -> !n.read()).count(), popup));
                    popup.show(bell, bell.getWidth() - 380, bell.getHeight() + 8);
                });
    }

    private final class NotificationDropdown extends JPanel {
        NotificationDropdown(List<Notification> latest, long unread, JPopupMenu popup) {
            super(new BorderLayout());
            setBackground(Theme.SURFACE);
            setPreferredSize(new Dimension(380, latest.isEmpty() ? 220 : Math.min(460, 110 + latest.size() * 64)));

            JPanel head = new JPanel(new BorderLayout());
            head.setOpaque(false);
            head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                    BorderFactory.createEmptyBorder(12, 16, 12, 12)));
            JLabel title = UiFactory.label("Notifications", Theme.FONT_HEADING, Theme.TEXT);
            if (unread > 0) {
                title.setText("<html>Notifications&nbsp; <font color='" + Theme.hex(Theme.PRIMARY) + "'>" + unread + " new</font></html>");
            }
            head.add(title, BorderLayout.WEST);
            JButton markAll = UiFactory.linkButton("Mark all as read");
            markAll.setEnabled(unread > 0);
            markAll.addActionListener(e -> UiFactory.runAsync(markAll,
                    () -> context.getNotificationService().markAllRead(currentUser), count -> {
                        popup.setVisible(false);
                        refreshUnreadCount();
                        UiFactory.toast(DashboardShell.this, UiFactory.plural(count, count + " notification(s) marked as read."),
                                Dialogs.Kind.SUCCESS);
                        if (notificationsPage != null && notificationsPage.equals(currentPage)) {
                            showPage(notificationsPage);
                        }
                    }));
            head.add(markAll, BorderLayout.EAST);
            add(head, BorderLayout.NORTH);

            if (latest.isEmpty()) {
                add(new PagedTablePanel.EmptyState(Icons.Type.BELL, "You're all caught up",
                        "New notifications will appear here."), BorderLayout.CENTER);
            } else {
                // The list follows the popup width, so long titles end with "..." instead of running off.
                ViewportWidthPanel list = new ViewportWidthPanel();
                list.setOpaque(false);
                JPanel rows = UiFactory.verticalBox();
                for (Notification n : latest) {
                    rows.add(item(n, popup));
                }
                list.add(rows, BorderLayout.NORTH);
                JScrollPane scroll = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                        ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
                scroll.setBorder(BorderFactory.createEmptyBorder());
                scroll.getViewport().setBackground(Theme.SURFACE);
                add(scroll, BorderLayout.CENTER);
            }

            JButton all = UiFactory.linkButton("View all notifications");
            all.addActionListener(e -> {
                popup.setVisible(false);
                if (notificationsPage != null) {
                    showPage(notificationsPage);
                }
            });
            JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 8));
            foot.setBackground(Theme.GRAY_50);
            foot.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));
            foot.add(all);
            add(foot, BorderLayout.SOUTH);
        }

        private JComponent item(Notification n, JPopupMenu popup) {
            JPanel row = new JPanel(new BorderLayout(10, 0)) {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    if (!n.read()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(Theme.PRIMARY);
                        g2.fillOval(getWidth() - 18, 18, 8, 8);
                        g2.dispose();
                    }
                }
            };
            row.setBackground(n.read() ? Theme.SURFACE : Theme.tint(Theme.PRIMARY, 0.06));
            row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.GRAY_100),
                    BorderFactory.createEmptyBorder(10, 16, 10, 26)));
            row.add(new JLabel(Icons.chip(moduleIcon(n.module()), 32, n.read() ? Theme.GRAY_400 : Theme.PRIMARY)),
                    BorderLayout.WEST);
            JPanel text = UiFactory.verticalBox();
            JLabel title = UiFactory.label(n.title(), n.read() ? Theme.FONT : Theme.FONT_BOLD, Theme.TEXT);
            JLabel message = UiFactory.label(n.message(), Theme.FONT_SMALL, Theme.GRAY_500);
            title.setToolTipText(n.title());
            message.setToolTipText(n.message());
            for (JLabel label : new JLabel[]{title, message}) {
                label.setMinimumSize(new Dimension(0, label.getPreferredSize().height));
                label.setPreferredSize(new Dimension(250, label.getPreferredSize().height));
            }
            JLabel time = UiFactory.label(UiFactory.relative(n.createdAt()), Theme.FONT_SMALL, Theme.GRAY_400);
            text.add(title);
            text.add(message);
            text.add(time);
            row.add(text, BorderLayout.CENTER);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            row.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    row.setBackground(Theme.GRAY_50);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    row.setBackground(n.read() ? Theme.SURFACE : Theme.tint(Theme.PRIMARY, 0.06));
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    popup.setVisible(false);
                    UiFactory.runAsync(null, () -> context.getNotificationService().markRead(currentUser, n.id()),
                            done -> {
                                refreshUnreadCount();
                                if (notificationsPage != null) {
                                    showPage(notificationsPage);
                                }
                            });
                }
            });
            return row;
        }
    }

    /** Icon of a notification's module (complaints, requests, appointments ...). */
    public static Icons.Type moduleIcon(String module) {
        if (module == null) {
            return Icons.Type.BELL;
        }
        return switch (module.toUpperCase(Locale.ROOT)) {
            case "COMPLAINT" -> Icons.Type.COMPLAINTS;
            case "REQUEST", "SERVICE_REQUEST" -> Icons.Type.REQUESTS;
            case "APPOINTMENT" -> Icons.Type.CALENDAR;
            case "EMERGENCY" -> Icons.Type.EMERGENCY;
            case "ANNOUNCEMENT" -> Icons.Type.ANNOUNCEMENT;
            case "EVENT" -> Icons.Type.EVENT;
            case "LOST_FOUND" -> Icons.Type.SEARCH;
            case "FEEDBACK" -> Icons.Type.FEEDBACK;
            default -> Icons.Type.BELL;
        };
    }

    private static String capitalize(String text) {
        StringBuilder result = new StringBuilder();
        for (String word : text.toLowerCase(Locale.ROOT).split(" ")) {
            if (!word.isEmpty()) {
                result.append(result.length() == 0 ? "" : " ")
                        .append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return result.toString();
    }

    // ------------------------------------------------------------------ logout

    /** Asks for confirmation and logs out (used by the sidebar and by My Profile). */
    public void requestLogout() {
        logout();
    }

    private void logout() {
        if (!UiFactory.confirm(this, "Log out", "Do you want to log out of BarangayConnect?", "Log out")) {
            return;
        }
        context.getAuthenticationService().logout(currentUser);
        dispose();
        // Nobody is logged in on the Login Page: it follows the device again.
        ThemeManager.apply(com.barangayconnect.model.ThemePreference.SYSTEM);
        new LoginFrame(context).setVisible(true);
    }

    // ------------------------------------------------------------------ components

    /** Sidebar button: icon, label, optional count badge, hover and active states. */
    private final class NavButton extends JButton {
        private final Icons.Type iconType;
        private final String title;
        /** Submenu item of a group: smaller icon, indented, regular weight until active. */
        private final boolean child;
        private boolean active;
        private boolean compact;
        private int badge;

        NavButton(String text, Icons.Type icon, boolean child) {
            super(text);
            this.title = text;
            this.iconType = icon;
            this.child = child;
            setName("nav." + text);
            setIconTextGap(child ? 10 : 12);
            setHorizontalAlignment(SwingConstants.LEFT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(normalBorder());
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, child ? 36 : 40));
            setAlignmentX(LEFT_ALIGNMENT);
            setRolloverEnabled(true);
            getAccessibleContext().setAccessibleName(text);
            if (child) {
                setToolTipText(text); // full name, in case a long label is shortened with "..."
            }
            updateColors();
        }

        private javax.swing.border.Border normalBorder() {
            return child ? BorderFactory.createEmptyBorder(8, 33, 8, 8) : BorderFactory.createEmptyBorder(9, 12, 9, 12);
        }

        void setActive(boolean active) {
            this.active = active;
            updateColors();
        }

        void setBadge(int count) {
            this.badge = count;
            repaint();
        }

        void setCompact(boolean compact) {
            this.compact = compact;
            setText(compact ? "" : title);
            setToolTipText(compact ? title : null);
            setHorizontalAlignment(compact ? SwingConstants.CENTER : SwingConstants.LEFT);
            setBorder(compact ? BorderFactory.createEmptyBorder(9, 0, 9, 0) : normalBorder());
        }

        private void updateColors() {
            Color color = active ? style.activeText() : style.text();
            setForeground(color);
            setFont(child && !active ? Theme.FONT : Theme.FONT_BOLD);
            setIcon(Icons.get(iconType, child ? 16 : 18, active ? (style.dark() ? Color.WHITE : style.accent()) : color));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (active || getModel().isRollover()) {
                g2.setColor(active ? style.active() : style.hover());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                if (active) {
                    g2.setColor(style.accent());
                    g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3); // thin active indicator
                }
            }
            if (badge > 0) {
                paintCountBadge(g2, badge, compact ? getWidth() - 2 : getWidth() - 10, compact, getHeight());
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Red count pill (unread notifications) whose right edge is at {@code right}. */
    private static void paintCountBadge(Graphics2D g2, int count, int right, boolean top, int height) {
        String text = count > 99 ? "99+" : String.valueOf(count);
        g2.setFont(Theme.FONT_SMALL_BOLD.deriveFont(Font.BOLD, 11f));
        int w = Math.max(20, g2.getFontMetrics().stringWidth(text) + 10);
        int h = 18;
        int x = right - w;
        int y = top ? 2 : (height - h) / 2;
        g2.setColor(Theme.DANGER_FILL);
        g2.fillRoundRect(x, y, w, h, h, h);
        g2.setColor(Color.WHITE);
        g2.drawString(text, x + (w - g2.getFontMetrics().stringWidth(text)) / 2, y + 13);
    }

    /** One collapsible group of the sidebar: its heading button and its animated submenu. */
    private final class NavGroup {
        private final String title;
        private final Icons.Type icon;
        private final GroupHeader header;
        private final GroupBody body = new GroupBody();
        private final List<PageEntry> entries = new java.util.ArrayList<>();
        private boolean expanded;
        private Timer animation;

        NavGroup(String title, Icons.Type icon) {
            this.title = title;
            this.icon = icon;
            this.header = new GroupHeader(this);
            header.addActionListener(e -> toggleGroup(title));
        }

        int unread() {
            return entries.stream().mapToInt(e -> e.button.badge).sum();
        }

        void stopAnimation() {
            if (animation != null) {
                animation.stop();
            }
        }

        /** Opens (1) or closes (0) the submenu, with a short eased height animation. */
        void animateTo(double target, boolean animate) {
            stopAnimation();
            header.updateState();
            if (!animate) {
                body.setProgress(target);
                navChanged();
                return;
            }
            double from = body.progress;
            long start = System.currentTimeMillis();
            animation = new Timer(12, null);
            animation.addActionListener(e -> {
                double t = Math.min(1, (System.currentTimeMillis() - start) / 180.0);
                double eased = 1 - Math.pow(1 - t, 3);
                body.setProgress(from + (target - from) * eased);
                navChanged();
                if (t >= 1) {
                    animation.stop();
                }
            });
            animation.start();
        }

        private void navChanged() {
            header.repaint();
            navPanel.revalidate();
            navPanel.repaint();
        }
    }

    /** Heading button of a group: icon, title and a chevron that turns as the group opens. */
    private final class GroupHeader extends JButton {
        private final NavGroup group;
        private boolean containsActive;
        private boolean compact;

        GroupHeader(NavGroup group) {
            super(group.title);
            this.group = group;
            setName("group." + group.title);
            setIconTextGap(12);
            setHorizontalAlignment(SwingConstants.LEFT);
            setFont(Theme.FONT_BOLD);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 34));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setAlignmentX(LEFT_ALIGNMENT);
            setRolloverEnabled(true);
            getAccessibleContext().setAccessibleName(group.title);
            updateState();
        }

        void setContainsActive(boolean containsActive) {
            this.containsActive = containsActive;
            updateState();
        }

        void setCompact(boolean compact) {
            this.compact = compact;
            setText(compact ? "" : group.title);
            setHorizontalAlignment(compact ? SwingConstants.CENTER : SwingConstants.LEFT);
            setBorder(compact ? BorderFactory.createEmptyBorder(9, 0, 9, 0)
                    : BorderFactory.createEmptyBorder(9, 12, 9, 34));
            updateState();
        }

        void updateState() {
            Color color = containsActive ? style.activeText() : style.text();
            setForeground(color);
            setIcon(Icons.get(group.icon, 18, containsActive ? (style.dark() ? Color.WHITE : style.accent()) : color));
            setToolTipText(compact ? group.title + " – click to show its pages" : null);
            getAccessibleContext().setAccessibleDescription(group.expanded ? "Expanded" : "Collapsed");
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // In icon-only mode, the group of the open page is highlighted like an active page.
            boolean highlight = compact && containsActive;
            if (highlight || getModel().isRollover()) {
                g2.setColor(highlight ? style.active() : style.hover());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                if (highlight) {
                    g2.setColor(style.accent());
                    g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
                }
            }
            int unread = group.unread();
            if (!compact) {
                // Chevron: points right when closed and turns down while the group opens.
                Graphics2D c = (Graphics2D) g2.create();
                int cx = getWidth() - 20;
                int cy = getHeight() / 2;
                c.rotate(Math.toRadians(-90 + 90 * group.body.progress), cx, cy);
                Icons.get(Icons.Type.CHEVRON_DOWN, 14, style.muted()).paintIcon(this, c, cx - 7, cy - 7);
                c.dispose();
                if (unread > 0 && !group.expanded) {
                    paintCountBadge(g2, unread, getWidth() - 32, false, getHeight());
                }
            } else if (unread > 0) {
                g2.setColor(Theme.DANGER);
                g2.fillOval(getWidth() / 2 + 6, 6, 8, 8);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Submenu of a group. Its height is the full height of the items times {@link #progress},
     * so it can open and close smoothly; the items are always laid out at full size and the
     * part outside the panel is simply not painted.
     */
    private final class GroupBody extends JPanel {
        private final JPanel inner = UiFactory.verticalBox();
        private double progress;
        private boolean hiddenByCompactMode;

        GroupBody() {
            super(null);
            setOpaque(false);
            setAlignmentX(LEFT_ALIGNMENT);
            inner.setBorder(BorderFactory.createEmptyBorder(2, 0, 4, 0));
            add(inner);
            setVisible(false);
        }

        void setProgress(double progress) {
            this.progress = Math.max(0, Math.min(1, progress));
            updateVisibility();
            revalidate();
        }

        void setHiddenByCompactMode(boolean hidden) {
            this.hiddenByCompactMode = hidden;
            updateVisibility();
        }

        private void updateVisibility() {
            setVisible(progress > 0 && !hiddenByCompactMode);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension full = inner.getPreferredSize();
            return new Dimension(full.width, (int) Math.round(full.height * progress));
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(0, getPreferredSize().height);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override
        public void doLayout() {
            inner.setBounds(0, 0, getWidth(), inner.getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics g) {
            // A thin guide line ties the submenu items to their group heading.
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(style.divider());
            g2.fillRect(20, 4, 1, Math.max(0, getHeight() - 10));
            g2.dispose();
        }
    }

    /** Bell icon with a red unread counter. */
    private static final class BellButton extends JButton {
        private int count;

        BellButton() {
            setIcon(Icons.get(Icons.Type.BELL, 20, Theme.GRAY_600));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(40, 40));
        }

        void setCount(int count) {
            this.count = count;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (getModel().isRollover()) {
                g2.setColor(Theme.GRAY_100);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            }
            g2.dispose();
            super.paintComponent(g);
            if (count > 0) {
                g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                String text = count > 99 ? "99+" : String.valueOf(count);
                g2.setFont(Theme.FONT_SMALL.deriveFont(Font.BOLD, 10f));
                int w = Math.max(17, g2.getFontMetrics().stringWidth(text) + 8);
                g2.setColor(Theme.HEADER);
                g2.fillRoundRect(getWidth() - w - 3, 2, w + 4, 21, 21, 21);
                g2.setColor(Theme.DANGER_FILL);
                g2.fillRoundRect(getWidth() - w - 1, 4, w, 17, 17, 17);
                g2.setColor(Color.WHITE);
                g2.drawString(text, getWidth() - w - 1 + (w - g2.getFontMetrics().stringWidth(text)) / 2, 16);
                g2.dispose();
            }
        }
    }

    /**
     * Header button that switches between Light and Dark Mode in one click. The choice is
     * applied at once and saved to the logged-in account in the background; the full
     * Appearance setting (including System default) is in Account Settings.
     */
    private final class ThemeToggleButton extends JButton {
        private final java.util.function.Consumer<com.barangayconnect.model.ThemePreference> listener =
                p -> updateState();

        ThemeToggleButton() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(true);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(40, 40));
            addActionListener(e -> toggle());
            ThemeManager.addListener(listener);
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED) != 0
                        && !isDisplayable()) {
                    ThemeManager.removeListener(listener);
                }
            });
            updateState();
        }

        private void updateState() {
            boolean dark = Theme.isDark();
            // Shows what a click does: a moon switches to Dark Mode, a sun to Light Mode.
            setIcon(Icons.get(dark ? Icons.Type.SUN : Icons.Type.MOON, 20, Theme.GRAY_500));
            String text = dark ? "Switch to Light Mode" : "Switch to Dark Mode";
            setToolTipText(text);
            getAccessibleContext().setAccessibleName(text);
            repaint();
        }

        private void toggle() {
            com.barangayconnect.model.ThemePreference next = Theme.isDark()
                    ? com.barangayconnect.model.ThemePreference.LIGHT
                    : com.barangayconnect.model.ThemePreference.DARK;
            saveThemePreference(next);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (getModel().isRollover()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.GRAY_100);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /**
     * Applies an Appearance setting immediately and saves it to the logged-in account
     * (used by the header toggle and by Account Settings). If saving fails, the theme stays
     * changed for this session and a message explains that it was not saved.
     */
    public void saveThemePreference(com.barangayconnect.model.ThemePreference preference) {
        ThemeManager.apply(preference);
        UiFactory.runAsync(null, () -> {
            context.getAuthenticationService().setThemePreference(currentUser, preference);
            return preference;
        }, saved -> { });
    }

    /** A panel that is as wide as its scroll viewport and scrolls only vertically. */
    private static final class ViewportWidthPanel extends JPanel implements javax.swing.Scrollable {
        ViewportWidthPanel() {
            super(new BorderLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return Math.max(16, visible.height - 32);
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
