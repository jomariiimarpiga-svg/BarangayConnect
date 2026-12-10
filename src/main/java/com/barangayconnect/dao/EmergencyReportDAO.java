package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.EmergencyReport;
import com.barangayconnect.model.EmergencyStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Emergency reports (table {@code emergency_reports}). */
public class EmergencyReportDAO extends BaseDAO {

    private static final String SELECT = "SELECT e.*, r.resident_code, "
            + "COALESCE(CONCAT(r.last_name, ', ', r.first_name), '(Profile incomplete)') AS resident_name "
            + "FROM emergency_reports e JOIN residents r ON r.id = e.resident_id ";

    public EmergencyReportDAO(ConnectionProvider db) {
        super(db);
    }

    public List<EmergencyReport> find(Integer residentId, EmergencyStatus status, String text,
                                      LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentId != null) {
            sql.append("AND e.resident_id = ? ");
            params.add(residentId);
        }
        if (status != null) {
            sql.append("AND e.status = ? ");
            params.add(status);
        }
        if (hasText(text)) {
            sql.append("AND (e.report_code LIKE ? OR e.category LIKE ? OR e.location LIKE ? "
                    + "OR r.last_name LIKE ? OR r.resident_code LIKE ?) ");
            for (int i = 0; i < 5; i++) {
                params.add(like(text));
            }
        }
        if (from != null) {
            sql.append("AND e.submitted_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append("AND e.submitted_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        // Active reports first (New, Acknowledged, Responding), then newest.
        sql.append("ORDER BY FIELD(e.status, 'NEW', 'ACKNOWLEDGED', 'RESPONDING', 'RESOLVED', 'CLOSED'), "
                + "e.submitted_at DESC, e.id DESC");
        return query(sql.toString(), EmergencyReportDAO::map, "Could not load emergency reports", params.toArray());
    }

    public Optional<EmergencyReport> findById(int id) {
        return query(SELECT + "WHERE e.id = ?", EmergencyReportDAO::map, "Could not load the emergency report", id)
                .stream().findFirst();
    }

    /** Loads a bounded newest-first preview without materializing the full report history. */
    public List<EmergencyReport> findRecent(int limit) {
        return query(SELECT + "ORDER BY e.submitted_at DESC, e.id DESC LIMIT ?",
                EmergencyReportDAO::map, "Could not load recent emergency reports", Math.max(1, limit));
    }

    public int insert(Connection conn, int residentId, String category, String description, String location,
                      LocalDateTime incidentAt, String contact) throws SQLException {
        int id = insertReturningId(conn, "INSERT INTO emergency_reports (resident_id, category, description, "
                + "location, incident_at, contact_number, submitted_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                residentId, category, description, location, incidentAt, contact, now());
        assignCode(conn, "emergency_reports", "report_code", "EMR", id);
        return id;
    }

    public void updateStatus(int id, EmergencyStatus status, String responseNotes, String resolution,
                             LocalDateTime closedAt) {
        update("UPDATE emergency_reports SET status = ?, response_notes = ?, resolution_details = ?, "
                        + "closed_at = COALESCE(?, closed_at) WHERE id = ?", "Could not update the emergency report",
                status, responseNotes, resolution, closedAt, id);
    }

    public int countActive(Integer residentId) {
        return queryForInt("SELECT COUNT(*) FROM emergency_reports WHERE status IN ('NEW', 'ACKNOWLEDGED', "
                        + "'RESPONDING')" + (residentId == null ? "" : " AND resident_id = " + residentId.intValue()),
                "Could not count emergency reports");
    }

    private static EmergencyReport map(ResultSet rs) throws SQLException {
        return new EmergencyReport(rs.getInt("id"), rs.getString("report_code"), rs.getInt("resident_id"),
                rs.getString("resident_code"), rs.getString("resident_name"), rs.getString("category"),
                rs.getString("description"), rs.getString("location"),
                rs.getObject("incident_at", LocalDateTime.class), rs.getString("contact_number"),
                EmergencyStatus.valueOf(rs.getString("status")), rs.getString("response_notes"),
                rs.getString("resolution_details"), rs.getObject("submitted_at", LocalDateTime.class),
                rs.getObject("closed_at", LocalDateTime.class), rs.getObject("updated_at", LocalDateTime.class));
    }
}
