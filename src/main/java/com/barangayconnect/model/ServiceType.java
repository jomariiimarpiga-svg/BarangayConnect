package com.barangayconnect.model;

import java.math.BigDecimal;

/** A barangay service that residents can request (managed by the Admin). Fee and days may be unset. */
public record ServiceType(int id, String name, String description, String requirements, BigDecimal fee,
                          Integer processingDays, boolean active) {

    public String feeText() {
        return fee == null ? "To be set by the barangay office" : (fee.signum() == 0 ? "Free" : "PHP " + fee);
    }

    public String processingText() {
        return processingDays == null ? "To be set by the barangay office"
                : processingDays + (processingDays == 1 ? " working day" : " working days");
    }

    @Override
    public String toString() {
        return name;
    }
}
