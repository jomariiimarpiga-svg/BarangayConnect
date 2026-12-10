package com.barangayconnect.dao;

import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.RequestStatus;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregate queries used by the Admin dashboard. These queries return counts only and never
 * expose complaint details or individual resident identities.
 */
public final class DashboardAnalyticsDAO extends BaseDAO {

    public enum Bucket {
        DAY, WEEK, MONTH
    }

    public DashboardAnalyticsDAO(ConnectionProvider db) {
        super(db);
    }

    /** Counts complaints by current workflow status among records submitted in the date range. */
    public Map<ComplaintStatus, Integer> complaintStatusCounts(LocalDate from, LocalDate to) {
        Map<ComplaintStatus, Integer> counts = new EnumMap<>(ComplaintStatus.class);
        for (ComplaintStatus status : ComplaintStatus.values()) {
            counts.put(status, 0);
        }
        query(statusQuery("complaints", "submitted_at", from, to),
                rs -> Map.entry(ComplaintStatus.valueOf(rs.getString(1)), rs.getInt(2)),
                "Could not load complaint analytics", dateParameters(from, to))
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return counts;
    }

    /** Counts service requests by current workflow status among records submitted in the date range. */
    public Map<RequestStatus, Integer> requestStatusCounts(LocalDate from, LocalDate to) {
        Map<RequestStatus, Integer> counts = new EnumMap<>(RequestStatus.class);
        for (RequestStatus status : RequestStatus.values()) {
            counts.put(status, 0);
        }
        query(statusQuery("service_requests", "submitted_at", from, to),
                rs -> Map.entry(RequestStatus.valueOf(rs.getString(1)), rs.getInt(2)),
                "Could not load service request analytics", dateParameters(from, to))
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return counts;
    }

    /** Counts complaints per day, Monday-based week, or month in the selected date range. */
    public Map<LocalDate, Integer> complaintActivity(LocalDate from, LocalDate to, Bucket bucket) {
        return activity("complaints", "submitted_at", from, to, bucket,
                "Could not load complaint activity");
    }

    /** Counts service requests per day, Monday-based week, or month in the selected date range. */
    public Map<LocalDate, Integer> requestActivity(LocalDate from, LocalDate to, Bucket bucket) {
        return activity("service_requests", "submitted_at", from, to, bucket,
                "Could not load service request activity");
    }

    /**
     * Purok for submissions is the submitting resident's registered Purok, not the complaint's
     * incident location. The chart labels this relationship explicitly.
     */
    /** Counts complaints by each submitting resident's current registered Purok. */
    public Map<String, Integer> complaintCountsByResidentPurok(LocalDate from, LocalDate to) {
        return purokCounts("complaints", "c.submitted_at", from, to,
                "Could not load complaint Purok analytics");
    }

    /** Counts service requests by each submitting resident's current registered Purok. */
    public Map<String, Integer> requestCountsByResidentPurok(LocalDate from, LocalDate to) {
        return purokCounts("service_requests", "s.submitted_at", from, to,
                "Could not load service request Purok analytics");
    }

    /** Counts all resident records by their current registered Purok. */
    public Map<String, Integer> currentResidentCountsByPurok() {
        Map<String, Integer> counts = initialPuroks();
        query("SELECT COALESCE(NULLIF(purok,''),'Unspecified') AS purok, COUNT(*) AS total "
                        + "FROM residents GROUP BY COALESCE(NULLIF(purok,''),'Unspecified')",
                rs -> Map.entry(rs.getString("purok"), rs.getInt("total")),
                "Could not load resident Purok analytics")
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return counts;
    }

    private Map<LocalDate, Integer> activity(String table, String dateColumn, LocalDate from, LocalDate to,
                                             Bucket bucket, String error) {
        String date = bucketExpression(dateColumn, bucket);
        String sql = "SELECT " + date + " AS period, COUNT(*) AS total FROM " + table + " WHERE 1=1"
                + dateFilter(dateColumn, from, to) + " GROUP BY period ORDER BY period";
        Map<LocalDate, Integer> result = new LinkedHashMap<>();
        query(sql, rs -> Map.entry(rs.getDate("period").toLocalDate(), rs.getInt("total")),
                error, dateParameters(from, to)).forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    private Map<String, Integer> purokCounts(String table, String dateColumn, LocalDate from, LocalDate to,
                                               String error) {
        String residentAlias = table.equals("complaints") ? "c" : "s";
        String expression = "COALESCE(NULLIF(r.purok,''),'Unspecified')";
        String sql = "SELECT " + expression + " AS purok, COUNT(*) AS total FROM " + table + " " + residentAlias
                + " JOIN residents r ON r.id=" + residentAlias + ".resident_id WHERE 1=1"
                + dateFilter(dateColumn, from, to) + " GROUP BY " + expression + " ORDER BY " + expression;
        Map<String, Integer> result = initialPuroks();
        query(sql, rs -> Map.entry(rs.getString("purok"), rs.getInt("total")),
                error, dateParameters(from, to)).forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    private static String statusQuery(String table, String dateColumn, LocalDate from, LocalDate to) {
        return "SELECT status, COUNT(*) FROM " + table + " WHERE 1=1" + dateFilter(dateColumn, from, to)
                + " GROUP BY status";
    }

    private static String bucketExpression(String column, Bucket bucket) {
        return switch (bucket) {
            case DAY -> "DATE(" + column + ")";
            case WEEK -> "DATE_SUB(DATE(" + column + "), INTERVAL WEEKDAY(" + column + ") DAY)";
            case MONTH -> "DATE_SUB(DATE(" + column + "), INTERVAL DAYOFMONTH(" + column + ")-1 DAY)";
        };
    }

    private static String dateFilter(String column, LocalDate from, LocalDate to) {
        return (from == null ? "" : " AND " + column + " >= ?")
                + (to == null ? "" : " AND " + column + " < ?");
    }

    private static Object[] dateParameters(LocalDate from, LocalDate to) {
        List<Object> values = new ArrayList<>(2);
        if (from != null) {
            values.add(from.atStartOfDay());
        }
        if (to != null) {
            values.add(to.plusDays(1).atStartOfDay());
        }
        return values.toArray();
    }

    private static Map<String, Integer> initialPuroks() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (int i = 1; i <= 7; i++) {
            counts.put("Purok " + i, 0);
        }
        counts.put("Unspecified", 0);
        return counts;
    }
}
