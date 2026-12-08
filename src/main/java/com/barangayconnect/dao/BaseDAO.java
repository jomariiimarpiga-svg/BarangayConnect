package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared JDBC helpers for all DAO classes.
 *
 * <p>Every query follows the same safe pattern: open a connection, use a
 * {@link PreparedStatement} with {@code ?} placeholders (which prevents SQL
 * injection), map the rows, and close everything with try-with-resources.
 * Keeping that pattern here avoids repeating it in each DAO.</p>
 */
abstract class BaseDAO {

    /** Converts the current row of a {@link ResultSet} into an object. */
    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    protected final ConnectionProvider db;

    protected BaseDAO(ConnectionProvider db) {
        this.db = db;
    }

    /**
     * Runs a SELECT and maps every row.
     *
     * @param sql          SQL with {@code ?} placeholders
     * @param mapper       converts one row to an object
     * @param errorContext user-friendly description used if the query fails
     * @param params       values for the placeholders, in order
     * @return the mapped rows (empty list if none)
     */
    protected <T> List<T> query(String sql, RowMapper<T> mapper, String errorContext, Object... params) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> results = new ArrayList<>();
                while (rs.next()) {
                    results.add(mapper.map(rs));
                }
                return results;
            }
        } catch (SQLException e) {
            throw ConnectionProvider.translate(errorContext, e);
        }
    }

    /** Runs a query that returns a single number, such as {@code SELECT COUNT(*)}. */
    protected int queryForInt(String sql, String errorContext, Object... params) {
        List<Integer> result = query(sql, rs -> rs.getInt(1), errorContext, params);
        return result.isEmpty() ? 0 : result.get(0);
    }

    /**
     * Runs an INSERT, UPDATE or DELETE in its own connection (auto-commit).
     *
     * @return the number of affected rows
     */
    protected int update(String sql, String errorContext, Object... params) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw ConnectionProvider.translate(errorContext, e);
        }
    }

    /** Same as {@link #update} but uses the caller's transaction connection. */
    protected int update(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** Runs an INSERT inside an open transaction and returns the generated id. */
    protected int insertReturningId(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    /**
     * Gives a new record its public code built from its id (for example APT-000012),
     * in the same transaction as the insert.
     */
    protected String assignCode(Connection conn, String table, String codeColumn, String prefix, int id)
            throws SQLException {
        String code = String.format("%s-%06d", prefix, id);
        update(conn, "UPDATE " + table + " SET " + codeColumn + " = ? WHERE id = ?", code, id);
        return code;
    }

    /**
     * The application's clock. Times are compared with this value instead of MySQL's NOW(),
     * so the results are right even when the database server uses another time zone.
     */
    protected static java.time.LocalDateTime now() {
        return java.time.LocalDateTime.now().withNano(0);
    }

    /** Builds "%text%" for LIKE searches. */
    protected static String like(String text) {
        return "%" + text.trim() + "%";
    }

    protected static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            // Enums are stored by constant name (their toString() is a display label).
            ps.setObject(i + 1, value instanceof Enum<?> e ? e.name() : value);
        }
    }
}
