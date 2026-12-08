package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.Notification;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Notifications (table {@code notifications}). A notification whose {@code created_at} is in
 * the future (an announcement scheduled for later) is not returned until that time.
 */
public class NotificationDAO extends BaseDAO {

    private static final String SELECT = "SELECT n.*, u.username FROM notifications n "
            + "JOIN users u ON u.id = n.user_id ";

    public NotificationDAO(ConnectionProvider db) {
        super(db);
    }

    public void insert(int userId, String title, String message, String module, String recordRef,
                       LocalDateTime createdAt) {
        update("INSERT INTO notifications (user_id, title, message, module, record_ref, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?)", "Could not save the notification",
                userId, title, message, module, recordRef, createdAt);
    }

    /**
     * One notification for every active account of a role. With {@code onlyOptedIn}, residents who
     * turned off "Notify me about announcements and events" are skipped.
     *
     * @return the number of notifications created
     */
    public int insertForRole(String role, boolean onlyOptedIn, String title, String message, String module,
                             String recordRef, LocalDateTime createdAt) {
        return update("INSERT INTO notifications (user_id, title, message, module, record_ref, created_at) "
                        + "SELECT id, ?, ?, ?, ?, ? FROM users WHERE role = ? AND is_active = TRUE"
                        + (onlyOptedIn ? " AND notify_announcements = TRUE" : ""),
                "Could not send the notifications", title, message, module, recordRef, createdAt, role);
    }

    public List<Notification> findForUser(int userId, boolean unreadOnly, String text) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE n.user_id = ? AND n.created_at <= ? ");
        List<Object> params = new ArrayList<>(List.of(userId, now()));
        if (unreadOnly) {
            sql.append("AND n.is_read = FALSE ");
        }
        if (hasText(text)) {
            sql.append("AND (n.title LIKE ? OR n.message LIKE ? OR n.record_ref LIKE ?) ");
            params.add(like(text));
            params.add(like(text));
            params.add(like(text));
        }
        sql.append("ORDER BY n.created_at DESC, n.id DESC LIMIT 500");
        return query(sql.toString(), NotificationDAO::map, "Could not load notifications", params.toArray());
    }

    /** Notifications of one user about one record (shown in transaction details). */
    public List<Notification> findForRecord(int userId, String module, String recordRef) {
        return query(SELECT + "WHERE n.user_id = ? AND n.module = ? AND n.record_ref = ? AND n.created_at <= ? "
                        + "ORDER BY n.created_at DESC, n.id DESC", NotificationDAO::map,
                "Could not load notifications", userId, module, recordRef, now());
    }

    /** Admin monitoring: every notification sent, newest first. */
    public List<Notification> findAll(String text, LocalDate from, LocalDate to, int limit) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (hasText(text)) {
            sql.append("AND (n.title LIKE ? OR n.message LIKE ? OR n.record_ref LIKE ? OR u.username LIKE ?) ");
            for (int i = 0; i < 4; i++) {
                params.add(like(text));
            }
        }
        if (from != null) {
            sql.append("AND n.created_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append("AND n.created_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append("ORDER BY n.created_at DESC, n.id DESC LIMIT ?");
        params.add(limit);
        return query(sql.toString(), NotificationDAO::map, "Could not load notifications", params.toArray());
    }

    public int countUnread(int userId) {
        return queryForInt("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = FALSE "
                + "AND created_at <= ?", "Could not count notifications", userId, now());
    }

    /** Marks one notification as read, only if it belongs to the user. */
    public boolean markRead(long id, int userId) {
        return update("UPDATE notifications SET is_read = TRUE, read_at = ? "
                + "WHERE id = ? AND user_id = ? AND is_read = FALSE", "Could not update the notification",
                now(), id, userId) == 1;
    }

    public int markAllRead(int userId) {
        return update("UPDATE notifications SET is_read = TRUE, read_at = ? "
                + "WHERE user_id = ? AND is_read = FALSE AND created_at <= ?",
                "Could not update the notifications", now(), userId, now());
    }

    private static Notification map(ResultSet rs) throws SQLException {
        return new Notification(rs.getLong("id"), rs.getInt("user_id"), rs.getString("username"),
                rs.getString("title"), rs.getString("message"), rs.getString("module"),
                rs.getString("record_ref"), rs.getBoolean("is_read"),
                rs.getObject("created_at", LocalDateTime.class), rs.getObject("read_at", LocalDateTime.class));
    }
}
