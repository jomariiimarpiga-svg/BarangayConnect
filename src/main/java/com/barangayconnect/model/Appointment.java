package com.barangayconnect.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** A resident's booking of an appointment slot. */
public record Appointment(int id, String code, int residentId, String residentCode, String residentName,
                          int slotId, LocalDate date, LocalTime start, LocalTime end, String purpose, String notes,
                          AppointmentStatus status, String adminRemarks, LocalDateTime createdAt,
                          LocalDateTime updatedAt) {

    public boolean isUpcoming() {
        return (status == AppointmentStatus.PENDING || status == AppointmentStatus.APPROVED)
                && !LocalDateTime.of(date, start).isBefore(LocalDateTime.now());
    }
}
