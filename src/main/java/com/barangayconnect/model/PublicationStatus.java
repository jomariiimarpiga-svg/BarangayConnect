package com.barangayconnect.model;

/** Announcement state. Residents only see PUBLISHED announcements whose publication date has arrived. */
public enum PublicationStatus {
    DRAFT, PUBLISHED, UNPUBLISHED, ARCHIVED;

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
