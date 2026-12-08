package com.barangayconnect.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** A date and time range the Admin opened for appointments; {@code booked} counts Pending and Approved bookings. */
public record AppointmentSlot(int id, LocalDate date, LocalTime start, LocalTime end, int capacity, int booked,
                              String notes, boolean active) {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a");

    public int available() {
        return Math.max(0, capacity - booked);
    }

    public boolean isPast() {
        return LocalDateTime.of(date, start).isBefore(LocalDateTime.now());
    }

    public String timeRange() {
        return start.format(TIME) + " - " + end.format(TIME);
    }

    @Override
    public String toString() {
        return date + "  " + timeRange() + "  (" + available() + " of " + capacity + " available)";
    }
}
