package com.barangayconnect.model;

import java.time.LocalDateTime;

/**
 * One row of a resident's combined activity history (the My Activities page, formerly "My Transactions"). Each row points to
 * exactly one record of one module, so nothing is listed twice.
 */
public record Transaction(Kind kind, int recordId, String code, String title, String status,
                          LocalDateTime submittedAt, LocalDateTime updatedAt) {

    public enum Kind {
        COMPLAINT("Complaint"), SERVICE_REQUEST("Service Request"), APPOINTMENT("Appointment"),
        EMERGENCY("Emergency Report"), LOST_FOUND("Lost and Found"), FEEDBACK("Feedback");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
