package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.Resident;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reads and writes resident records in the {@code residents} table.
 */
public class ResidentDAO extends BaseDAO {

    private static final String SELECT_COLUMNS = "SELECT * FROM residents ";

    public ResidentDAO(ConnectionProvider db) {
        super(db);
    }

    /** Loads every resident (active and inactive) in the order they were created. */
    public List<Resident> findAll() {
        return query(SELECT_COLUMNS + "ORDER BY id", ResidentDAO::map, "Could not load residents");
    }

    public Optional<Resident> findById(int id) {
        return query(SELECT_COLUMNS + "WHERE id = ?", ResidentDAO::map,
                "Could not load the resident", id).stream().findFirst();
    }

    public Optional<Resident> findByCode(String residentCode) {
        return query(SELECT_COLUMNS + "WHERE resident_code = ?", ResidentDAO::map,
                "Could not load the resident", residentCode).stream().findFirst();
    }

    /** Finds the resident record that belongs to a login account. */
    public Optional<Resident> findByUserId(int userId) {
        return query(SELECT_COLUMNS + "WHERE user_id = ?", ResidentDAO::map,
                "Could not load the resident profile", userId).stream().findFirst();
    }

    /**
     * Partial-text search over code, names and address.
     *
     * @param text the text to look for (case-insensitive)
     * @return matching residents ordered by last name
     */
    public List<Resident> search(String text) {
        String like = "%" + text + "%";
        String sql = SELECT_COLUMNS
                + "WHERE resident_code LIKE ? OR first_name LIKE ? OR last_name LIKE ? "
                + "OR CONCAT(first_name, ' ', last_name) LIKE ? OR address LIKE ? "
                + "ORDER BY last_name, first_name";
        return query(sql, ResidentDAO::map, "Could not search residents", like, like, like, like, like);
    }

