package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.AuditLog;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores and reads audit trail entries in the {@code audit_logs} table.
 */
public class AuditLogDAO extends BaseDAO {

    private static final String SELECT_COLUMNS = "SELECT * FROM audit_logs ";

    public AuditLogDAO(ConnectionProvider db) {
        super(db);
    }

    public void insert(AuditLog log) {
        update("INSERT INTO audit_logs (user_id, username, action, entity_type, entity_ref, details, "
                        + "old_value, new_value) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "Could not write the audit log",
                log.getUserId(), log.getUsername(), log.getAction(),
                log.getEntityType(), log.getEntityRef(), log.getDetails(),
                truncate(log.getOldValue()), truncate(log.getNewValue()));
    }

    private static String truncate(String value) {
        return value == null || value.length() <= 255 ? value : value.substring(0, 252) + "...";
    }

    /** The most recent entries, newest first (dashboard "Recent activities"). */
    public List<AuditLog> findRecent(int limit) {
        return query(SELECT_COLUMNS + "ORDER BY created_at DESC, id DESC LIMIT ?",
                AuditLogDAO::map, "Could not load recent activity", limit);
    }

    /**
     * Searches the audit trail. Every filter is optional.
     *
     * @param text  partial match on username, action, record reference or details
     * @param from  on or after this date
     * @param to    on or before this date
     * @param limit maximum number of rows to return
     * @return matching entries, newest first
     */
    public List<AuditLog> search(String text, LocalDate from, LocalDate to, int limit) {
        StringBuilder sql = new StringBuilder(SELECT_COLUMNS).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            String like = "%" + text.trim() + "%";
            sql.append("AND (username LIKE ? OR action LIKE ? OR entity_ref LIKE ? OR details LIKE ?) ");
            for (int i = 0; i < 4; i++) {
                params.add(like);
            }
        }
        if (from != null) {
            sql.append("AND created_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append("AND created_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append("ORDER BY created_at DESC, id DESC LIMIT ?");
        params.add(limit);
        return query(sql.toString(), AuditLogDAO::map, "Could not load the audit trail", params.toArray());
    }

    /**
     * All entries about one record, oldest first. Used as the complaint and
     * request history (for example every status change of CMP-000012).
     */
    public List<AuditLog> findByEntity(String entityType, String entityRef) {
        return query(SELECT_COLUMNS + "WHERE entity_type = ? AND entity_ref = ? ORDER BY created_at, id",
                AuditLogDAO::map, "Could not load the record history", entityType, entityRef);
    }

    private static AuditLog map(ResultSet rs) throws SQLException {
        AuditLog log = new AuditLog();
        log.setId(rs.getLong("id"));
        int userId = rs.getInt("user_id");
        log.setUserId(rs.wasNull() ? null : userId);
        log.setUsername(rs.getString("username"));
        log.setAction(rs.getString("action"));
        log.setEntityType(rs.getString("entity_type"));
        log.setEntityRef(rs.getString("entity_ref"));
        log.setDetails(rs.getString("details"));
        log.setOldValue(rs.getString("old_value"));
        log.setNewValue(rs.getString("new_value"));
        log.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return log;
    }
}
