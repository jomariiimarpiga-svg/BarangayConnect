package com.barangayconnect.model;

import java.util.List;

/**
 * Complaint workflow: Pending -> Under Review -> In Progress -> Resolved,
 * or Rejected (with a recorded reason) from any open status.
 */
public enum ComplaintStatus implements WorkflowStatus {
    PENDING, UNDER_REVIEW, IN_PROGRESS, RESOLVED, REJECTED;

    @Override
    public List<ComplaintStatus> next() {
        return switch (this) {
            case PENDING -> List.of(UNDER_REVIEW, IN_PROGRESS, RESOLVED, REJECTED);
            case UNDER_REVIEW -> List.of(IN_PROGRESS, RESOLVED, REJECTED);
            case IN_PROGRESS -> List.of(RESOLVED, REJECTED);
            case RESOLVED, REJECTED -> List.of();
        };
    }

    public boolean canChangeTo(ComplaintStatus next) {
        return WorkflowStatus.super.canChangeTo(next);
    }

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
