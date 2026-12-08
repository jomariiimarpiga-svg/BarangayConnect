package com.barangayconnect.model;

import java.util.List;

/** Lost and Found workflow: Open -> Under Review -> Claimed / Returned / Closed, then Archived. */
public enum LostFoundStatus implements WorkflowStatus {
    OPEN, UNDER_REVIEW, CLAIMED, RETURNED, CLOSED, ARCHIVED;

    @Override
    public List<LostFoundStatus> next() {
        return switch (this) {
            case OPEN -> List.of(UNDER_REVIEW, CLAIMED, RETURNED, CLOSED);
            case UNDER_REVIEW -> List.of(CLAIMED, RETURNED, CLOSED);
            case CLAIMED, RETURNED, CLOSED -> List.of(ARCHIVED);
            case ARCHIVED -> List.of();
        };
    }

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
