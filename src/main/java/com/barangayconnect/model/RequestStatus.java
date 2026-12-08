package com.barangayconnect.model;

import java.util.List;

/**
 * Service request workflow:
 * Pending (waiting in the FIFO intake queue) -> Under Review (accepted from the queue)
 * -> Approved -> Processing -> Ready for Release -> Completed.
 * A request can be Rejected (with a reason) until it is ready for release.
 */
public enum RequestStatus implements WorkflowStatus {
    PENDING, UNDER_REVIEW, APPROVED, PROCESSING, READY_FOR_RELEASE, COMPLETED, REJECTED;

    @Override
    public List<RequestStatus> next() {
        return switch (this) {
            case PENDING -> List.of(UNDER_REVIEW, REJECTED);
            case UNDER_REVIEW -> List.of(APPROVED, REJECTED);
            case APPROVED -> List.of(PROCESSING, REJECTED);
            case PROCESSING -> List.of(READY_FOR_RELEASE, REJECTED);
            case READY_FOR_RELEASE -> List.of(COMPLETED);
            case COMPLETED, REJECTED -> List.of();
        };
    }

    public boolean canChangeTo(RequestStatus next) {
        return WorkflowStatus.super.canChangeTo(next);
    }

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
