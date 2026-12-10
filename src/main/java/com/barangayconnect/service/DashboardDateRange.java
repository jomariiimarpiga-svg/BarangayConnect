package com.barangayconnect.service;

import com.barangayconnect.exception.ValidationException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

/**
 * A validated, inclusive date window for Admin historical analytics.
 */
public record DashboardDateRange(Preset preset, LocalDate from, LocalDate to) {

    public enum Preset {
        TODAY("Today"),
        THIS_WEEK("This Week"),
        THIS_MONTH("This Month"),
        THIS_YEAR("This Year"),
        ALL_TIME("All Time"),
        CUSTOM("Custom Date Range");

        private final String label;

        Preset(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum Aggregation {
        DAILY, WEEKLY, MONTHLY
    }

    public DashboardDateRange {
        if (preset == null) {
            throw new ValidationException("Choose an analytics date range.");
        }
        if (preset == Preset.ALL_TIME) {
            from = null;
            to = null;
        } else if (from == null || to == null) {
            throw new ValidationException("Enter both the start and end dates.");
        }
        if (from != null && from.isAfter(to)) {
            throw new ValidationException("The start date must be on or before the end date.");
        }
    }

    /** Creates an unbounded range, aggregated by month. */
    public static DashboardDateRange allTime() {
        return new DashboardDateRange(Preset.ALL_TIME, null, null);
    }

    /** Resolves a preset to a validated inclusive date window. */
    public static DashboardDateRange resolve(Preset preset, LocalDate today,
                                             LocalDate customFrom, LocalDate customTo) {
        if (preset == null || today == null) {
            throw new ValidationException("Choose a valid analytics date range.");
        }
        return switch (preset) {
            case TODAY -> new DashboardDateRange(preset, today, today);
            case THIS_WEEK -> new DashboardDateRange(preset,
                    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), today);
            case THIS_MONTH -> new DashboardDateRange(preset, today.withDayOfMonth(1), today);
            case THIS_YEAR -> new DashboardDateRange(preset, today.withDayOfYear(1), today);
            case ALL_TIME -> allTime();
            case CUSTOM -> new DashboardDateRange(preset, customFrom, customTo);
        };
    }

    /** Chooses daily, weekly, or monthly buckets based on the range's length. */
    public Aggregation aggregation() {
        if (from == null) {
            return Aggregation.MONTHLY;
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days <= 31) {
            return Aggregation.DAILY;
        }
        return days <= 180 ? Aggregation.WEEKLY : Aggregation.MONTHLY;
    }

    /** User-facing name of the preset or custom date window. */
    public String label() {
        return switch (preset) {
            case TODAY -> "Today";
            case THIS_WEEK -> "This Week";
            case THIS_MONTH -> "This Month";
            case THIS_YEAR -> "This Year";
            case ALL_TIME -> "All Time";
            case CUSTOM -> from + " – " + to;
        };
    }
}
