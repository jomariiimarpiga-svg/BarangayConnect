package com.barangayconnect;

import com.barangayconnect.config.AppConfig;
import com.barangayconnect.config.AppContext;
import com.barangayconnect.database.SchemaMigrator;
import com.barangayconnect.ui.auth.LoginFrame;
import com.barangayconnect.model.ThemePreference;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.ThemeManager;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entry point of BarangayConnect.
 *
 * <p>Loads the configuration, wires the services, applies the UI theme and
 * opens the login window on the Swing Event Dispatch Thread.</p>
 */
public final class Main {

    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    private Main() {
    }

    public static void main(String[] args) {
        // Last-resort handler: unexpected errors are logged and shown instead of failing silently.
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            LOGGER.log(Level.SEVERE, "Uncaught error in " + thread.getName(), error);
            JOptionPane.showMessageDialog(null, "An unexpected error occurred:\n" + error,
                    "BarangayConnect", JOptionPane.ERROR_MESSAGE);
        });

        AppContext context = new AppContext(AppConfig.load());
        String upgradeProblem = upgradeDatabase(context);
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            // Before login the application follows the device's light or dark setting.
            ThemeManager.apply(ThemePreference.SYSTEM);
            new LoginFrame(context).setVisible(true);
            if (upgradeProblem != null) {
                JOptionPane.showMessageDialog(null, upgradeProblem, "BarangayConnect - database",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    /**
     * Applies any missing database migration before the first screen opens, so the
     * database always has the tables and columns this version of the code reads.
     * (A database that had not been upgraded caused "Could not load the resident profile".)
     *
     * @return a message for the user if the upgrade failed, or {@code null}
     */
    private static String upgradeDatabase(AppContext context) {
        if (!context.getConnectionProvider().testConnection()) {
            // The Login Page shows the connection problem; nothing can be upgraded yet.
            return null;
        }
        try {
            SchemaMigrator.Result result = context.getSchemaMigrator().migrate();
            if (result.changed()) {
                LOGGER.info("Database upgraded from version " + result.fromVersion() + " to "
                        + result.toVersion() + ": " + result.applied());
            }
            return null;
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Database upgrade failed", e);
            String hint = String.valueOf(e.getMessage()).contains("denied")
                    ? "\n\nThe database user in barangayconnect.properties may not change tables. Either run\n"
                    + "database/migrations/003_complete_system.sql once as root, or (as root) run:\n"
                    + "GRANT CREATE, ALTER, INDEX, REFERENCES ON barangayconnect.* TO '<your app user>'@'localhost';"
                    : "";
            return "The database could not be upgraded to the version this application needs.\n\n"
                    + e.getMessage() + hint
                    + "\n\nNo data was deleted. See database/README.md (Upgrading).";
        }
    }
}
