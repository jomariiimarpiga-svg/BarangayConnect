package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.Feedback;
import com.barangayconnect.model.FeedbackStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Feedback and suggestions (table {@code feedback}). */
public class FeedbackDAO extends BaseDAO {

    private static final String SELECT = "SELECT f.*, r.resident_code, "
            + "COALESCE(CONCAT(r.last_name, ', ', r.first_name), '(Profile incomplete)') AS resident_name "
            + "FROM feedback f JOIN residents r ON r.id = f.resident_id ";

    public FeedbackDAO(ConnectionProvider db) {
        super(db);
    }

    public List<Feedback> find(Integer residentId, Feedback.Type type, FeedbackStatus status, String category,
                               String text, LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentId != null) {
            sql.append("AND f.resident_id = ? ");
            params.add(residentId);
        }
        if (type != null) {
            sql.append("AND f.feedback_type = ? ");
            params.add(type);
        }
        if (status != null) {
            sql.append("AND f.status = ? ");
            params.add(status);
        }
        if (hasText(category)) {
            sql.append("AND f.category = ? ");
            params.add(category);
        }
        if (hasText(text)) {
            sql.append("AND (f.feedback_code LIKE ? OR f.subject LIKE ? OR f.message LIKE ? OR r.last_name LIKE ?) ");
            for (int i = 0; i < 4; i++) {
                params.add(like(text));
            }
        }
        if (from != null) {
            sql.append("AND f.submitted_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append("AND f.submitted_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append("ORDER BY f.submitted_at DESC, f.id DESC");
        return query(sql.toString(), FeedbackDAO::map, "Could not load feedback", params.toArray());
    }

    public Optional<Feedback> findById(int id) {
        return query(SELECT + "WHERE f.id = ?", FeedbackDAO::map, "Could not load the feedback", id)
                .stream().findFirst();
    }

    public int insert(Connection conn, int residentId, Feedback.Type type, String subject, String message,
                      Integer rating) throws SQLException {
        int id = insertReturningId(conn, "INSERT INTO feedback (resident_id, feedback_type, subject, message, rating, "
                + "submitted_at) VALUES (?, ?, ?, ?, ?, ?)", residentId, type, subject, message, rating, now());
        assignCode(conn, "feedback", "feedback_code", "FB", id);
        return id;
    }

    public void updateHandling(int id, FeedbackStatus status, String category, String internalNotes) {
        update("UPDATE feedback SET status = ?, category = ?, internal_notes = ? WHERE id = ?",
                "Could not update the feedback", status, category, internalNotes, id);
    }

    public int countNew() {
        return queryForInt("SELECT COUNT(*) FROM feedback WHERE status IN ('NEW', 'IN_REVIEW')",
                "Could not count feedback");
    }

    private static Feedback map(ResultSet rs) throws SQLException {
        int ratingValue = rs.getInt("rating");
        Integer rating = rs.wasNull() ? null : ratingValue;
        return new Feedback(rs.getInt("id"), rs.getString("feedback_code"), rs.getInt("resident_id"),
                rs.getString("resident_code"), rs.getString("resident_name"),
                Feedback.Type.valueOf(rs.getString("feedback_type")), rs.getString("category"),
                rs.getString("subject"), rs.getString("message"), rating,
                FeedbackStatus.valueOf(rs.getString("status")), rs.getString("internal_notes"),
                rs.getObject("submitted_at", LocalDateTime.class), rs.getObject("updated_at", LocalDateTime.class));
    }
}
