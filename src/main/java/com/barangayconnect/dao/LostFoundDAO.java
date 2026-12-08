package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.LostFoundReport;
import com.barangayconnect.model.LostFoundStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Lost and found reports (table {@code lost_found_reports}). */
public class LostFoundDAO extends BaseDAO {

    private static final String SELECT = "SELECT l.*, r.resident_code, "
            + "COALESCE(CONCAT(r.last_name, ', ', r.first_name), '(Profile incomplete)') AS resident_name "
            + "FROM lost_found_reports l JOIN residents r ON r.id = l.resident_id ";

    public LostFoundDAO(ConnectionProvider db) {
        super(db);
    }

    public List<LostFoundReport> find(Integer residentId, LostFoundReport.Type type, LostFoundStatus status,
                                      String text, LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentId != null) {
            sql.append("AND l.resident_id = ? ");
            params.add(residentId);
        }
        if (type != null) {
            sql.append("AND l.report_type = ? ");
            params.add(type);
        }
        if (status != null) {
            sql.append("AND l.status = ? ");
            params.add(status);
        }
        if (hasText(text)) {
            sql.append("AND (l.report_code LIKE ? OR l.item_name LIKE ? OR l.item_category LIKE ? "
                    + "OR l.location LIKE ? OR r.last_name LIKE ?) ");
            for (int i = 0; i < 5; i++) {
                params.add(like(text));
            }
        }
        if (from != null) {
            sql.append("AND l.submitted_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append("AND l.submitted_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append("ORDER BY l.submitted_at DESC, l.id DESC");
        return query(sql.toString(), LostFoundDAO::map, "Could not load lost and found reports", params.toArray());
    }

    public Optional<LostFoundReport> findById(int id) {
        return query(SELECT + "WHERE l.id = ?", LostFoundDAO::map, "Could not load the report", id)
                .stream().findFirst();
    }

    public int insert(Connection conn, int residentId, LostFoundReport.Type type, String itemName, String category,
                      String description, LocalDate eventDate, String location, String contact) throws SQLException {
        int id = insertReturningId(conn, "INSERT INTO lost_found_reports (resident_id, report_type, item_name, "
                + "item_category, description, event_date, location, contact_info, submitted_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                residentId, type, itemName, category, description, eventDate, location, contact, now());
        assignCode(conn, "lost_found_reports", "report_code", "LF", id);
        return id;
    }

    public void updateStatus(int id, LostFoundStatus status, String notes) {
        update("UPDATE lost_found_reports SET status = ?, admin_notes = ? WHERE id = ?",
                "Could not update the report", status, notes, id);
    }

    public int countUnresolved() {
        return queryForInt("SELECT COUNT(*) FROM lost_found_reports WHERE status IN ('OPEN', 'UNDER_REVIEW')",
                "Could not count lost and found reports");
    }

    private static LostFoundReport map(ResultSet rs) throws SQLException {
        return new LostFoundReport(rs.getInt("id"), rs.getString("report_code"), rs.getInt("resident_id"),
                rs.getString("resident_code"), rs.getString("resident_name"),
                LostFoundReport.Type.valueOf(rs.getString("report_type")), rs.getString("item_name"),
                rs.getString("item_category"), rs.getString("description"),
                rs.getObject("event_date", LocalDate.class), rs.getString("location"), rs.getString("contact_info"),
                LostFoundStatus.valueOf(rs.getString("status")), rs.getString("admin_notes"),
                rs.getObject("submitted_at", LocalDateTime.class), rs.getObject("updated_at", LocalDateTime.class));
    }
}
