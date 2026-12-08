package com.barangayconnect.ui;

import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.ThemePreference;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.ThemeManager;
import com.barangayconnect.ui.components.UiFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The dual-theme design system: the official palette values in Light and Dark Mode, live
 * switching of tokens and derived colors, text contrast in both themes, and how the
 * Appearance setting (Light, Dark, System default) is resolved. No window is opened.
 */
class ThemeSystemTest {

    @AfterEach
    void backToLight() throws Exception {
        SwingUtilities.invokeAndWait(() -> Theme.setDark(false));
    }

    private static String hex(Color c) {
        return String.format("#%06X", c.getRGB() & 0xFFFFFF);
    }

    private static void dark(boolean value) throws Exception {
        SwingUtilities.invokeAndWait(() -> Theme.setDark(value));
    }

    @Test
    void lightModeUsesTheOfficialPalette() throws Exception {
        dark(false);
        Map<String, Color> expected = Map.ofEntries(
                Map.entry("#173B63", Theme.NAVY),
                Map.entry("#287D70", Theme.TEAL),
                Map.entry("#2563EB", Theme.PRIMARY),
                Map.entry("#F4F6F9", Theme.BACKGROUND),
                Map.entry("#FFFFFF", Theme.SURFACE),
                Map.entry("#1E293B", Theme.TEXT),
                Map.entry("#64748B", Theme.TEXT_SECONDARY),
                Map.entry("#E2E8F0", Theme.BORDER),
                Map.entry("#16A36A", Theme.SUCCESS),
                Map.entry("#D99028", Theme.WARNING),
                Map.entry("#DC4C4C", Theme.DANGER),
                Map.entry("#3B82F6", Theme.INFO));
        expected.forEach((hex, token) -> assertEquals(hex, hex(token)));
        assertEquals("#173B63", hex(Theme.SIDEBAR), "Light Mode sidebar is Navy Blue");
    }

    @Test
    void darkModeUsesTheOfficialDarkPalette() throws Exception {
        dark(true);
        assertEquals("#0F172A", hex(Theme.BACKGROUND));
        assertEquals("#111C30", hex(Theme.SIDEBAR));
        assertEquals("#1E293B", hex(Theme.SURFACE));
        assertEquals("#3B82F6", hex(Theme.PRIMARY));
        assertEquals("#45B5A0", hex(Theme.TEAL));
        assertEquals("#F1F5F9", hex(Theme.TEXT));
        assertEquals("#94A3B8", hex(Theme.TEXT_SECONDARY));
        assertEquals("#334155", hex(Theme.BORDER));
        assertEquals("#173B63", hex(Theme.NAVY), "the brand Navy Blue is the same in both themes");
    }

    @Test
    void tokensAndDerivedColorsSwitchLiveWithoutRebuildingScreens() throws Exception {
        Color surface = Theme.SURFACE;
        Color tint = Theme.tint(Theme.PRIMARY, 0.12);
        Color shadow = Theme.alpha(Theme.TEXT, 80);
        Color ink = Theme.ink(Theme.SUCCESS, 0.3);
        dark(false);
        int lightSurface = surface.getRGB();
        int lightTint = tint.getRGB();
        int lightAlpha = shadow.getRGB();
        int lightInk = ink.getRGB();
        dark(true);
        assertNotEquals(lightSurface, surface.getRGB(), "the same token object takes the dark value");
        assertNotEquals(lightTint, tint.getRGB(), "tints follow the theme");
        assertNotEquals(lightAlpha, shadow.getRGB(), "transparent variants follow the theme");
        assertEquals(80, shadow.getAlpha());
        assertNotEquals(lightInk, ink.getRGB(), "text inks follow the theme");
        assertTrue(luminance(ink) > luminance(Theme.SUCCESS), "Dark Mode inks are lighter than the color");
        dark(false);
        assertEquals(lightSurface, surface.getRGB(), "switching back restores the light values");
        assertEquals(lightTint, tint.getRGB());
    }

    @Test
    void uiDefaultsFollowTheThemeToo() throws Exception {
        SwingUtilities.invokeAndWait(Theme::install);
        dark(false);
        int light = UIManager.getColor("Panel.background").getRGB();
        dark(true);
        assertEquals("#0F172A", hex(UIManager.getColor("Panel.background")));
        assertNotEquals(light, UIManager.getColor("Panel.background").getRGB());
        assertEquals("#1E293B", hex(UIManager.getColor("TextField.background")));
        assertEquals("#F1F5F9", hex(UIManager.getColor("Label.foreground")));
    }

    // ------------------------------------------------------------------ contrast (WCAG 2.1)

