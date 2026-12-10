package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads and writes complaints in the {@code complaints} table.
 *
 * <p>Every SELECT joins the {@code residents} table so the complaint list can
 * show the resident's code and name without extra queries.</p>
 */
public class ComplaintDAO extends BaseDAO {

    private static final String SELECT_WITH_RESIDENT =
            "SELECT c.*, r.resident_code, "
            + "COALESCE(CONCAT(r.last_name, ', ', r.first_name), '(Profile incomplete)') AS resident_name, "
            + "a.full_name AS assigned_name "
            + "FROM complaints c JOIN residents r ON r.id = c.resident_id "
            + "LEFT JOIN users a ON a.id = c.assigned_admin_id ";

    public ComplaintDAO(ConnectionProvider db) {
        super(db);
    }

    /**
     * Searches complaints. Every filter is optional: pass {@code null} to ignore it.
     *
     * @param residentId only this resident's complaints (used to isolate Resident data)
     * @param status     only this status
     * @param priority   only this priority
     * @param text       partial match on code, subject, category or resident name
     * @param from       submitted on or after this date
     * @param to         submitted on or before this date
     * @return matching complaints, newest first
     */
    public List<Complaint> find(Integer residentId, ComplaintStatus status, PriorityLevel priority,
                                String text, LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(SELECT_WITH_RESIDENT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentId != null) {
            sql.append("AND c.resident_id = ? ");
            params.add(residentId);
        }
        if (status != null) {
            sql.append("AND c.status = ? ");
            params.add(status.name());
        }
        if (priority != null) {
            sql.append("AND c.priority = ? ");
            params.add(priority.name());
        }
        if (text != null && !text.isBlank()) {
            String like = "%" + text.trim() + "%";
            sql.append("AND (c.complaint_code LIKE ? OR c.subject LIKE ? OR c.category LIKE ? "
                    + "OR c.category_other LIKE ? OR r.last_name LIKE ? OR r.first_name LIKE ? "
                    + "OR r.resident_code LIKE ?) ");
            for (int i = 0; i < 7; i++) {
                params.add(like);
            }
        }
        if (from != null) {
            sql.append("AND c.submitted_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append("AND c.submitted_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append("ORDER BY c.submitted_at DESC, c.id DESC");
        return query(sql.toString(), ComplaintDAO::map, "Could not load complaints", params.toArray());
    }

    /** All complaints that are not yet Resolved or Rejected (input for the priority queue). */
    public List<Complaint> findOpen() {
        return query(SELECT_WITH_RESIDENT + "WHERE c.status NOT IN ('RESOLVED', 'REJECTED')",
                ComplaintDAO::map, "Could not load open complaints");
    }

    /** Loads only the newest complaints needed for a dashboard preview. */
    public List<Complaint> findRecent(int limit) {
        return query(SELECT_WITH_RESIDENT + "ORDER BY c.submitted_at DESC, c.id DESC LIMIT ?",
                ComplaintDAO::map, "Could not load recent complaints", Math.max(1, limit));
    }

    public Optional<Complaint> findById(int id) {
        return query(SELECT_WITH_RESIDENT + "WHERE c.id = ?", ComplaintDAO::map,
                "Could not load the complaint", id).stream().findFirst();
    }

    /**
     * Inserts a complaint in an open transaction, then assigns its code (CMP-000001)
     * from the generated ID.
     *
     * @return the generated ID
     */
    public int insert(Connection conn, Complaint c) throws SQLException {
        String sql = "INSERT INTO complaints (resident_id, category, category_other, subject, description, "
                + "location, incident_date, priority, status, is_confidential, submitted_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, c.getResidentId());
            ps.setString(2, c.getCategory());
            ps.setString(3, c.getCategoryOther());
            ps.setString(4, c.getSubject());
            ps.setString(5, c.getDescription());
            ps.setString(6, c.getLocation());
            ps.setObject(7, c.getIncidentDate());
            ps.setString(8, c.getPriority().name());
            ps.setString(9, c.getStatus().name());
            ps.setBoolean(10, c.isConfidential());
            ps.setObject(11, c.getSubmittedAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                c.setId(keys.getInt(1));
            }
        }
        String code = String.format("CMP-%06d", c.getId());
        update(conn, "UPDATE complaints SET complaint_code = ? WHERE id = ?", code, c.getId());
        c.setComplaintCode(code);
        return c.getId();
    }

    /**
     * Saves a status change. {@code resolved_at} is set when the complaint is closed.
     */
    public void updateStatus(int id, ComplaintStatus status, String remarks, LocalDateTime resolvedAt) {
        update("UPDATE complaints SET status = ?, admin_remarks = ?, resolved_at = ? WHERE id = ?",
                "Could not update the complaint status", status.name(), remarks, resolvedAt, id);
    }

    public void updatePriority(int id, PriorityLevel priority) {
        update("UPDATE complaints SET priority = ? WHERE id = ?",
                "Could not update the complaint priority", priority.name(), id);
    }

    /**
     * Counts complaints per status.
     *
     * @param residentId count only this resident's complaints, or {@code null} for all
     * @return a map that contains every status (0 when there are none)
     */
    public Map<ComplaintStatus, Integer> countByStatus(Integer residentId) {
        String sql = "SELECT status, COUNT(*) FROM complaints "
                + (residentId == null ? "" : "WHERE resident_id = ? ") + "GROUP BY status";
        Object[] params = residentId == null ? new Object[0] : new Object[]{residentId};

        Map<ComplaintStatus, Integer> counts = new EnumMap<>(ComplaintStatus.class);
        for (ComplaintStatus status : ComplaintStatus.values()) {
            counts.put(status, 0);
        }
        query(sql, rs -> Map.entry(ComplaintStatus.valueOf(rs.getString(1)), rs.getInt(2)),
                "Could not count complaints", params)
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return counts;
    }

    /** Counts open complaints with the given priority (for the "Urgent complaints" card). */
    public int countOpenByPriority(PriorityLevel priority) {
        return queryForInt("SELECT COUNT(*) FROM complaints "
                        + "WHERE priority = ? AND status NOT IN ('RESOLVED', 'REJECTED')",
                "Could not count complaints", priority.name());
    }

    private static Complaint map(ResultSet rs) throws SQLException {
        Complaint c = new Complaint();
        c.setId(rs.getInt("id"));
        c.setComplaintCode(rs.getString("complaint_code"));
        c.setResidentId(rs.getInt("resident_id"));
        c.setResidentCode(rs.getString("resident_code"));
        c.setResidentName(rs.getString("resident_name"));
        c.setCategory(rs.getString("category"));
        c.setCategoryOther(rs.getString("category_other"));
        c.setConfidential(rs.getBoolean("is_confidential"));
        int assigned = rs.getInt("assigned_admin_id");
        c.setAssignedAdminId(rs.wasNull() ? null : assigned);
        c.setAssignedAdminName(rs.getString("assigned_name"));
        c.setSubject(rs.getString("subject"));
        c.setDescription(rs.getString("description"));
        c.setLocation(rs.getString("location"));
        c.setIncidentDate(rs.getObject("incident_date", LocalDate.class));
        c.setPriority(PriorityLevel.valueOf(rs.getString("priority")));
        c.setStatus(ComplaintStatus.valueOf(rs.getString("status")));
        c.setAdminRemarks(rs.getString("admin_remarks"));
        c.setSubmittedAt(rs.getObject("submitted_at", LocalDateTime.class));
        c.setResolvedAt(rs.getObject("resolved_at", LocalDateTime.class));
        c.setUpdatedAt(rs.getObject("updated_at", LocalDateTime.class));
        return c;
    }
    /** Assigns the complaint to an Admin account (or clears the assignment with null). */
    public void updateAssignment(int id, Integer adminUserId) {
        update("UPDATE complaints SET assigned_admin_id = ? WHERE id = ?",
                "Could not assign the complaint", adminUserId, id);
    }
}
