package com.barangayconnect.reporting;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A generated report: a title, a table (columns and rows) and summary lines.
 *
 * <p>The report is plain data, so it can be shown in a Swing table, printed,
 * or exported to CSV without the service layer knowing about Swing.</p>
 */
public class Report {

    /** The six reports available to the Admin. */
    public enum Type {
        RESIDENT_LIST("Resident List"),
        COMPLAINT_SUMMARY("Complaint Summary"),
        SERVICE_REQUEST_SUMMARY("Service Request Summary"),
        PENDING_REQUESTS("Pending Requests"),
        RESOLVED_COMPLAINTS("Resolved Complaints"),
        PRIORITY_COMPLAINT_SUMMARY("Priority Complaint Summary"),
        APPOINTMENTS("Appointments"),
        EMERGENCY_REPORTS("Emergency Reports"),
        EVENTS("Events and Activities"),
        LOST_AND_FOUND("Lost and Found"),
        FEEDBACK("Feedback and Suggestions");

        private final String title;

        Type(String title) {
            this.title = title;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    private final Type type;
    private final String period;
    private final LocalDateTime generatedAt;
    private final List<String> columns;
    private final List<Object[]> rows = new ArrayList<>();
    private final List<String> summaryLines = new ArrayList<>();

    /**
     * @param type    which report this is
     * @param period  description of the date filter, for example "2026-01-01 to 2026-03-31"
     * @param columns the column headers
     */
    public Report(Type type, String period, List<String> columns) {
        this.type = type;
        this.period = period;
        this.columns = List.copyOf(columns);
        this.generatedAt = LocalDateTime.now().withNano(0);
    }

    public void addRow(Object... values) {
        rows.add(values);
    }

    public void addSummary(String line) {
        summaryLines.add(line);
    }

    public Type getType() {
        return type;
    }

    public String getTitle() {
        return type.toString();
    }

    public String getPeriod() {
        return period;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public List<String> getColumns() {
        return columns;
    }

    public List<Object[]> getRows() {
        return Collections.unmodifiableList(rows);
    }

    public List<String> getSummaryLines() {
        return Collections.unmodifiableList(summaryLines);
    }

    /**
     * Writes the report as a CSV file that opens in Excel.
     *
     * @param file the destination file
     * @throws IOException if the file cannot be written
     */
    public void exportCsv(Path file) throws IOException {
        try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            out.write('﻿'); // byte-order mark so Excel reads UTF-8 names (such as ñ) correctly
            out.write(csvLine(List.of(getTitle())));
            out.write(csvLine(List.of("Period: " + period)));
            out.write(csvLine(List.of("Generated: " + generatedAt.toString().replace('T', ' '))));
            out.write("\r\n");
            out.write(csvLine(columns));
            for (Object[] row : rows) {
                List<String> cells = new ArrayList<>(row.length);
                for (Object cell : row) {
                    cells.add(cell == null ? "" : cell.toString());
                }
                out.write(csvLine(cells));
            }
            if (!summaryLines.isEmpty()) {
                out.write("\r\n");
                for (String line : summaryLines) {
                    out.write(csvLine(List.of(line)));
                }
            }
        }
    }

    /** Quotes a cell when it contains a comma, quote or line break (standard CSV rules). */
    private static String csvLine(List<String> cells) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            String cell = cells.get(i);
            if (cell.contains(",") || cell.contains("\"") || cell.contains("\n")) {
                cell = "\"" + cell.replace("\"", "\"\"") + "\"";
            }
            if (i > 0) {
                line.append(',');
            }
            line.append(cell);
        }
        return line.append("\r\n").toString();
    }

    /**
     * A copy with only the rows whose "Status" column equals {@code status} (case ignored).
     * Reports without a status column are returned unchanged.
     */
    public Report filterByStatus(String status) {
        int column = columns.indexOf("Status");
        if (column < 0) {
            return this;
        }
        Report filtered = new Report(type, period + ", status " + status, columns);
        for (Object[] row : rows) {
            if (row[column] != null && row[column].toString().equalsIgnoreCase(status)) {
                filtered.rows.add(row);
            }
        }
        filtered.summaryLines.add("Rows with status " + status + ": " + filtered.rows.size()
                + " (of " + rows.size() + ")");
        filtered.summaryLines.addAll(summaryLines);
        return filtered;
    }
}
