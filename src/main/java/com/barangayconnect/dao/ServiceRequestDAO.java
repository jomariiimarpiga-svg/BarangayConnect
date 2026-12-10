package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.ServiceRequest;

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
 * Reads and writes service requests in the {@code service_requests} table.
 *
 * <p>Results are returned in database ID order. Sorting for display is done in
 * the service layer with the custom Merge Sort, not with SQL ORDER BY.</p>
 */
public class ServiceRequestDAO extends BaseDAO {

    private static final String SELECT_WITH_RESIDENT =
            "SELECT s.*, r.resident_code, "
            + "COALESCE(CONCAT(r.last_name, ', ', r.first_name), '(Profile incomplete)') AS resident_name "
            + "FROM service_requests s JOIN residents r ON r.id = s.resident_id ";

    public ServiceRequestDAO(ConnectionProvider db) {
        super(db);
    }

    /**
     * Searches requests. Every filter is optional: pass {@code null} to ignore it.
     *
     * @param residentId only this resident's requests (used to isolate Resident data)
     * @param status     only this status
     * @param text       partial match on code, type, purpose or resident name
     * @param from       submitted on or after this date
     * @param to         submitted on or before this date
     * @return matching requests in ID order (unsorted for display)
     */
    public List<ServiceRequest> find(Integer residentId, RequestStatus status, String text,
                                     LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(SELECT_WITH_RESIDENT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentId != null) {
            sql.append("AND s.resident_id = ? ");
            params.add(residentId);
        }
        if (status != null) {
            sql.append("AND s.status = ? ");
            params.add(status.name());
        }
        if (text != null && !text.isBlank()) {
            String like = "%" + text.trim() + "%";
            sql.append("AND (s.request_code LIKE ? OR s.request_type LIKE ? OR s.purpose LIKE ? "
                    + "OR r.last_name LIKE ? OR r.first_name LIKE ? OR r.resident_code LIKE ?) ");
            for (int i = 0; i < 6; i++) {
                params.add(like);
            }
        }
        if (from != null) {
            sql.append("AND s.submitted_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append("AND s.submitted_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append("ORDER BY s.id");
        return query(sql.toString(), ServiceRequestDAO::map, "Could not load service requests", params.toArray());
    }

    public Optional<ServiceRequest> findById(int id) {
        return query(SELECT_WITH_RESIDENT + "WHERE s.id = ?", ServiceRequestDAO::map,
                "Could not load the service request", id).stream().findFirst();
    }

    /** Loads only the newest requests needed for a dashboard preview. */
    public List<ServiceRequest> findRecent(int limit) {
        return query(SELECT_WITH_RESIDENT + "ORDER BY s.submitted_at DESC, s.id DESC LIMIT ?",
                ServiceRequestDAO::map, "Could not load recent service requests", Math.max(1, limit));
    }

    /**
     * Inserts a request in an open transaction, then assigns its code (SR-000001)
     * from the generated ID.
     *
     * @return the generated ID
     */
    public int insert(Connection conn, ServiceRequest s) throws SQLException {
        String sql = "INSERT INTO service_requests (resident_id, request_type, purpose, details, status, submitted_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, s.getResidentId());
            ps.setString(2, s.getRequestType());
            ps.setString(3, s.getPurpose());
            ps.setString(4, s.getDetails());
            ps.setString(5, s.getStatus().name());
            ps.setObject(6, s.getSubmittedAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                s.setId(keys.getInt(1));
            }
        }
        String code = String.format("SR-%06d", s.getId());
        update(conn, "UPDATE service_requests SET request_code = ? WHERE id = ?", code, s.getId());
        s.setRequestCode(code);
        return s.getId();
    }

    /**
     * Saves a status change. {@code completed_at} is set when the request is closed.
     */
    public void updateStatus(int id, RequestStatus status, String remarks, LocalDateTime completedAt) {
        update("UPDATE service_requests SET status = ?, admin_remarks = ?, completed_at = ? WHERE id = ?",
                "Could not update the request status", status.name(), remarks, completedAt, id);
    }

    /**
     * Moves a request from PENDING (waiting in the intake queue) to UNDER_REVIEW, only if it is still PENDING.
     *
     * <p>The extra {@code AND status = 'PENDING'} condition makes this safe if
     * another Admin session already accepted the same request: then 0 rows change.</p>
     *
     * @return {@code true} if this call accepted the request
     */
    public boolean acceptIfPending(int id) {
        return update("UPDATE service_requests SET status = 'UNDER_REVIEW' WHERE id = ? AND status = 'PENDING'",
                "Could not accept the request", id) == 1;
    }

    /**
     * Counts requests per status.
     *
     * @param residentId count only this resident's requests, or {@code null} for all
     * @return a map that contains every status (0 when there are none)
     */
    public Map<RequestStatus, Integer> countByStatus(Integer residentId) {
        String sql = "SELECT status, COUNT(*) FROM service_requests "
                + (residentId == null ? "" : "WHERE resident_id = ? ") + "GROUP BY status";
        Object[] params = residentId == null ? new Object[0] : new Object[]{residentId};

        Map<RequestStatus, Integer> counts = new EnumMap<>(RequestStatus.class);
        for (RequestStatus status : RequestStatus.values()) {
            counts.put(status, 0);
        }
        query(sql, rs -> Map.entry(RequestStatus.valueOf(rs.getString(1)), rs.getInt(2)),
                "Could not count service requests", params)
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return counts;
    }

    private static ServiceRequest map(ResultSet rs) throws SQLException {
        ServiceRequest s = new ServiceRequest();
        s.setId(rs.getInt("id"));
        s.setRequestCode(rs.getString("request_code"));
        s.setResidentId(rs.getInt("resident_id"));
        s.setResidentCode(rs.getString("resident_code"));
        s.setResidentName(rs.getString("resident_name"));
        s.setRequestType(rs.getString("request_type"));
        s.setPurpose(rs.getString("purpose"));
        s.setDetails(rs.getString("details"));
        s.setStatus(RequestStatus.valueOf(rs.getString("status")));
        s.setAdminRemarks(rs.getString("admin_remarks"));
        s.setSubmittedAt(rs.getObject("submitted_at", LocalDateTime.class));
        s.setCompletedAt(rs.getObject("completed_at", LocalDateTime.class));
        s.setUpdatedAt(rs.getObject("updated_at", LocalDateTime.class));
        return s;
    }
}
