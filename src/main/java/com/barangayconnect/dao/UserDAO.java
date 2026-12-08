package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.ThemePreference;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Reads and writes login accounts in the {@code users} table.
 */
public class UserDAO extends BaseDAO {

    private static final String SELECT_COLUMNS =
            "SELECT id, username, password_hash, role, full_name, is_active, notify_announcements, theme_preference, "
            + "last_login_at, created_at FROM users ";

    public UserDAO(ConnectionProvider db) {
        super(db);
    }

    /**
     * Finds an account by username. MySQL's default collation compares
     * case-insensitively, so "Admin" and "admin" match the same account.
     *
     * @param username the login name
     * @return the account, or empty if it does not exist
     */
    public Optional<User> findByUsername(String username) {
        return query(SELECT_COLUMNS + "WHERE username = ?", UserDAO::map,
                "Could not load the user account", username).stream().findFirst();
    }

    public Optional<User> findById(int id) {
        return query(SELECT_COLUMNS + "WHERE id = ?", UserDAO::map,
                "Could not load the user account", id).stream().findFirst();
    }

    public boolean usernameExists(String username) {
        return queryForInt("SELECT COUNT(*) FROM users WHERE username = ?",
                "Could not check the username", username) > 0;
    }

    /**
     * Inserts a new account using a connection that belongs to an open transaction.
     *
     * @param conn the transaction connection (not closed here)
     * @param user the account to save; its generated ID is set on success
     * @return the generated user ID
     */
    public int insert(Connection conn, User user) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, role, full_name, is_active) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, user.getRole().name());
            ps.setString(4, user.getFullName());
            ps.setBoolean(5, user.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                user.setId(keys.getInt(1));
                return user.getId();
            }
        }
    }

    public void updateLastLogin(int userId) {
        update("UPDATE users SET last_login_at = ? WHERE id = ?",
                "Could not record the login time", LocalDateTime.now(), userId);
    }

    public void updatePasswordHash(int userId, String passwordHash) {
        update("UPDATE users SET password_hash = ? WHERE id = ?",
                "Could not change the password", passwordHash, userId);
    }

    public void updateFullName(int userId, String fullName) {
        update("UPDATE users SET full_name = ? WHERE id = ?",
                "Could not update the account name", fullName, userId);
    }

    /** Keeps the account name in sync when the linked resident's name changes (same transaction). */
    public void updateFullName(Connection conn, int userId, String fullName) throws SQLException {
        update(conn, "UPDATE users SET full_name = ? WHERE id = ?", fullName, userId);
    }

    /** Enables or disables login for an account (used when a resident is deactivated). */
    public void setActive(Connection conn, int userId, boolean active) throws SQLException {
        update(conn, "UPDATE users SET is_active = ? WHERE id = ?", active, userId);
    }

    public void delete(Connection conn, int userId) throws SQLException {
        update(conn, "DELETE FROM users WHERE id = ?", userId);
    }

    private static User map(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(UserRole.valueOf(rs.getString("role")));
        user.setFullName(rs.getString("full_name"));
        user.setActive(rs.getBoolean("is_active"));
        user.setNotifyAnnouncements(rs.getBoolean("notify_announcements"));
        user.setThemePreference(ThemePreference.fromDatabase(rs.getString("theme_preference")));
        user.setLastLoginAt(rs.getObject("last_login_at", LocalDateTime.class));
        user.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return user;
    }
    /** Saves the "notify me about announcements and events" account setting. */
    public void updateNotifyAnnouncements(int userId, boolean notify) {
        update("UPDATE users SET notify_announcements = ? WHERE id = ?",
                "Could not save the notification setting", notify, userId);
    }

    /** Saves an account's Appearance setting (Light, Dark or System default). */
    public void updateThemePreference(int userId, ThemePreference preference) {
        update("UPDATE users SET theme_preference = ? WHERE id = ?",
                "Could not save the appearance setting", preference.name(), userId);
    }

    /** Activates or deactivates an account (outside a transaction). */
    public void setActive(int userId, boolean active) {
        update("UPDATE users SET is_active = ? WHERE id = ?", "Could not change the account status", active, userId);
    }

    /** All Admin accounts (for assigning complaints). */
    public List<User> findAdmins() {
        return query(SELECT_COLUMNS + "WHERE role = 'ADMIN' AND is_active = TRUE ORDER BY full_name",
                UserDAO::map, "Could not load the admin accounts");
    }

    /** One row of the Admin's "Resident Accounts" page. */
    public record ResidentAccount(int userId, String username, String residentCode, String residentName,
                                  boolean active, boolean profileCompleted, LocalDateTime lastLoginAt,
                                  LocalDateTime createdAt) {
    }

    /** Resident login accounts with their Resident ID, optionally filtered by text. */
    public List<ResidentAccount> findResidentAccounts(String text, Boolean active) {
        StringBuilder sql = new StringBuilder("SELECT u.id, u.username, u.is_active, u.last_login_at, u.created_at, "
                + "r.resident_code, r.profile_completed, "
                + "COALESCE(CONCAT(r.last_name, ', ', r.first_name), '(Profile incomplete)') AS resident_name "
                + "FROM users u LEFT JOIN residents r ON r.user_id = u.id WHERE u.role = 'RESIDENT' ");
        java.util.List<Object> params = new java.util.ArrayList<>();
        if (hasText(text)) {
            sql.append("AND (u.username LIKE ? OR r.resident_code LIKE ? OR r.last_name LIKE ? OR r.first_name LIKE ?) ");
            for (int i = 0; i < 4; i++) {
                params.add(like(text));
            }
        }
        if (active != null) {
            sql.append("AND u.is_active = ? ");
            params.add(active);
        }
        sql.append("ORDER BY r.resident_code IS NULL, r.resident_code, u.username");
        return query(sql.toString(), rs -> new ResidentAccount(rs.getInt("id"), rs.getString("username"),
                rs.getString("resident_code"), rs.getString("resident_name"), rs.getBoolean("is_active"),
                rs.getBoolean("profile_completed"), rs.getObject("last_login_at", LocalDateTime.class),
                rs.getObject("created_at", LocalDateTime.class)), "Could not load the resident accounts",
                params.toArray());
    }
}
