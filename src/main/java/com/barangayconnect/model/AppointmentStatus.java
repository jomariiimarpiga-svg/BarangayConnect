package com.barangayconnect.model;

import java.util.List;

/** Appointment workflow: Pending -> Approved -> Completed or No Show; Pending can be Rejected; Pending or Approved can be Cancelled (by the resident or the Admin). */
public enum AppointmentStatus implements WorkflowStatus {
    PENDING, APPROVED, REJECTED, CANCELLED, COMPLETED, NO_SHOW;

    @Override
    public List<AppointmentStatus> next() {
        return switch (this) {
            case PENDING -> List.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED -> List.of(COMPLETED, NO_SHOW, CANCELLED);
            case REJECTED, CANCELLED, COMPLETED, NO_SHOW -> List.of();
        };
    }

    @Override
    public String toString() {
        return WorkflowStatus.label(this);
    }
}
