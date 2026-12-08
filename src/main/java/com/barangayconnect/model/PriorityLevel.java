package com.barangayconnect.model;

/**
 * Complaint priority levels.
 *
 * <p>{@code rank} is used by the complaint priority queue (binary heap):
 * a smaller rank means the complaint must be handled first.</p>
 */
public enum PriorityLevel {
    URGENT("Urgent", 0),
    HIGH("High", 1),
    NORMAL("Normal", 2),
    LOW("Low", 3);

    private final String label;
    private final int rank;

    PriorityLevel(String label, int rank) {
        this.label = label;
        this.rank = rank;
    }

    public int getRank() {
        return rank;
    }

    @Override
    public String toString() {
        return label;
    }
}
