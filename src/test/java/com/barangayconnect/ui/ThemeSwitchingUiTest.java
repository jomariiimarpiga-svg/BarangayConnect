package com.barangayconnect.ui;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.dao.UserDAO;
import com.barangayconnect.model.ThemePreference;
import com.barangayconnect.model.User;
import com.barangayconnect.support.TestDatabase;
import com.barangayconnect.ui.admin.AdminDashboardFrame;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.SystemThemeDetector;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.ThemeManager;
import com.barangayconnect.ui.resident.ResidentDashboardFrame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Light, Dark and System default on the real windows: each account's saved setting is applied
 * at login, the Appearance tiles and the header toggle switch the theme immediately (the same
 * window, no restart) and save the choice to that account only, and logging out returns to
 * the device setting. Needs a display and the MySQL test database; skipped otherwise.
 */
class ThemeSwitchingUiTest {

    private AppContext context;
    private DashboardShell frame;
    private String oldSystem;

    @BeforeEach
    void setUp() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "No display: Swing windows cannot open");
        context = TestDatabase.freshContext();
        oldSystem = System.getProperty(SystemThemeDetector.OVERRIDE_PROPERTY);
        System.setProperty(SystemThemeDetector.OVERRIDE_PROPERTY, "light");
        SwingUtilities.invokeAndWait(() -> {
            Theme.install();
            ThemeManager.apply(ThemePreference.SYSTEM);
        });
    }

    @AfterEach
    void tearDown() throws Exception {
        if (frame != null) {
            SwingUtilities.invokeAndWait(frame::dispose);
        }
        if (oldSystem == null) {
            System.clearProperty(SystemThemeDetector.OVERRIDE_PROPERTY);
        } else {
            System.setProperty(SystemThemeDetector.OVERRIDE_PROPERTY, oldSystem);
        }
        SwingUtilities.invokeAndWait(() -> ThemeManager.apply(ThemePreference.LIGHT));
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

    private static void settle() throws Exception {
        Thread.sleep(700);
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static Component find(Container root, String name) {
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
        return null;
    }

    private ThemePreference stored(User user) {
        return new UserDAO(context.getConnectionProvider()).findById(user.getId()).orElseThrow().getThemePreference();
    }

    @Test
    void appearanceTilesSwitchImmediatelyAndSaveToTheAccount() throws Exception {
        TestDatabase.createAdmin(context, "admin");
        User admin = context.getAuthenticationService().login("admin", TestDatabase.ADMIN_PASSWORD);
        frame = onEdt(() -> {
            AdminDashboardFrame f = new AdminDashboardFrame(context, admin);
            f.setVisible(true);
            return f;
        });
        assertFalse(Theme.isDark(), "new account follows the (light) device");
        SwingUtilities.invokeAndWait(() -> frame.showPage(AdminDashboardFrame.SETTINGS));
        settle();

        AbstractButton dark = (AbstractButton) find(frame.getContentPane(), "appearance.DARK");
        assertNotNull(dark, "Account Settings has the Appearance section");
        SwingUtilities.invokeAndWait(dark::doClick);
        assertTrue(Theme.isDark(), "Dark Mode applies at once, in the same window");
        assertTrue(frame.isDisplayable(), "no restart or logout");
        settle();
        assertEquals(ThemePreference.DARK, stored(admin), "saved to the Admin account");

        AbstractButton system = (AbstractButton) find(frame.getContentPane(), "appearance.SYSTEM");
        SwingUtilities.invokeAndWait(system::doClick);
        assertFalse(Theme.isDark(), "System default follows the light device again");
        settle();
        assertEquals(ThemePreference.SYSTEM, stored(admin));
    }

    @Test
    void headerToggleAndSeparateAccounts() throws Exception {
        User resident = TestDatabase.registerAndLogin(context, "liza", "Liza", "Santos");
        TestDatabase.createAdmin(context, "admin");
        User admin = context.getAuthenticationService().login("admin", TestDatabase.ADMIN_PASSWORD);
        context.getAuthenticationService().setThemePreference(admin, ThemePreference.DARK);

        // The resident's own setting (System default -> light device) applies, not the Admin's.
        User residentSession = context.getAuthenticationService().login("liza", "Resident123");
        frame = onEdt(() -> {
            ResidentDashboardFrame f = new ResidentDashboardFrame(context, residentSession);
            f.setVisible(true);
            return f;
        });
        settle();
        assertFalse(Theme.isDark());

        AbstractButton toggle = (AbstractButton) find(frame.getContentPane(), "bc.themeToggle");
        assertNotNull(toggle, "the header has a theme toggle");
        assertEquals("Switch to Dark Mode", toggle.getToolTipText());
        SwingUtilities.invokeAndWait(toggle::doClick);
        assertTrue(Theme.isDark());
        assertEquals("Switch to Light Mode", toggle.getToolTipText(), "the toggle shows the next action");
        settle();
        assertEquals(ThemePreference.DARK, stored(resident));
        SwingUtilities.invokeAndWait(toggle::doClick);
        settle();
        assertFalse(Theme.isDark());
        assertEquals(ThemePreference.LIGHT, stored(resident));
        assertEquals(ThemePreference.DARK, stored(admin), "the Admin's setting is untouched");
        SwingUtilities.invokeAndWait(frame::dispose);

        // The Admin logs in on the same computer: the Admin's own Dark setting applies.
        User adminSession = context.getAuthenticationService().login("admin", TestDatabase.ADMIN_PASSWORD);
        frame = onEdt(() -> {
            AdminDashboardFrame f = new AdminDashboardFrame(context, adminSession);
            f.setVisible(true);
            return f;
        });
        settle();
        assertTrue(Theme.isDark(), "the Admin's saved Dark Mode is applied after login");
    }
}
