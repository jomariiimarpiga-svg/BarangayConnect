package com.barangayconnect.model;

/** Event state set by the Admin. Residents see PUBLISHED and CANCELLED events (never drafts). */
public enum EventStatus {
    DRAFT, PUBLISHED, CANCELLED;

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
