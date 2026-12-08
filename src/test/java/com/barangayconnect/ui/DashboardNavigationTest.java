package com.barangayconnect.ui;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.support.TestDatabase;
import com.barangayconnect.ui.admin.AdminDashboardFrame;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.resident.ResidentDashboardFrame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Sidebar structure and behavior of both portals, on the real windows: groups and their pages,
 * independent (Admin) and single-expand (Resident) accordions, automatic opening of the active
 * page's group, icon-only mode, Account Settings in the account menu only, no DSA Demonstration
 * and the My Activities rename. Every page is also opened once.
 *
 * <p>Needs a display and the MySQL test database; it is skipped when either is missing.</p>
 */
class DashboardNavigationTest {

    private AppContext context;
    private DashboardShell frame;

    @BeforeEach
    void setUp() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "No display: Swing windows cannot open");
        context = TestDatabase.freshContext();
        Theme.install();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (frame != null) {
            SwingUtilities.invokeAndWait(frame::dispose);
        }
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                error.set(e);
            }
        });
        if (error.get() != null) {
            throw error.get();
        }
        return result.get();
    }

    private static void run(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    /** Waits until the background loads of the pages have finished. */
    private static void settle() throws Exception {
        Thread.sleep(600);
        run(() -> { });
    }

    @Test
    void adminSidebarHasFourIndependentGroups() throws Exception {
        User admin = TestDatabase.createAdmin(context, "admin");
        frame = onEdt(() -> {
            AdminDashboardFrame f = new AdminDashboardFrame(context, admin);
            f.setVisible(true);
            return f;
        });
        DashboardShell f = frame;
        assertEquals(DashboardShell.AccordionMode.INDEPENDENT, f.getAccordionMode());
        assertEquals(List.of("Resident Management", "Service Management", "Community Management",
                "System Management"), f.getGroupTitles());
        assertEquals(List.of("Residents", "Resident Accounts", "Resident Profile Records"),
                f.getGroupPages("Resident Management"));
        assertEquals(List.of("Complaint Management", "Service Request Management", "Appointment Management",
                "Emergency Reports"), f.getGroupPages("Service Management"));
        assertEquals(List.of("Announcements", "Events & Activities", "Lost and Found", "Feedback & Suggestions"),
                f.getGroupPages("Community Management"));
        assertEquals(List.of("Notifications", "Reports and Analytics", "Audit Trail"),
                f.getGroupPages("System Management"));

        // Account Settings: registered page, not in the sidebar. DSA Demonstration: gone.
        assertTrue(f.getPageTitles().contains(AdminDashboardFrame.SETTINGS));
        assertFalse(f.isInSidebar(AdminDashboardFrame.SETTINGS));
        assertFalse(f.getPageTitles().contains("DSA Demonstration"));
        assertTrue(f.isInSidebar(AdminDashboardFrame.DASHBOARD));
        assertEquals(AdminDashboardFrame.DASHBOARD, f.getCurrentPage());

        // Independent accordion: opening one group does not close the others.
        run(() -> {
            if (f.isGroupExpanded("Resident Management")) {
                f.toggleGroup("Resident Management");
            }
            if (f.isGroupExpanded("System Management")) {
                f.toggleGroup("System Management");
            }
            f.toggleGroup("Resident Management");
            f.toggleGroup("System Management");
        });
        assertTrue(f.isGroupExpanded("Resident Management"));
        assertTrue(f.isGroupExpanded("System Management"));
        run(() -> f.toggleGroup("Resident Management"));
        assertFalse(f.isGroupExpanded("Resident Management"), "a second click closes the group");
        assertTrue(f.isGroupExpanded("System Management"));

        // The group of the opened page opens by itself and the others keep their state.
        run(() -> f.showPage(AdminDashboardFrame.ACCOUNTS));
        assertTrue(f.isGroupExpanded("Resident Management"));
        assertTrue(f.isGroupExpanded("System Management"));
        assertEquals("Resident Management", f.getGroupOf(AdminDashboardFrame.ACCOUNTS));

        openEveryPage(f);
        openAccountSettingsFromAccountMenu(f, AdminDashboardFrame.SETTINGS);
        checkIconOnlyMode(f, AdminDashboardFrame.REPORTS);
    }

    @Test
    void residentSidebarOpensOneGroupAtATime() throws Exception {
        User resident = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        frame = onEdt(() -> {
            ResidentDashboardFrame f = new ResidentDashboardFrame(context, resident);
            f.setVisible(true);
            return f;
        });
        DashboardShell f = frame;
        assertEquals(DashboardShell.AccordionMode.SINGLE_EXPAND, f.getAccordionMode());
        assertEquals(List.of("Resident Services", "Community", "My Account"), f.getGroupTitles());
        assertEquals(List.of("File a Complaint", "Request Service", "Appointments", "Emergency Report"),
                f.getGroupPages("Resident Services"));
        assertEquals(List.of("Announcements", "Events & Activities", "Lost and Found", "Feedback & Suggestions"),
                f.getGroupPages("Community"));
        assertEquals(List.of("My Activities", "Notifications", "My Profile"), f.getGroupPages("My Account"));
        assertFalse(f.getPageTitles().contains("My Transactions"), "renamed to My Activities");
        assertTrue(f.isInSidebar(ResidentDashboardFrame.HOME), "Dashboard stays directly accessible");
        assertFalse(f.isInSidebar(ResidentDashboardFrame.SETTINGS));
        assertTrue(f.getPageTitles().contains(ResidentDashboardFrame.SETTINGS));

        // Single-expand accordion.
        run(() -> f.toggleGroup("Resident Services"));
        assertTrue(f.isGroupExpanded("Resident Services"));
        run(() -> f.toggleGroup("Community"));
        assertTrue(f.isGroupExpanded("Community"));
        assertFalse(f.isGroupExpanded("Resident Services"), "opening a group closes the previous one");
        run(() -> f.toggleGroup("Community"));
        assertFalse(f.isGroupExpanded("Community"), "a second click closes the group");
        assertTrue(f.getGroupTitles().stream().noneMatch(f::isGroupExpanded));

        // Navigating to a submenu page opens its parent and closes the others.
        run(() -> f.toggleGroup("Resident Services"));
        run(() -> f.showPage(ResidentDashboardFrame.ACTIVITIES));
        assertEquals(ResidentDashboardFrame.ACTIVITIES, f.getCurrentPage());
        assertTrue(f.isGroupExpanded("My Account"));
        assertFalse(f.isGroupExpanded("Resident Services"));
        assertEquals(1, f.getGroupTitles().stream().filter(f::isGroupExpanded).count());

        openEveryPage(f);
        openAccountSettingsFromAccountMenu(f, ResidentDashboardFrame.SETTINGS);
        checkIconOnlyMode(f, ResidentDashboardFrame.LOST_FOUND);
    }

    private static void openEveryPage(DashboardShell f) throws Exception {
        for (String page : f.getPageTitles()) {
            run(() -> f.showPage(page));
            settle();
            assertEquals(page, f.getCurrentPage());
            if (f.getGroupOf(page) != null) {
                assertTrue(f.isGroupExpanded(f.getGroupOf(page)), page + ": its group is open");
            }
        }
        assertTrue(f.isDisplayable());
    }

    /** Opens the account menu in the upper right and clicks Account Settings. */
    private static void openAccountSettingsFromAccountMenu(DashboardShell f, String settings) throws Exception {
        run(() -> f.showPage(f.getPageTitles().get(0)));
        JComponent chip = onEdt(() -> (JComponent) find(f, "bc.accountMenu"));
        assertNotNull(chip, "account menu in the header");
        run(() -> chip.dispatchEvent(new MouseEvent(chip, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
                5, 5, 1, false)));
        settle();
        JMenuItem item = onEdt(() -> {
            for (Window window : Window.getWindows()) {
                Component c = find(window, "account." + settings);
                if (c != null) {
                    return (JMenuItem) c;
                }
            }
            return (JMenuItem) find(f.getLayeredPane(), "account." + settings);
        });
        assertNotNull(item, "Account Settings is in the account menu");
        run(item::doClick);
        settle();
        assertEquals(settings, f.getCurrentPage());
    }

    /** Icon-only mode keeps every page reachable and the active page marked. */
    private static void checkIconOnlyMode(DashboardShell f, String groupedPage) throws Exception {
        run(() -> f.setSidebarCollapsed(true));
        Thread.sleep(400);
        settle();
        assertTrue(f.isSidebarCollapsed());
        run(() -> f.showPage(groupedPage));
        settle();
        assertEquals(groupedPage, f.getCurrentPage(), "navigation works while collapsed");
        run(() -> f.setSidebarCollapsed(false));
        Thread.sleep(400);
        settle();
        assertFalse(f.isSidebarCollapsed());
        assertEquals(groupedPage, f.getCurrentPage(), "active page kept after expanding");
        assertTrue(f.isGroupExpanded(f.getGroupOf(groupedPage)));
    }

    private static Component find(Container root, String name) {
        if (name.equals(root.getName())) {
            return root;
        }
        for (Component c : root.getComponents()) {
            if (name.equals(c.getName())) {
                return c;
            }
            if (c instanceof Container container) {
                Component found = find(container, name);
                if (found != null) {
                    return found;
                }
            }
        }
        if (root instanceof javax.swing.JMenu menu) {
            return find(menu.getPopupMenu(), name);
        }
        return null;
    }
}