    /** Residents registered within an optional date range (used by the Resident List report). */
    public List<Resident> findCreatedBetween(LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(SELECT_COLUMNS).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (from != null) {
            sql.append("AND created_at >= ? ");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            // "< next day" includes the whole "to" day.
            sql.append("AND created_at < ? ");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append("ORDER BY last_name, first_name");
        return query(sql.toString(), ResidentDAO::map, "Could not load residents", params.toArray());
    }

    /**
     * Checks whether the same person (first name, last name and birth date) is already recorded.
     *
     * @param excludeId ID to ignore (the record being edited), or 0 for a new record
     */
    public boolean personExists(String firstName, String lastName, LocalDate birthDate, int excludeId) {
        String sql = "SELECT COUNT(*) FROM residents "
                + "WHERE first_name = ? AND last_name = ? AND birth_date = ? AND id <> ?";
        return queryForInt(sql, "Could not check for duplicates", firstName, lastName, birthDate, excludeId) > 0;
    }

    /** Name of the counter row in {@code id_sequences} that hands out resident numbers. */
    public static final String RESIDENT_SEQUENCE = "RESIDENT";

    /** Builds the public Resident ID from its number, for example 42 -> RES-042. */
    public static String formatResidentCode(int number) {
        return String.format("RES-%03d", number);
    }

    /**
     * Takes the next resident number from the {@code id_sequences} counter.
     *
     * <p>{@code SELECT ... FOR UPDATE} locks the counter row until the caller's
     * transaction ends, so two residents registering at the same moment can never
     * receive the same number: the second one waits for the first to commit and then
     * reads the new value. The counter only moves forward, so a number is never
     * reused, even after a resident record is deleted. If the transaction is rolled
     * back, the counter is rolled back too and the number was never assigned.</p>
     *
     * @param conn the transaction connection (not closed here)
     * @return the reserved number (1 .. capacity)
     * @throws ResidentCapacityException if every number up to the capacity is used
     */
    public int reserveResidentNumber(Connection conn) throws SQLException {
        int next;
        int max;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT next_value, max_value FROM id_sequences WHERE name = ? FOR UPDATE")) {
            ps.setString(1, RESIDENT_SEQUENCE);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("The id_sequences table has no RESIDENT row. "
                            + "Run database/migrations/002_registration_and_resident_ids.sql.");
                }
                next = rs.getInt("next_value");
                max = rs.getInt("max_value");
            }
        }
        if (next > max) {
            throw new ResidentCapacityException(max);
        }
        update(conn, "UPDATE id_sequences SET next_value = ? WHERE name = ?", next + 1, RESIDENT_SEQUENCE);
        return next;
    }

    /** Number of residents that can still be registered before the capacity is reached. */
    public int remainingResidentCapacity() {
        return queryForInt("SELECT GREATEST(max_value - next_value + 1, 0) FROM id_sequences WHERE name = ?",
                "Could not check the resident capacity", RESIDENT_SEQUENCE);
    }

    /**
     * Inserts a resident inside an open transaction and assigns its resident code.
     *
     * <p>The code (RES-001 .. RES-700) is reserved from the {@code id_sequences}
     * counter in the same transaction, so a resident can never be left without a
     * code and a failed insert never uses up a number.</p>
     *
     * @return the generated database ID
     */
    public int insert(Connection conn, Resident resident) throws SQLException {
        String code = formatResidentCode(reserveResidentNumber(conn));
        String sql = "INSERT INTO residents (resident_code, user_id, first_name, middle_name, last_name, birth_date, "
                + "gender, civil_status, address, contact_number, email, nationality, purok, profile_completed, "
                + "is_active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, code);
            if (resident.getUserId() == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setInt(2, resident.getUserId());
            }
            ps.setString(3, resident.getFirstName());
            ps.setString(4, resident.getMiddleName());
            ps.setString(5, resident.getLastName());
            ps.setObject(6, resident.getBirthDate());
            ps.setString(7, resident.getGender());
            ps.setString(8, resident.getCivilStatus() == null ? "Single" : resident.getCivilStatus());
            ps.setString(9, resident.getAddress());
            ps.setString(10, resident.getContactNumber());
            ps.setString(11, resident.getEmail());
            ps.setString(12, resident.getNationality());
            ps.setString(13, resident.getPurok());
            ps.setBoolean(14, resident.isProfileCompleted());
            ps.setBoolean(15, resident.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                resident.setId(keys.getInt(1));
            }
        }
        resident.setResidentCode(code);
        return resident.getId();
    }

    /** Thrown when all Resident IDs up to the capacity (700) have been assigned. */
    public static class ResidentCapacityException extends com.barangayconnect.exception.ValidationException {
        public ResidentCapacityException(int capacity) {
            super("Registration is closed: the barangay has reached its capacity of " + capacity
                    + " registered residents. Please contact the barangay office.");
        }
    }

    /** Updates the editable fields of a resident inside an open transaction. */
    public void update(Connection conn, Resident r) throws SQLException {
        String sql = "UPDATE residents SET first_name = ?, middle_name = ?, last_name = ?, birth_date = ?, "
                + "gender = ?, civil_status = ?, address = ?, contact_number = ?, email = ?, nationality = ?, "
                + "purok = ?, profile_completed = ? WHERE id = ?";
        update(conn, sql, r.getFirstName(), r.getMiddleName(), r.getLastName(), r.getBirthDate(),
                r.getGender(), r.getCivilStatus(), r.getAddress(), r.getContactNumber(), r.getEmail(),
                r.getNationality(), r.getPurok(), r.isProfileCompleted(), r.getId());
    }

    public void setActive(Connection conn, int residentId, boolean active) throws SQLException {
        update(conn, "UPDATE residents SET is_active = ? WHERE id = ?", active, residentId);
    }

    public void delete(Connection conn, int residentId) throws SQLException {
        update(conn, "DELETE FROM residents WHERE id = ?", residentId);
    }

    /** True if the resident has any complaint or service request (then it must not be deleted). */
    public boolean hasSubmissions(int residentId) {
        String sql = "SELECT (SELECT COUNT(*) FROM complaints WHERE resident_id = ?) "
                + "+ (SELECT COUNT(*) FROM service_requests WHERE resident_id = ?) "
                + "+ (SELECT COUNT(*) FROM appointments WHERE resident_id = ?) "
                + "+ (SELECT COUNT(*) FROM emergency_reports WHERE resident_id = ?) "
                + "+ (SELECT COUNT(*) FROM lost_found_reports WHERE resident_id = ?) "
                + "+ (SELECT COUNT(*) FROM feedback WHERE resident_id = ?)";
        return queryForInt(sql, "Could not check resident records",
                residentId, residentId, residentId, residentId, residentId, residentId) > 0;
    }

    public int countActive() {
        return queryForInt("SELECT COUNT(*) FROM residents WHERE is_active = TRUE", "Could not count residents");
    }

    private static Resident map(ResultSet rs) throws SQLException {
        Resident r = new Resident();
        r.setId(rs.getInt("id"));
        r.setResidentCode(rs.getString("resident_code"));
        int userId = rs.getInt("user_id");
        r.setUserId(rs.wasNull() ? null : userId);
        r.setFirstName(rs.getString("first_name"));
        r.setMiddleName(rs.getString("middle_name"));
        r.setLastName(rs.getString("last_name"));
        r.setBirthDate(rs.getObject("birth_date", LocalDate.class));
        r.setGender(rs.getString("gender"));
        r.setCivilStatus(rs.getString("civil_status"));
        r.setAddress(rs.getString("address"));
        r.setContactNumber(rs.getString("contact_number"));
        r.setEmail(rs.getString("email"));
        r.setNationality(rs.getString("nationality"));
        r.setPurok(rs.getString("purok"));
        int photo = rs.getInt("profile_photo_id");
        r.setProfilePhotoId(rs.wasNull() ? null : photo);
        r.setProfileCompleted(rs.getBoolean("profile_completed"));
        r.setActive(rs.getBoolean("is_active"));
        r.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        r.setUpdatedAt(rs.getObject("updated_at", LocalDateTime.class));
        return r;
    }
    /** Links a new profile picture (an attachment) to the resident; returns the previous one, if any. */
    public void updateProfilePhoto(Connection conn, int residentId, Integer attachmentId) throws SQLException {
        update(conn, "UPDATE residents SET profile_photo_id = ? WHERE id = ?", attachmentId, residentId);
    }

    /** The account id of a resident, or null for a walk-in resident without an account. */
    public Integer findUserId(int residentId) {
        List<Integer> ids = query("SELECT user_id FROM residents WHERE id = ? AND user_id IS NOT NULL",
                rs -> rs.getInt(1), "Could not load the resident", residentId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Counts registered residents (all records) and profiles that are still incomplete. */
    public int[] countRegisteredAndIncomplete() {
        List<int[]> rows = query("SELECT COUNT(*), COALESCE(SUM(profile_completed = FALSE), 0) FROM residents",
                rs -> new int[]{rs.getInt(1), rs.getInt(2)}, "Could not count residents");
        return rows.get(0);
    }
}
