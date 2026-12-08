package com.barangayconnect.support;

import com.barangayconnect.config.AppConfig;
import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.security.PasswordHasher;
import org.junit.jupiter.api.Assumptions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Properties;

/**
 * Test helper that prepares a clean MySQL database for integration tests.
 *
 * <p>Tests use a SEPARATE database named {@code barangayconnect_test}, so running
 * them never touches real data. Connection settings come from the normal
 * configuration sources (barangayconnect.properties or BC_DB_* environment
 * variables); only the database name is replaced.</p>
 *
 * <p>If MySQL is not reachable, the integration tests are <b>skipped</b>
 * (not failed), so the DSA unit tests can still run on any computer.</p>
 */
public final class TestDatabase {

    public static final String TEST_DB_NAME = System.getenv().getOrDefault("BC_TEST_DB_NAME", "barangayconnect_test");
    public static final String ADMIN_PASSWORD = "Admin@1234";

    private TestDatabase() {
    }

    /**
     * Drops and recreates all tables in the test database, then returns a fully
     * wired application context that points at it.
     */
    public static AppContext freshContext() {
        Properties props = AppConfig.load().toProperties();
        props.setProperty("db.name", TEST_DB_NAME);
        AppConfig config = AppConfig.fromProperties(props);

        try (Connection server = DriverManager.getConnection(
                config.getServerJdbcUrl(), config.getDbUser(), config.getDbPassword())) {
            try (Statement st = server.createStatement()) {
                st.execute("CREATE DATABASE IF NOT EXISTS " + TEST_DB_NAME);
                st.execute("USE " + TEST_DB_NAME);
                for (String sql : loadSchemaStatements()) {
                    st.execute(sql);
                }
            }
        } catch (SQLException e) {
            Assumptions.assumeTrue(false, "MySQL test database not available: " + e.getMessage());
        }
        return new AppContext(config);
    }

    /**
     * Reads database/schema.sql and returns its statements, skipping the
     * CREATE DATABASE and USE lines (the test database is selected instead).
     */
    private static java.util.List<String> loadSchemaStatements() {
        try {
            StringBuilder cleaned = new StringBuilder();
            for (String line : Files.readAllLines(Path.of("database", "schema.sql"))) {
                String trimmed = line.trim();
                if (trimmed.startsWith("--")) {
                    continue;
                }
                cleaned.append(line).append('\n');
            }
            java.util.List<String> statements = new java.util.ArrayList<>();
            for (String part : cleaned.toString().split(";")) {
                String sql = part.trim();
                String upper = sql.toUpperCase();
                if (sql.isEmpty() || upper.startsWith("CREATE DATABASE") || upper.startsWith("USE ")) {
                    continue;
                }
                statements.add(sql);
            }
            return statements;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read database/schema.sql", e);
        }
    }

    /** Inserts an Admin account directly (there is no public "create admin" feature). */
    public static User createAdmin(AppContext context, String username) {
        try (Connection conn = context.getConnectionProvider().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO users (username, password_hash, role, full_name) VALUES (?, ?, 'ADMIN', ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, PasswordHasher.hash(ADMIN_PASSWORD));
            ps.setString(3, "Test Admin");
            ps.executeUpdate();
            try (var keys = ps.getGeneratedKeys()) {
                keys.next();
                User admin = new User(username, null, UserRole.ADMIN, "Test Admin");
                admin.setId(keys.getInt(1));
                return admin;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Builds valid resident details for tests. */
    public static Resident residentDetails(String first, String last) {
        Resident r = new Resident();
        r.setFirstName(first);
        r.setLastName(last);
        r.setBirthDate(LocalDate.of(1995, 5, 20));
        r.setGender("FEMALE");
        r.setCivilStatus("Single");
        r.setAddress("12 Mabini St., Purok 3");
        r.setContactNumber("09171234567");
        r.setEmail(first.toLowerCase() + "@example.com");
        r.setNationality("Filipino");
        r.setPurok("Purok 3");
        return r;
    }

    /**
     * Registers a Resident account and logs it in.
     *
     * @return the logged-in Resident user
     */
    public static User registerAndLogin(AppContext context, String username, String first, String last) {
        context.getAuthenticationService().registerResident(
                residentDetails(first, last), username, "Resident123", "Resident123");
        return context.getAuthenticationService().login(username, "Resident123");
    }
}
