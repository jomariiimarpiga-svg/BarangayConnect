package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.Announcement;
import com.barangayconnect.model.PublicationStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Announcements (table {@code announcements}). */
public class AnnouncementDAO extends BaseDAO {

    private static final String SELECT = "SELECT a.*, u.full_name AS author FROM announcements a "
            + "LEFT JOIN users u ON u.id = a.created_by ";

    public AnnouncementDAO(ConnectionProvider db) {
        super(db);
    }

    /**
     * @param residentView only published announcements whose date has arrived, important ones first
     */
    public List<Announcement> find(boolean residentView, PublicationStatus status, String category, String text,
                                   int limit) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentView) {
            sql.append("AND a.status = 'PUBLISHED' AND a.publish_at <= ? ");
            params.add(now());
        } else if (status != null) {
            sql.append("AND a.status = ? ");
            params.add(status);
        }
        if (hasText(category)) {
            sql.append("AND a.category = ? ");
            params.add(category);
        }
        if (hasText(text)) {
            sql.append("AND (a.title LIKE ? OR a.body LIKE ? OR a.category LIKE ?) ");
            params.add(like(text));
            params.add(like(text));
            params.add(like(text));
        }
        sql.append(residentView ? "ORDER BY a.publish_at DESC, a.id DESC " : "ORDER BY a.updated_at DESC, a.id DESC ");
        sql.append("LIMIT ?");
        params.add(limit);
        return query(sql.toString(), AnnouncementDAO::map, "Could not load announcements", params.toArray());
    }

    public Optional<Announcement> findById(int id) {
        return query(SELECT + "WHERE a.id = ?", AnnouncementDAO::map, "Could not load the announcement", id)
                .stream().findFirst();
    }

    public int insert(Connection conn, String title, String category, String body, boolean important,
                      LocalDateTime publishAt, int createdBy) throws SQLException {
        return insertReturningId(conn, "INSERT INTO announcements (title, category, body, is_important, "
                + "publish_at, created_by, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)", title, category, body, important,
                publishAt, createdBy, now());
    }

    public void update(int id, String title, String category, String body, boolean important,
                       LocalDateTime publishAt) {
        update("UPDATE announcements SET title = ?, category = ?, body = ?, is_important = ?, publish_at = ? "
                        + "WHERE id = ?", "Could not save the announcement",
                title, category, body, important, publishAt, id);
    }

    public void updateStatus(int id, PublicationStatus status, LocalDateTime publishAt) {
        update("UPDATE announcements SET status = ?, publish_at = ? WHERE id = ?",
                "Could not update the announcement", status, publishAt, id);
    }

    public void delete(int id) {
        update("DELETE FROM announcements WHERE id = ?", "Could not delete the announcement", id);
    }

    public int countPublished() {
        return queryForInt("SELECT COUNT(*) FROM announcements WHERE status = 'PUBLISHED' AND publish_at <= ?",
                "Could not count announcements", now());
    }

    private static Announcement map(ResultSet rs) throws SQLException {
        return new Announcement(rs.getInt("id"), rs.getString("title"), rs.getString("category"),
                rs.getString("body"), rs.getBoolean("is_important"),
                PublicationStatus.valueOf(rs.getString("status")), rs.getObject("publish_at", LocalDateTime.class),
                rs.getString("author"), rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class));
    }
}
