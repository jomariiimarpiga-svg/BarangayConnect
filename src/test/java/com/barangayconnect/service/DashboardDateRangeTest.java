package com.barangayconnect.service;

import com.barangayconnect.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DashboardDateRangeTest {

    @Test
    void resolvesCalendarPresetsToInclusiveDates() {
        LocalDate today = LocalDate.of(2026, 12, 10);

        DashboardDateRange week = DashboardDateRange.resolve(
                DashboardDateRange.Preset.THIS_WEEK, today, null, null);
        assertEquals(LocalDate.of(2026, 12, 7), week.from());
        assertEquals(today, week.to());

        DashboardDateRange month = DashboardDateRange.resolve(
                DashboardDateRange.Preset.THIS_MONTH, today, null, null);
        assertEquals(LocalDate.of(2026, 12, 1), month.from());
        assertEquals(today, month.to());

        DashboardDateRange year = DashboardDateRange.resolve(
                DashboardDateRange.Preset.THIS_YEAR, today, null, null);
        assertEquals(LocalDate.of(2026, 1, 1), year.from());
        assertEquals(today, year.to());
    }

    @Test
    void selectsAggregationByInclusiveWindowLength() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        assertEquals(DashboardDateRange.Aggregation.DAILY,
                new DashboardDateRange(DashboardDateRange.Preset.CUSTOM, start, start.plusDays(30))
                        .aggregation());
        assertEquals(DashboardDateRange.Aggregation.WEEKLY,
                new DashboardDateRange(DashboardDateRange.Preset.CUSTOM, start, start.plusDays(31))
                        .aggregation());
        assertEquals(DashboardDateRange.Aggregation.MONTHLY,
                new DashboardDateRange(DashboardDateRange.Preset.CUSTOM, start, start.plusDays(180))
                        .aggregation());
        assertEquals(DashboardDateRange.Aggregation.MONTHLY, DashboardDateRange.allTime().aggregation());
        assertNull(DashboardDateRange.allTime().from());
        assertNull(DashboardDateRange.allTime().to());
    }

    @Test
    void rejectsMissingAndReversedCustomRanges() {
        assertThrows(ValidationException.class,
                () -> DashboardDateRange.resolve(DashboardDateRange.Preset.CUSTOM,
                        LocalDate.now(), null, LocalDate.now()));
        assertThrows(ValidationException.class,
                () -> DashboardDateRange.resolve(DashboardDateRange.Preset.CUSTOM,
                        LocalDate.now(), LocalDate.now(), LocalDate.now().minusDays(1)));
    }
}
