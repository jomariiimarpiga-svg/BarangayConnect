package com.barangayconnect.ui.components;

import com.barangayconnect.model.ThemePreference;

import javax.swing.SwingUtilities;
import java.awt.Window;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;

/**
 * Decides which palette is active (Light or Dark) from the Appearance setting
 * ({@link ThemePreference}) and applies it to every open window immediately.
 *
 * <ul>
 *   <li><b>Light / Dark</b>: that palette, whatever the operating system uses.</li>
 *   <li><b>System default</b>: the operating system's setting, read by
 *   {@link SystemThemeDetector}. While System default is active the setting is checked
 *   again every few seconds, so the application follows when the user switches the
 *   system between light and dark.</li>
 * </ul>
 *
 * <p>The setting is saved per account in the database (see
 * {@code AuthenticationService#setThemePreference}). Before anyone logs in (Login Page,
 * Create Your Account) the application follows the system. After login the account's own
 * setting is applied; after logout the system setting applies again.</p>
 *
 * <p>All methods must be called on the Event Dispatch Thread.</p>
 */
public final class ThemeManager {

    private static final long SYSTEM_POLL_SECONDS = 5;

    private static ThemePreference preference = ThemePreference.SYSTEM;
    private static BooleanSupplier systemDetector = SystemThemeDetector::isSystemDark;
    private static ScheduledExecutorService poller;
    private static final List<Consumer<ThemePreference>> LISTENERS = new CopyOnWriteArrayList<>();

    private ThemeManager() {
    }

    /** The current Appearance setting. */
    public static ThemePreference getPreference() {
        return preference;
    }

    /**
     * Applies an Appearance setting: activates the right palette and repaints all windows.
     * Does not save it; the caller saves it for the logged-in account.
     */
    public static void apply(ThemePreference newPreference) {
        preference = newPreference == null ? ThemePreference.SYSTEM : newPreference;
        boolean dark = switch (preference) {
            case LIGHT -> false;
            case DARK -> true;
            case SYSTEM -> systemDetector.getAsBoolean();
        };
        setPalette(dark);
        if (preference == ThemePreference.SYSTEM) {
            startPolling();
        } else {
            stopPolling();
        }
        notifyListeners();
    }

    private static void notifyListeners() {
        for (Consumer<ThemePreference> listener : LISTENERS) {
            listener.accept(preference);
        }
    }

    /** Whether the Dark palette is active right now. */
    public static boolean isDark() {
        return Theme.isDark();
    }

    /**
     * Registers code that runs after the Appearance setting or the active palette changes
     * (for example a toggle's icon). Listeners run on the Event Dispatch Thread.
     */
    public static void addListener(Consumer<ThemePreference> listener) {
        LISTENERS.add(listener);
    }

    public static void removeListener(Consumer<ThemePreference> listener) {
        LISTENERS.remove(listener);
    }

    /** Replaces the system detector (tests). */
    static void setSystemDetector(BooleanSupplier detector) {
        systemDetector = detector == null ? SystemThemeDetector::isSystemDark : detector;
    }

    /** Activates a palette; returns whether it changed. */
    private static boolean setPalette(boolean dark) {
        if (Theme.isDark() == dark) {
            return false;
        }
        Theme.setDark(dark);
        repaintAll();
        return true;
    }

    /** Repaints every window (all screens re-read their color tokens). */
    public static void repaintAll() {
        for (Window window : Window.getWindows()) {
            if (window.isDisplayable()) {
                window.invalidate();
                window.validate();
                window.repaint();
            }
        }
    }

    private static synchronized void startPolling() {
        if (poller != null) {
            return;
        }
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "system-theme-watch");
            t.setDaemon(true);
            return t;
        });
        poller.scheduleWithFixedDelay(() -> {
            boolean systemDark = systemDetector.getAsBoolean();
            SwingUtilities.invokeLater(() -> {
                if (preference == ThemePreference.SYSTEM && setPalette(systemDark)) {
                    notifyListeners();
                }
            });
        }, SYSTEM_POLL_SECONDS, SYSTEM_POLL_SECONDS, TimeUnit.SECONDS);
    }

    private static synchronized void stopPolling() {
        if (poller != null) {
            poller.shutdownNow();
            poller = null;
        }
    }
}
