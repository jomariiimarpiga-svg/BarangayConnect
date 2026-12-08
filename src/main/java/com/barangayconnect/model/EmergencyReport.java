package com.barangayconnect.model;

import java.time.LocalDateTime;

/** An urgent incident reported by a resident. */
public record EmergencyReport(int id, String code, int residentId, String residentCode, String residentName,
                              String category, String description, String location, LocalDateTime incidentAt,
                              String contactNumber, EmergencyStatus status, String responseNotes,
                              String resolutionDetails, LocalDateTime submittedAt, LocalDateTime closedAt,
                              LocalDateTime updatedAt) {

    /** New, Acknowledged and Responding reports still need action. */
    public boolean isActive() {
        return status == EmergencyStatus.NEW || status == EmergencyStatus.ACKNOWLEDGED
                || status == EmergencyStatus.RESPONDING;
    }
}
