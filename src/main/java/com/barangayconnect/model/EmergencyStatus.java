package com.barangayconnect.model;

import java.util.List;

/** Emergency report workflow: New -> Acknowledged -> Responding -> Resolved -> Closed. */
public enum EmergencyStatus implements WorkflowStatus {
    NEW, ACKNOWLEDGED, RESPONDING, RESOLVED, CLOSED;

    @Override
    public List<EmergencyStatus> next() {
        return switch (this) {
            case NEW -> List.of(ACKNOWLEDGED, RESPONDING, CLOSED);
            case ACKNOWLEDGED -> List.of(RESPONDING, RESOLVED, CLOSED);
            case RESPONDING -> List.of(RESOLVED);
            case RESOLVED -> List.of(CLOSED);
            case CLOSED -> List.of();
        };
    }

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
