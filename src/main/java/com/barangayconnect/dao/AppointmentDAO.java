package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.Appointment;
import com.barangayconnect.model.AppointmentSlot;
import com.barangayconnect.model.AppointmentStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Appointment schedules (slots) and bookings. */
public class AppointmentDAO extends BaseDAO {

    /** Pending and Approved bookings take up a place in a slot. */
    private static final String BOOKED = "(SELECT COUNT(*) FROM appointments b WHERE b.slot_id = s.id "
            + "AND b.status IN ('PENDING', 'APPROVED'))";
    private static final String SLOT_SELECT = "SELECT s.*, " + BOOKED + " AS booked FROM appointment_slots s ";
    private static final String SELECT = "SELECT a.*, s.slot_date, s.start_time, s.end_time, r.resident_code, "
            + "COALESCE(CONCAT(r.last_name, ', ', r.first_name), '(Profile incomplete)') AS resident_name "
            + "FROM appointments a JOIN appointment_slots s ON s.id = a.slot_id "
            + "JOIN residents r ON r.id = a.resident_id ";

    public AppointmentDAO(ConnectionProvider db) {
        super(db);
    }

    // ---------------- slots ----------------

    public List<AppointmentSlot> findSlots(LocalDate from, LocalDate to, boolean activeOnly) {
        StringBuilder sql = new StringBuilder(SLOT_SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (from != null) {
            sql.append("AND s.slot_date >= ? ");
            params.add(from);
        }
        if (to != null) {
            sql.append("AND s.slot_date <= ? ");
            params.add(to);
        }
        if (activeOnly) {
            sql.append("AND s.is_active = TRUE ");
        }
        sql.append("ORDER BY s.slot_date, s.start_time");
        return query(sql.toString(), AppointmentDAO::mapSlot, "Could not load the schedules", params.toArray());
    }

    public Optional<AppointmentSlot> findSlot(int id) {
        return query(SLOT_SELECT + "WHERE s.id = ?", AppointmentDAO::mapSlot, "Could not load the schedule", id)
                .stream().findFirst();
    }

    /** Locks the slot row and returns it with its current booking count (inside a transaction). */
    public AppointmentSlot lockSlot(Connection conn, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT s.*, 0 AS booked FROM appointment_slots s WHERE s.id = ? FOR UPDATE")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                AppointmentSlot slot = mapSlot(rs);
                int booked = countActiveBookings(conn, id, null);
                return new AppointmentSlot(slot.id(), slot.date(), slot.start(), slot.end(), slot.capacity(),
                        booked, slot.notes(), slot.active());
            }
        }
    }

    /** Pending/Approved bookings of a slot, optionally only those of one resident. */
    public int countActiveBookings(Connection conn, int slotId, Integer residentId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM appointments WHERE slot_id = ? AND status IN ('PENDING', 'APPROVED')"
                + (residentId == null ? "" : " AND resident_id = ?");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, slotId);
            if (residentId != null) {
                ps.setInt(2, residentId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public int insertSlot(Connection conn, LocalDate date, LocalTime start, LocalTime end, int capacity,
                          String notes, int createdBy) throws SQLException {
        return insertReturningId(conn, "INSERT INTO appointment_slots (slot_date, start_time, end_time, capacity, "
                + "notes, created_by, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)", date, start, end, capacity, notes,
                createdBy, now());
    }

    public void updateSlot(Connection conn, int id, int capacity, String notes, boolean active) throws SQLException {
        update(conn, "UPDATE appointment_slots SET capacity = ?, notes = ?, is_active = ? WHERE id = ?",
                capacity, notes, active, id);
    }

    // ---------------- appointments ----------------

    public List<Appointment> find(Integer residentId, AppointmentStatus status, String text,
                                  LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (residentId != null) {
            sql.append("AND a.resident_id = ? ");
            params.add(residentId);
        }
        if (status != null) {
            sql.append("AND a.status = ? ");
            params.add(status);
        }
        if (hasText(text)) {
            sql.append("AND (a.appointment_code LIKE ? OR a.purpose LIKE ? OR r.last_name LIKE ? "
                    + "OR r.first_name LIKE ? OR r.resident_code LIKE ?) ");
            for (int i = 0; i < 5; i++) {
                params.add(like(text));
            }
        }
        if (from != null) {
            sql.append("AND s.slot_date >= ? ");
            params.add(from);
        }
        if (to != null) {
            sql.append("AND s.slot_date <= ? ");
            params.add(to);
        }
        sql.append("ORDER BY s.slot_date DESC, s.start_time DESC, a.id DESC");
        return query(sql.toString(), AppointmentDAO::map, "Could not load appointments", params.toArray());
    }

    public Optional<Appointment> findById(int id) {
        return query(SELECT + "WHERE a.id = ?", AppointmentDAO::map, "Could not load the appointment", id)
                .stream().findFirst();
    }

    public int insert(Connection conn, int residentId, int slotId, String purpose, String notes) throws SQLException {
        int id = insertReturningId(conn, "INSERT INTO appointments (resident_id, slot_id, purpose, notes, created_at) "
                + "VALUES (?, ?, ?, ?, ?)", residentId, slotId, purpose, notes, now());
        assignCode(conn, "appointments", "appointment_code", "APT", id);
        return id;
    }

    public void updateStatus(int id, AppointmentStatus status, String remarks) {
        update("UPDATE appointments SET status = ?, admin_remarks = ? WHERE id = ?",
                "Could not update the appointment", status, remarks, id);
    }

    public void moveToSlot(Connection conn, int id, int slotId, String remarks) throws SQLException {
        update(conn, "UPDATE appointments SET slot_id = ?, admin_remarks = ? WHERE id = ?", slotId, remarks, id);
    }

    public int countUpcoming(Integer residentId) {
        return queryForInt("SELECT COUNT(*) FROM appointments a JOIN appointment_slots s ON s.id = a.slot_id "
                        + "WHERE a.status IN ('PENDING', 'APPROVED') AND TIMESTAMP(s.slot_date, s.start_time) >= ?"
                        + (residentId == null ? "" : " AND a.resident_id = " + residentId.intValue()),
                "Could not count appointments", now());
    }

    /** Counts pending bookings whose appointment start has not passed, independent of preview limits. */
    public int countUpcomingPending() {
        return queryForInt("SELECT COUNT(*) FROM appointments a JOIN appointment_slots s ON s.id = a.slot_id "
                + "WHERE a.status = 'PENDING' AND TIMESTAMP(s.slot_date, s.start_time) >= ?",
                "Could not count pending appointments", now());
    }

    /** Loads a bounded dashboard preview, chronologically from the next appointment onward. */
    public List<Appointment> findUpcoming(int limit) {
        return query(SELECT + "WHERE a.status IN ('PENDING','APPROVED') "
                        + "AND TIMESTAMP(s.slot_date,s.start_time) >= ? "
                        + "ORDER BY s.slot_date, s.start_time, a.id LIMIT ?",
                AppointmentDAO::map, "Could not load upcoming appointments", now(), Math.max(1, limit));
    }

    private static AppointmentSlot mapSlot(ResultSet rs) throws SQLException {
        return new AppointmentSlot(rs.getInt("id"), rs.getObject("slot_date", LocalDate.class),
                rs.getObject("start_time", LocalTime.class), rs.getObject("end_time", LocalTime.class),
                rs.getInt("capacity"), rs.getInt("booked"), rs.getString("notes"), rs.getBoolean("is_active"));
    }

    private static Appointment map(ResultSet rs) throws SQLException {
        return new Appointment(rs.getInt("id"), rs.getString("appointment_code"), rs.getInt("resident_id"),
                rs.getString("resident_code"), rs.getString("resident_name"), rs.getInt("slot_id"),
                rs.getObject("slot_date", LocalDate.class), rs.getObject("start_time", LocalTime.class),
                rs.getObject("end_time", LocalTime.class), rs.getString("purpose"), rs.getString("notes"),
                AppointmentStatus.valueOf(rs.getString("status")), rs.getString("admin_remarks"),
                rs.getObject("created_at", LocalDateTime.class), rs.getObject("updated_at", LocalDateTime.class));
    }
}
