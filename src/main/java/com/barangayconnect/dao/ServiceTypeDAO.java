package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.ServiceType;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** The barangay service catalogue (table {@code service_types}). */
public class ServiceTypeDAO extends BaseDAO {

    public ServiceTypeDAO(ConnectionProvider db) {
        super(db);
    }

    public List<ServiceType> findAll(boolean activeOnly) {
        return query("SELECT * FROM service_types " + (activeOnly ? "WHERE is_active = TRUE " : "")
                + "ORDER BY name = 'Other Service', name", ServiceTypeDAO::map, "Could not load the services");
    }

    public Optional<ServiceType> findByName(String name) {
        return query("SELECT * FROM service_types WHERE name = ?", ServiceTypeDAO::map,
                "Could not load the service", name).stream().findFirst();
    }

    public Optional<ServiceType> findById(int id) {
        return query("SELECT * FROM service_types WHERE id = ?", ServiceTypeDAO::map,
                "Could not load the service", id).stream().findFirst();
    }

    public int insert(ServiceType t) {
        return db.inTransaction(conn -> insertReturningId(conn, "INSERT INTO service_types (name, description, "
                        + "requirements, fee, processing_days, is_active) VALUES (?, ?, ?, ?, ?, ?)",
                t.name(), t.description(), t.requirements(), t.fee(), t.processingDays(), t.active()));
    }

    public void update(ServiceType t) {
        update("UPDATE service_types SET name = ?, description = ?, requirements = ?, fee = ?, "
                        + "processing_days = ?, is_active = ? WHERE id = ?", "Could not save the service",
                t.name(), t.description(), t.requirements(), t.fee(), t.processingDays(), t.active(), t.id());
    }

    private static ServiceType map(ResultSet rs) throws SQLException {
        int days = rs.getInt("processing_days");
        Integer processingDays = rs.wasNull() ? null : days;
        BigDecimal fee = rs.getBigDecimal("fee");
        return new ServiceType(rs.getInt("id"), rs.getString("name"), rs.getString("description"),
                rs.getString("requirements"), fee, processingDays, rs.getBoolean("is_active"));
    }
}
