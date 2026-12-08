package com.barangayconnect.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A lost or found item report. */
public record LostFoundReport(int id, String code, int residentId, String residentCode, String residentName,
                              Type type, String itemName, String itemCategory, String description,
                              LocalDate eventDate, String location, String contactInfo, LostFoundStatus status,
                              String adminNotes, LocalDateTime submittedAt, LocalDateTime updatedAt) {

    public enum Type {
        LOST, FOUND;

        @Override
        public String toString() {
            return this == LOST ? "Lost item" : "Found item";
        }
    }

    public boolean isUnresolved() {
        return status == LostFoundStatus.OPEN || status == LostFoundStatus.UNDER_REVIEW;
    }
}
