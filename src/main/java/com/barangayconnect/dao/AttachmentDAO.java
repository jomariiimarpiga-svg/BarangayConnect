package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.Attachment;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Stores and loads uploaded files (table {@code attachments}). */
public class AttachmentDAO extends BaseDAO {

    private static final String META = "SELECT id, module, record_id, file_name, content_type, size_bytes, "
            + "uploaded_by, created_at FROM attachments ";

    public AttachmentDAO(ConnectionProvider db) {
        super(db);
    }

    public int insert(Connection conn, String module, Integer recordId, String fileName, String contentType,
                      byte[] data, Integer uploadedBy) throws SQLException {
        return insertReturningId(conn, "INSERT INTO attachments (module, record_id, file_name, content_type, "
                + "size_bytes, data, uploaded_by, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                module, recordId, fileName, contentType, data.length, data, uploadedBy, now());
    }

    public List<Attachment> findFor(String module, int recordId) {
        return query(META + "WHERE module = ? AND record_id = ? ORDER BY id", AttachmentDAO::map,
                "Could not load the attached files", module, recordId);
    }

    public Optional<Attachment> findById(int id) {
        return query(META + "WHERE id = ?", AttachmentDAO::map, "Could not load the file", id)
                .stream().findFirst();
    }

    public byte[] loadData(int id) {
        List<byte[]> data = query("SELECT data FROM attachments WHERE id = ?", rs -> rs.getBytes(1),
                "Could not load the file", id);
        return data.isEmpty() ? null : data.get(0);
    }

    public int countFor(String module, int recordId) {
        return queryForInt("SELECT COUNT(*) FROM attachments WHERE module = ? AND record_id = ?",
                "Could not count the attached files", module, recordId);
    }

    public void delete(int id) {
        update("DELETE FROM attachments WHERE id = ?", "Could not remove the file", id);
    }

    private static Attachment map(ResultSet rs) throws SQLException {
        int record = rs.getInt("record_id");
        Integer recordId = rs.wasNull() ? null : record;
        int by = rs.getInt("uploaded_by");
        Integer uploadedBy = rs.wasNull() ? null : by;
        return new Attachment(rs.getInt("id"), rs.getString("module"), recordId, rs.getString("file_name"),
                rs.getString("content_type"), rs.getInt("size_bytes"), uploadedBy,
                rs.getObject("created_at", LocalDateTime.class));
    }
}
