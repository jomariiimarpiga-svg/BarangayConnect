package com.barangayconnect.model;

import java.time.LocalDateTime;

/** An official barangay announcement. */
public record Announcement(int id, String title, String category, String body, boolean important,
                           PublicationStatus status, LocalDateTime publishAt, String createdBy,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {

    /** Visible to residents: published and its publication date has arrived. */
    public boolean isVisibleToResidents() {
        return status == PublicationStatus.PUBLISHED && publishAt != null
                && !publishAt.isAfter(LocalDateTime.now());
    }
}
