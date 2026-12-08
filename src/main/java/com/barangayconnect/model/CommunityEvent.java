package com.barangayconnect.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** A community event, meeting or program. (Named CommunityEvent to avoid confusion with Swing events.) */
public record CommunityEvent(int id, String title, String description, LocalDate date, LocalTime start,
                             LocalTime end, String location, EventStatus status, String createdBy,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {

    /** What residents see: Cancelled, Upcoming, Today or Past. */
    public String timing() {
        if (status == EventStatus.CANCELLED) {
            return "Cancelled";
        }
        LocalDate today = LocalDate.now();
        return date.isAfter(today) ? "Upcoming" : date.isEqual(today) ? "Today" : "Past";
    }

    public boolean isUpcoming() {
        return status == EventStatus.PUBLISHED && !date.isBefore(LocalDate.now());
    }
}
