package com.barangayconnect.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Loads and exposes the application settings (database connection and app info).
 *
 * <p>Settings are combined from several sources so that real credentials never
 * need to be written in the source code. Later sources override earlier ones:</p>
 * <ol>
 *   <li>{@code application.properties} inside the JAR (safe defaults only)</li>
 *   <li>{@code barangayconnect.properties} in the user's home folder</li>
 *   <li>{@code barangayconnect.properties} in the current working folder</li>
 *   <li>Environment variables such as {@code BC_DB_PASSWORD}</li>
 * </ol>
 *
 * <p>Because the host and port are configurable, the same build can later
 * connect to a MySQL server on the barangay office LAN without code changes.</p>
 */
public final class AppConfig {

    private static final Logger LOGGER = Logger.getLogger(AppConfig.class.getName());

    /** Name of the optional external settings file. */
    public static final String EXTERNAL_FILE_NAME = "barangayconnect.properties";

    /** Maps environment variable names to property keys. */
    private static final Map<String, String> ENV_OVERRIDES = Map.of(
            "BC_DB_HOST", "db.host",
            "BC_DB_PORT", "db.port",
            "BC_DB_NAME", "db.name",
            "BC_DB_USER", "db.user",
            "BC_DB_PASSWORD", "db.password");

    private final Properties properties;

    private AppConfig(Properties properties) {
        this.properties = properties;
    }

    /**
     * Builds the configuration from all supported sources.
     *
     * @return the merged application configuration
     */
    public static AppConfig load() {
        Properties merged = new Properties();
        loadClasspathDefaults(merged);
        loadExternalFile(merged, Path.of(System.getProperty("user.home"), EXTERNAL_FILE_NAME));
        loadExternalFile(merged, Path.of(EXTERNAL_FILE_NAME));
        applyEnvironmentOverrides(merged);
        return new AppConfig(merged);
    }

    /**
     * Creates a configuration from explicit values. Used mainly by tests.
     *
     * @param properties the settings to use
     * @return a configuration backed by a copy of the given properties
     */
    public static AppConfig fromProperties(Properties properties) {
        Properties copy = new Properties();
        copy.putAll(properties);
        return new AppConfig(copy);
    }

    private static void loadClasspathDefaults(Properties target) {
        try (InputStream in = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (in != null) {
                target.load(in);
            }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not read bundled application.properties", e);
        }
    }

    private static void loadExternalFile(Properties target, Path file) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            target.load(reader);
            LOGGER.info(() -> "Loaded settings from " + file.toAbsolutePath());
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not read settings file " + file.toAbsolutePath(), e);
        }
    }

    private static void applyEnvironmentOverrides(Properties target) {
        ENV_OVERRIDES.forEach((envName, key) -> {
            String value = System.getenv(envName);
            if (value != null && !value.isBlank()) {
                target.setProperty(key, value);
            }
        });
    }

    /**
     * Returns a copy of all settings so callers can build a modified configuration.
     *
     * @return a copy of the underlying properties
     */
    public Properties toProperties() {
        Properties copy = new Properties();
        copy.putAll(properties);
        return copy;
    }

    public String get(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue).trim();
    }

    public String getDbHost() {
        return get("db.host", "localhost");
    }

    public int getDbPort() {
        try {
            return Integer.parseInt(get("db.port", "3306"));
        } catch (NumberFormatException e) {
            LOGGER.warning("Invalid db.port value. Falling back to 3306.");
            return 3306;
        }
    }

    public String getDbName() {
        return get("db.name", "barangayconnect");
    }

    public String getDbUser() {
        return get("db.user", "");
    }

    /** The password is not trimmed because spaces may be intentional. */
    public String getDbPassword() {
        return properties.getProperty("db.password", "");
    }

    public String getDbOptions() {
        return get("db.options", "");
    }

    /**
     * Builds the JDBC URL for the configured database.
     *
     * @return a URL such as {@code jdbc:mysql://localhost:3306/barangayconnect?...}
     */
    public String getJdbcUrl() {
        return getServerJdbcUrl().replace("/?", "/" + getDbName() + "?");
    }

    /**
     * Builds a JDBC URL that points at the MySQL server without selecting a database.
     * Used when the database itself may not exist yet (for example, by tests).
     *
     * @return a server-level JDBC URL
     */
    public String getServerJdbcUrl() {
        String options = getDbOptions();
        return "jdbc:mysql://" + getDbHost() + ":" + getDbPort() + "/?" + options;
    }

    public String getAppName() {
        return get("app.name", "BarangayConnect");
    }

    public String getAppVersion() {
        return get("app.version", "1.0.0");
    }

    public String getBarangayName() {
        return get("app.barangay.name", "Barangay");
    }
}
