package com.barangayconnect.ui.components;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reads whether the operating system uses a dark appearance, for the "System default" theme.
 *
 * <p>Java has no standard API for this, so the setting is read the way each system stores it:</p>
 * <ul>
 *   <li><b>Windows 10/11</b>: registry value {@code AppsUseLightTheme} (0 = dark) under
 *   {@code HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize};</li>
 *   <li><b>macOS</b>: {@code defaults read -g AppleInterfaceStyle} prints "Dark" in Dark Mode;</li>
 *   <li><b>Linux (GNOME and compatible)</b>: {@code gsettings} color-scheme {@code prefer-dark}
 *   or a GTK theme whose name contains "dark".</li>
 * </ul>
 * <p>Each query has a short time limit. If the setting cannot be read (older Windows, another
 * desktop, a locked-down computer), Light is assumed.</p>
 */
public final class SystemThemeDetector {

    private static final Logger LOGGER = Logger.getLogger(SystemThemeDetector.class.getName());
    /** Overrides detection, for testing: -Dbarangayconnect.systemTheme=dark|light. */
    public static final String OVERRIDE_PROPERTY = "barangayconnect.systemTheme";

    private SystemThemeDetector() {
    }

    /** {@code true} if the operating system currently uses a dark appearance. */
    public static boolean isSystemDark() {
        String forced = System.getProperty(OVERRIDE_PROPERTY);
        if (forced != null && !forced.isBlank()) {
            return forced.trim().equalsIgnoreCase("dark");
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                String out = run(List.of("reg", "query",
                        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                        "/v", "AppsUseLightTheme"));
                // "AppsUseLightTheme    REG_DWORD    0x0" means dark.
                return out != null && out.replaceAll("\\s+", " ").contains("AppsUseLightTheme REG_DWORD 0x0");
            }
            if (os.contains("mac")) {
                String out = run(List.of("defaults", "read", "-g", "AppleInterfaceStyle"));
                return out != null && out.trim().equalsIgnoreCase("dark");
            }
            String scheme = run(List.of("gsettings", "get", "org.gnome.desktop.interface", "color-scheme"));
            if (scheme != null && scheme.contains("dark")) {
                return true;
            }
            String gtk = run(List.of("gsettings", "get", "org.gnome.desktop.interface", "gtk-theme"));
            return gtk != null && gtk.toLowerCase(Locale.ROOT).contains("dark");
        } catch (RuntimeException e) {
            LOGGER.log(Level.FINE, "Could not read the system appearance", e);
            return false;
        }
    }

    /** Runs a command with a 2-second limit; returns its output, or null if it failed. */
    private static String run(List<String> command) {
        Process process = null;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                if (!process.waitFor(2, TimeUnit.SECONDS)) {
                    return null;
                }
                String line;
                while ((line = reader.readLine()) != null) {
                    out.append(line).append('\n');
                }
            }
            return process.exitValue() == 0 ? out.toString() : null;
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }
}
