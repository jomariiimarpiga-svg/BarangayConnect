package com.barangayconnect.model;

import java.util.List;

/** Feedback handling: New -> In Review -> Resolved -> Closed. */
public enum FeedbackStatus implements WorkflowStatus {
    NEW, IN_REVIEW, RESOLVED, CLOSED;

    @Override
    public List<FeedbackStatus> next() {
        return switch (this) {
            case NEW -> List.of(IN_REVIEW, RESOLVED, CLOSED);
            case IN_REVIEW -> List.of(RESOLVED, CLOSED);
            case RESOLVED -> List.of(CLOSED);
            case CLOSED -> List.of();
        };
    }

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
