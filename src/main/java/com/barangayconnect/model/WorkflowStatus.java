package com.barangayconnect.model;

import java.util.List;

/**
 * Common shape of every status in BarangayConnect (complaints, service requests,
 * appointments, emergency reports, lost and found, feedback).
 *
 * <p>Each status lists the statuses it may change to. Services refuse any other change,
 * so the same rule applies on the Admin and the Resident side, and the Admin's
 * "Update Status" dialog only offers allowed choices.</p>
 */
public interface WorkflowStatus {

    /** Enum constant name, as stored in the database. */
    String name();

    /** The statuses this one may change to (empty when final). */
    List<? extends WorkflowStatus> next();

    /** A final status can no longer change. */
    default boolean isFinal() {
        return next().isEmpty();
    }

    default boolean canChangeTo(WorkflowStatus other) {
        return other != null && next().contains(other);
    }

    /**
     * Turns ENUM_NAME into title case for display ("Under Review", "Ready for Release"):
     * short joining words after the first word stay lower case.
     */
    static String label(Enum<?> value) {
        String[] words = value.name().toLowerCase().split("_");
        StringBuilder label = new StringBuilder();
        for (String word : words) {
            if (label.length() > 0) {
                label.append(' ');
                if (java.util.Set.of("for", "of", "and", "to", "in", "on", "the", "a").contains(word)) {
                    label.append(word);
                    continue;
                }
            }
            label.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return label.toString();
    }
}
