package com.barangayconnect.database;

import com.barangayconnect.config.AppConfig;
import com.barangayconnect.exception.DataAccessException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Central place for opening JDBC connections and running transactions.
 *
 * <p>Every DAO receives the same {@code ConnectionProvider}, so the database
 * settings are defined in exactly one place. A new connection is opened for
 * each operation and closed immediately with try-with-resources. This avoids
 * keeping a permanent connection open while the user is idle.</p>
 */
public class ConnectionProvider {

    private static final Logger LOGGER = Logger.getLogger(ConnectionProvider.class.getName());

    private final AppConfig config;

    /**
     * A unit of database work that runs inside a transaction.
     *
     * @param <T> the result type of the work
     */
    @FunctionalInterface
    public interface TransactionWork<T> {
        T execute(Connection connection) throws SQLException;
    }

    public ConnectionProvider(AppConfig config) {
        this.config = config;
    }

    /**
     * Opens a new connection to the configured database.
     * The caller must close it (use try-with-resources).
     *
     * @return an open JDBC connection
     * @throws SQLException if the database cannot be reached
     */
    public Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(config.getJdbcUrl(), config.getDbUser(),
                config.getDbPassword());
        useApplicationTimeZone(connection);
        return connection;
    }

    /**
     * Makes MySQL's automatic times (DEFAULT CURRENT_TIMESTAMP, ON UPDATE CURRENT_TIMESTAMP) use the
     * same time zone as the application. Without this, a MySQL server running in UTC records
     * "last updated" times hours apart from the times the application writes itself. Only this
     * session is affected; stored DATETIME values are never converted.
     */
    private static void useApplicationTimeZone(Connection connection) {
        String offset = java.time.ZoneId.systemDefault().getRules().getOffset(java.time.Instant.now()).getId();
        try (java.sql.Statement statement = connection.createStatement()) {
            statement.execute("SET time_zone = '" + ("Z".equals(offset) ? "+00:00" : offset) + "'");
        } catch (SQLException e) {
            java.util.logging.Logger.getLogger(ConnectionProvider.class.getName()).log(java.util.logging.Level.WARNING,
                    "Could not set the session time zone; MySQL's own time zone is used.", e);
        }
    }

    /**
     * Runs several SQL statements as one all-or-nothing transaction.
     *
     * <p>If any statement fails, every change made by {@code work} is rolled
     * back so the database is never left half-updated (for example, a user
     * account created without its matching resident record).</p>
     *
     * @param work the statements to execute
     * @param <T>  the result type
     * @return the value returned by {@code work}
     * @throws DataAccessException if the transaction fails
     */
    public <T> T inTransaction(TransactionWork<T> work) {
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection);
                throw e;
            }
        } catch (SQLException e) {
            throw translate("Transaction failed", e);
        }
    }

    /**
     * Checks whether the database can be reached with the current settings.
     *
     * @return {@code true} if a connection could be opened
     */
    public boolean testConnection() {
        try (Connection connection = getConnection()) {
            return connection.isValid(3);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Database connection test failed: {0}", e.getMessage());
            return false;
        }
    }

    public AppConfig getConfig() {
        return config;
    }

    /**
     * Converts a {@link SQLException} into a {@link DataAccessException} with
     * a message that is safe to show to the user.
     *
     * @param context short description of what was being done
     * @param e       the original exception
     * @return the translated exception (to be thrown by the caller)
     */
    public static DataAccessException translate(String context, SQLException e) {
        LOGGER.log(Level.SEVERE, context, e);
        // SQLState class "08" means a connection problem.
        if (e.getSQLState() != null && e.getSQLState().startsWith("08")) {
            return new DataAccessException(
                    "Cannot connect to the database. Please check that MySQL is running "
                    + "and the connection settings are correct.", e);
        }
        return new DataAccessException(context + ". Please try again or contact the administrator.", e);
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            LOGGER.log(Level.SEVERE, "Rollback failed", rollbackError);
        }
    }
}
