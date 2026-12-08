package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.database.SchemaMigrator;
import com.barangayconnect.dao.UserDAO;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.ThemePreference;
import com.barangayconnect.model.User;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The per-account Appearance setting in the database: new accounts follow the system, each
 * account keeps its own value across logins, and migration V004 adds the column to an existing
 * version 3 database without touching its rows. Skipped when MySQL is not available.
 */
class ThemePreferencePersistenceTest {

    private AppContext context;
    private UserDAO users;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        users = new UserDAO(context.getConnectionProvider());
    }

    @Test
    void newAccountsFollowTheSystemByDefault() {
        User admin = TestDatabase.createAdmin(context, "admin");
        User resident = TestDatabase.registerAndLogin(context, "liza", "Liza", "Santos");
        assertEquals(ThemePreference.SYSTEM, users.findById(admin.getId()).orElseThrow().getThemePreference());
        assertEquals(ThemePreference.SYSTEM, resident.getThemePreference());
    }

    @Test
    void adminAndResidentKeepIndependentSettingsAcrossLogins() {
        TestDatabase.createAdmin(context, "admin");
        User admin = context.getAuthenticationService().login("admin", TestDatabase.ADMIN_PASSWORD);
        User resident = TestDatabase.registerAndLogin(context, "liza", "Liza", "Santos");

        context.getAuthenticationService().setThemePreference(admin, ThemePreference.DARK);
        context.getAuthenticationService().setThemePreference(resident, ThemePreference.LIGHT);
        assertEquals(ThemePreference.DARK, admin.getThemePreference(), "the session user is updated at once");

        User adminAgain = context.getAuthenticationService().login("admin", TestDatabase.ADMIN_PASSWORD);
        User residentAgain = context.getAuthenticationService().login("liza", "Resident123");
        assertEquals(ThemePreference.DARK, adminAgain.getThemePreference(), "saved for the Admin account");
        assertEquals(ThemePreference.LIGHT, residentAgain.getThemePreference(), "saved for the Resident account");

        context.getAuthenticationService().setThemePreference(residentAgain, ThemePreference.SYSTEM);
        assertEquals(ThemePreference.DARK,
                context.getAuthenticationService().login("admin", TestDatabase.ADMIN_PASSWORD).getThemePreference(),
                "changing one account never changes another");
    }

    @Test
    void settingRequiresALoggedInUserAndAValue() {
        User resident = TestDatabase.registerAndLogin(context, "liza", "Liza", "Santos");
        assertThrows(RuntimeException.class,
                () -> context.getAuthenticationService().setThemePreference(null, ThemePreference.DARK));
        assertThrows(ValidationException.class,
                () -> context.getAuthenticationService().setThemePreference(resident, null));
    }

    @Test
    void migrationV004AddsTheColumnToAVersion3DatabaseWithoutChangingRows() throws Exception {
        User resident = TestDatabase.registerAndLogin(context, "liza", "Liza", "Santos");
        try (Connection conn = context.getConnectionProvider().getConnection();
             Statement st = conn.createStatement()) {
            // Turn the fresh database back into a version 3 database.
            st.execute("ALTER TABLE users DROP COLUMN theme_preference");
            st.execute("DELETE FROM schema_version WHERE version = 4");
        }
        SchemaMigrator.Result result = context.getSchemaMigrator().migrate();
        assertEquals(3, result.fromVersion());
        assertEquals(SchemaMigrator.CURRENT_VERSION, result.toVersion());
        assertEquals(4, result.toVersion());
        assertTrue(result.applied().get(0).startsWith("V4"));

        User reloaded = users.findById(resident.getId()).orElseThrow();
        assertEquals("liza", reloaded.getUsername(), "existing accounts are kept");
        assertEquals(ThemePreference.SYSTEM, reloaded.getThemePreference(), "existing accounts start at System default");

        // Running the migrator again changes nothing.
        assertTrue(!context.getSchemaMigrator().migrate().changed());
        try (Connection conn = context.getConnectionProvider().getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
            rs.next();
            assertEquals(1, rs.getInt(1));
        }
    }
}
