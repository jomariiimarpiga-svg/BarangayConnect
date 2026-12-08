package com.barangayconnect.model;

/**
 * An account's Appearance setting, stored in {@code users.theme_preference}.
 * Each account (Admin or Resident) has its own value.
 */
public enum ThemePreference {
    /** Follow the operating system's light or dark setting (the default for new accounts). */
    SYSTEM("System default", "Follows your device's light or dark setting"),
    LIGHT("Light", "Bright surfaces for well-lit rooms"),
    DARK("Dark", "Dim surfaces that are easier on the eyes at night");

    private final String label;
    private final String description;

    ThemePreference(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    /** Reads a stored value; unknown or missing values mean {@link #SYSTEM}. */
    public static ThemePreference fromDatabase(String value) {
        if (value == null) {
            return SYSTEM;
        }
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return SYSTEM;
        }
    }

    @Override
    public String toString() {
        return label;
    }
}