    private static double channel(int c) {
        double v = c / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static double luminance(Color c) {
        return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
    }

    private static double contrast(Color a, Color b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    @Test
    void textIsReadableInBothThemes() throws Exception {
        for (boolean isDark : new boolean[]{false, true}) {
            dark(isDark);
            String mode = isDark ? "Dark" : "Light";
            assertTrue(contrast(Theme.TEXT, Theme.SURFACE) >= 7, mode + ": body text on cards");
            assertTrue(contrast(Theme.TEXT, Theme.BACKGROUND) >= 7, mode + ": body text on the page");
            assertTrue(contrast(Theme.TEXT_SECONDARY, Theme.SURFACE) >= 4.5, mode + ": secondary text");
            assertTrue(contrast(Theme.SIDEBAR_TEXT, Theme.SIDEBAR) >= 4.5, mode + ": sidebar text");
            assertTrue(contrast(Theme.TOOLTIP_TEXT, Theme.TOOLTIP_BACKGROUND) >= 7, mode + ": tooltips");
            assertTrue(contrast(Theme.PRIMARY, Theme.SURFACE) >= 3, mode + ": links and focus rings");
            for (Color fill : new Color[]{Theme.DANGER_FILL, Theme.SUCCESS_FILL, Theme.TEAL_FILL}) {
                assertTrue(contrast(Theme.ON_PRIMARY, fill) >= 4.5,
                        mode + ": white text on solid button " + hex(fill) + " = " + contrast(Theme.ON_PRIMARY, fill));
            }
            // Royal Blue buttons: #2563EB (Light) meets 4.5:1; the specified Dark Mode #3B82F6 meets 3:1
            // for the bold button labels.
            assertTrue(contrast(Theme.ON_PRIMARY, Theme.PRIMARY) >= (isDark ? 3 : 4.5), mode + ": primary button");
        }
    }

    @Test
    void statusBadgesAreReadableInBothThemes() throws Exception {
        List<String> statuses = new ArrayList<>();
        for (ComplaintStatus s : ComplaintStatus.values()) {
            statuses.add(s.toString());
        }
        for (RequestStatus s : RequestStatus.values()) {
            statuses.add(s.toString());
        }
        for (PriorityLevel p : PriorityLevel.values()) {
            statuses.add(p.toString());
        }
        for (boolean isDark : new boolean[]{false, true}) {
            dark(isDark);
            for (String status : statuses) {
                Color color = UiFactory.badgeColor(status);
                double ratio = contrast(UiFactory.badgeText(color), Theme.tint(color, 0.12));
                assertTrue(ratio >= 4.5, (isDark ? "Dark" : "Light") + " badge '" + status + "' contrast " + ratio);
            }
        }
    }

    // ------------------------------------------------------------------ Appearance setting

    @Test
    void storedValuesAreReadSafely() {
        assertEquals(ThemePreference.SYSTEM, ThemePreference.fromDatabase(null));
        assertEquals(ThemePreference.SYSTEM, ThemePreference.fromDatabase("something else"));
        assertEquals(ThemePreference.DARK, ThemePreference.fromDatabase("dark"));
        assertEquals(ThemePreference.LIGHT, ThemePreference.fromDatabase(" LIGHT "));
        assertEquals("System default", ThemePreference.SYSTEM.toString());
    }

    @Test
    void preferenceDecidesThePaletteAndSystemDefaultFollowsTheDevice() throws Exception {
        String key = com.barangayconnect.ui.components.SystemThemeDetector.OVERRIDE_PROPERTY;
        String old = System.getProperty(key);
        try {
            SwingUtilities.invokeAndWait(() -> ThemeManager.apply(ThemePreference.DARK));
            assertTrue(Theme.isDark());
            assertSame(ThemePreference.DARK, ThemeManager.getPreference());
            SwingUtilities.invokeAndWait(() -> ThemeManager.apply(ThemePreference.LIGHT));
            assertFalse(Theme.isDark());

            System.setProperty(key, "dark");
            SwingUtilities.invokeAndWait(() -> ThemeManager.apply(ThemePreference.SYSTEM));
            assertTrue(Theme.isDark(), "System default follows a dark device");
            System.setProperty(key, "light");
            SwingUtilities.invokeAndWait(() -> ThemeManager.apply(ThemePreference.SYSTEM));
            assertFalse(Theme.isDark(), "System default follows a light device");

            List<ThemePreference> seen = new ArrayList<>();
            java.util.function.Consumer<ThemePreference> listener = seen::add;
            ThemeManager.addListener(listener);
            SwingUtilities.invokeAndWait(() -> ThemeManager.apply(ThemePreference.DARK));
            ThemeManager.removeListener(listener);
            assertEquals(List.of(ThemePreference.DARK), seen, "listeners hear about the change");
        } finally {
            if (old == null) {
                System.clearProperty(key);
            } else {
                System.setProperty(key, old);
            }
            SwingUtilities.invokeAndWait(() -> ThemeManager.apply(ThemePreference.LIGHT));
        }
    }

    @Test
    void pluralWordingFollowsTheCount() {
        assertEquals("1 complaint waiting", UiFactory.plural(1, "1 complaint(s) waiting"));
        assertEquals("3 complaints waiting", UiFactory.plural(3, "3 complaint(s) waiting"));
        assertEquals("0 records", UiFactory.plural(0, "0 record(s)"));
        assertEquals("Ready for Release", RequestStatus.READY_FOR_RELEASE.toString());
        assertEquals("Under Review", RequestStatus.UNDER_REVIEW.toString());
    }
}
