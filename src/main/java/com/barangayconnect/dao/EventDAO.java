package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.CommunityEvent;
import com.barangayconnect.model.EventStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Community events (table {@code events}). */
public class EventDAO extends BaseDAO {

    private static final String SELECT = "SELECT e.*, u.full_name AS author FROM events e "
            + "LEFT JOIN users u ON u.id = e.created_by ";

    public EventDAO(ConnectionProvider db) {
        super(db);
    }

    /**
     * @param residentView  never drafts
     * @param upcoming      true: today and later (soonest first); false: before today (latest first); null: all
     */
    public List<CommunityEvent> find(boolean residentView, EventStatus status, Boolean upcoming, String text) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentView) {
            sql.append("AND e.status IN ('PUBLISHED', 'CANCELLED') ");
        } else if (status != null) {
            sql.append("AND e.status = ? ");
            params.add(status);
        }
        if (upcoming != null) {
            sql.append(upcoming ? "AND e.event_date >= ? " : "AND e.event_date < ? ");
            params.add(LocalDate.now());
        }
        if (hasText(text)) {
            sql.append("AND (e.title LIKE ? OR e.description LIKE ? OR e.location LIKE ?) ");
            params.add(like(text));
            params.add(like(text));
            params.add(like(text));
        }
        sql.append(Boolean.FALSE.equals(upcoming) ? "ORDER BY e.event_date DESC, e.start_time DESC"
                : "ORDER BY e.event_date, e.start_time");
        return query(sql.toString(), EventDAO::map, "Could not load events", params.toArray());
    }

    public Optional<CommunityEvent> findById(int id) {
        return query(SELECT + "WHERE e.id = ?", EventDAO::map, "Could not load the event", id).stream().findFirst();
    }

    public int insert(Connection conn, String title, String description, LocalDate date, LocalTime start,
                      LocalTime end, String location, int createdBy) throws SQLException {
        return insertReturningId(conn, "INSERT INTO events (title, description, event_date, start_time, end_time, "
                + "location, created_by, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", title, description, date, start, end,
                location, createdBy, now());
    }

    public void update(int id, String title, String description, LocalDate date, LocalTime start, LocalTime end,
                       String location) {
        update("UPDATE events SET title = ?, description = ?, event_date = ?, start_time = ?, end_time = ?, "
                        + "location = ? WHERE id = ?", "Could not save the event",
                title, description, date, start, end, location, id);
    }

    public void updateStatus(int id, EventStatus status) {
        update("UPDATE events SET status = ? WHERE id = ?", "Could not update the event", status, id);
    }

    public int countUpcomingPublished() {
        return queryForInt("SELECT COUNT(*) FROM events WHERE status = 'PUBLISHED' AND event_date >= ?",
                "Could not count events", LocalDate.now());
    }

    private static CommunityEvent map(ResultSet rs) throws SQLException {
        return new CommunityEvent(rs.getInt("id"), rs.getString("title"), rs.getString("description"),
                rs.getObject("event_date", LocalDate.class), rs.getObject("start_time", LocalTime.class),
                rs.getObject("end_time", LocalTime.class), rs.getString("location"),
                EventStatus.valueOf(rs.getString("status")), rs.getString("author"),
                rs.getObject("created_at", LocalDateTime.class), rs.getObject("updated_at", LocalDateTime.class));
    }
}
