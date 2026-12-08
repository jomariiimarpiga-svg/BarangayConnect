package com.barangayconnect.model;

/**
 * The only two roles supported by BarangayConnect.
 */
public enum UserRole {
    ADMIN("Admin"),
    RESIDENT("Resident");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
