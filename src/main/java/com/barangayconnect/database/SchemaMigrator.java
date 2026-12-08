package com.barangayconnect.database;

import com.barangayconnect.exception.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Brings an existing database up to the schema this version of the application
 * expects, at startup, without deleting data.
 *
 * <p><b>Why this exists:</b> after the Phase 1+2 update the application read the new
 * column {@code residents.profile_completed}. A database that had not been upgraded
 * with the migration script did not have that column, so loading a resident failed and
 * the Resident Dashboard showed "Could not load the resident profile". Applying the
 * migrations automatically keeps the code and the database in step.</p>
 *
 * <p>How it works: the {@code schema_version} table lists the applied migrations. Each
 * missing migration ({@code /db/migration/V00n__*.sql} on the classpath) is run
 * statement by statement, then recorded. The migrations only add tables and columns,
 * rename status values and fill new columns; they never delete rows. Every statement
 * is written so that running it twice is harmless: "already exists" errors (duplicate
 * table, column, index, foreign key or check constraint) are skipped, which also makes
 * a migration that was interrupted safe to run again.</p>
 */
public class SchemaMigrator {

    private static final Logger LOGGER = Logger.getLogger(SchemaMigrator.class.getName());

    /** The schema version this application needs. */
    public static final int CURRENT_VERSION = 4;

    private static final String[][] MIGRATIONS = {
            {"2", "/db/migration/V002__registration_and_resident_ids.sql",
                    "Account-only registration and Resident IDs RES-001..RES-700"},
            {"3", "/db/migration/V003__complete_system.sql",
                    "Complete system: profile, complaints, services, appointments, emergencies, "
                            + "community, notifications"},
            {"4", "/db/migration/V004__theme_preference.sql",
                    "Per-account appearance setting (Light, Dark, System default)"},
    };

    /**
     * MySQL error codes that mean "this part of the migration is already there":
     * 1050 table exists, 1060 duplicate column, 1061 duplicate key name,
     * 1826 duplicate foreign key name, 3822 duplicate check constraint, 1022 duplicate key.
     */
    private static final Set<Integer> ALREADY_APPLIED = Set.of(1050, 1060, 1061, 1826, 3822, 1022);

    private final ConnectionProvider db;

    public SchemaMigrator(ConnectionProvider db) {
        this.db = db;
    }

    /** Result of {@link #migrate()}: the version before and after, and what was applied. */
    public record Result(int fromVersion, int toVersion, List<String> applied) {
        public boolean changed() {
            return !applied.isEmpty();
        }
    }

    /**
     * Applies every missing migration.
     *
     * @throws DataAccessException with the real database message if the database is not
     *                             set up or a migration fails
     */
    public synchronized Result migrate() {
        try (Connection conn = db.getConnection()) {
            if (!tableExists(conn, "users")) {
                throw new DataAccessException("The database has no BarangayConnect tables yet. "
                        + "Create them first with database/schema.sql (see database/README.md).", null);
            }
            if (!tableExists(conn, "schema_version")) {
                // A database from before version tracking: it has at least the original schema.
                execute(conn, "CREATE TABLE schema_version (version INT UNSIGNED NOT NULL, "
                        + "description VARCHAR(200) NOT NULL, applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "PRIMARY KEY (version)) ENGINE = InnoDB");
                execute(conn, "INSERT INTO schema_version (version, description) VALUES (1, 'Initial schema')");
            }
            int from = currentVersion(conn);
            List<String> applied = new ArrayList<>();
            for (String[] migration : MIGRATIONS) {
                int version = Integer.parseInt(migration[0]);
                if (version <= currentVersion(conn)) {
                    continue;
                }
                LOGGER.info("Applying database migration V" + version + ": " + migration[2]);
                for (String statement : statements(migration[1])) {
                    executeTolerant(conn, statement, version);
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO schema_version (version, description) VALUES (?, ?)")) {
                    ps.setInt(1, version);
                    ps.setString(2, migration[2]);
                    ps.executeUpdate();
                }
                applied.add("V" + version + " " + migration[2]);
            }
            return new Result(from, currentVersion(conn), applied);
        } catch (SQLException e) {
            throw new DataAccessException("The database could not be upgraded: " + e.getMessage(), e);
        }
    }

    /** The highest applied migration, or 0 if version tracking is not set up. */
    public int currentVersion() {
        try (Connection conn = db.getConnection()) {
            return tableExists(conn, "schema_version") ? currentVersion(conn) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the database version: " + e.getMessage(), e);
        }
    }

    private static int currentVersion(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static boolean tableExists(Connection conn, String table) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private static void execute(Connection conn, String sql) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }

    private static void executeTolerant(Connection conn, String sql, int version) throws SQLException {
        try {
            execute(conn, sql);
        } catch (SQLException e) {
            if (ALREADY_APPLIED.contains(e.getErrorCode())) {
                LOGGER.fine("V" + version + ": already applied, skipped: " + firstLine(sql));
                return;
            }
            throw new SQLException("Migration V" + version + " failed at \"" + firstLine(sql) + "\": "
                    + e.getMessage(), e.getSQLState(), e.getErrorCode(), e);
        }
    }

    private static String firstLine(String sql) {
        String line = sql.strip().lines().findFirst().orElse("");
        return line.length() > 90 ? line.substring(0, 90) + "..." : line;
    }

    /** Splits a migration file into statements (comments removed, split at ";" ending a line). */
    static List<String> statements(String resource) throws SQLException {
        String text;
        try (InputStream in = SchemaMigrator.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new SQLException("Migration file missing from the application: " + resource);
            }
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new SQLException("Could not read " + resource + ": " + e.getMessage(), e);
        }
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : text.split("\\R")) {
            String trimmed = line.strip();
            if (trimmed.startsWith("--") || trimmed.isEmpty()) {
                continue;
            }
            current.append(line).append('\n');
            if (trimmed.endsWith(";")) {
                String statement = current.toString().strip();
                result.add(statement.substring(0, statement.length() - 1));
                current.setLength(0);
            }
        }
        if (!current.toString().isBlank()) {
            result.add(current.toString().strip());
        }
        return result;
    }
}
