package com.barangayconnect.model;

import java.time.LocalDateTime;

/**
 * Feedback, a suggestion, a service experience or a general concern.
 * {@code internalNotes} is for the Admin only; the service blanks it for residents.
 */
public record Feedback(int id, String code, int residentId, String residentCode, String residentName, Type type,
                       String category, String subject, String message, Integer rating, FeedbackStatus status,
                       String internalNotes, LocalDateTime submittedAt, LocalDateTime updatedAt) {

    public enum Type {
        FEEDBACK, SUGGESTION, SERVICE_EXPERIENCE, GENERAL_CONCERN;

        @Override
        public String toString() {
            return WorkflowStatus.label(this);
        }
    }

    /** A copy without the Admin's internal notes (what a resident may see). */
    public Feedback withoutInternalNotes() {
        return new Feedback(id, code, residentId, residentCode, residentName, type, category, subject, message,
                rating, status, null, submittedAt, updatedAt);
    }
}
