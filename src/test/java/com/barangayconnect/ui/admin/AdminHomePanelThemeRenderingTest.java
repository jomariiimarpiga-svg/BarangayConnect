package com.barangayconnect.ui.admin;

import com.barangayconnect.model.User;
import com.barangayconnect.model.ThemePreference;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.ui.components.Charts;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.RecordList;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.ThemeManager;
import com.barangayconnect.ui.components.WrappingLabel;
import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Rendering and contrast regression coverage for Overview text through live theme changes. */
class AdminHomePanelThemeRenderingTest {

    @Test
    void quickActionTextAndOverviewCaptionsRemainReadableWhenThemeChangesLive() throws Exception {
        ThemePreference originalPreference = ThemeManager.getPreference();
        onEdt(() -> {
            Theme.install();
            ThemeManager.apply(ThemePreference.LIGHT);
            return null;
        });

        User admin = new User();
        admin.setRole(UserRole.ADMIN);
        AdminHomePanel panel = onEdt(() -> new AdminHomePanel(null, admin, null, false));
        onEdt(() -> {
            field(panel, "purokNote").setText(
                    "Submissions are grouped by each resident's currently registered Purok.");
            return null;
        });
        JFrame window = onEdt(() -> {
            JFrame frame = new JFrame("Overview theme rendering test");
            frame.setUndecorated(true);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(panel);
            frame.setSize(1280, 960);
            frame.setVisible(true);
            return frame;
        });

        try {
            List<WrappingLabel> titles = onEdt(() -> namedLabels(panel, "actionTitle."));
            List<WrappingLabel> descriptions = onEdt(() -> namedLabels(panel, "actionDescription."));
            assertEquals(6, titles.size(), "All six existing Quick Action titles must be rendered");
            assertEquals(6, descriptions.size(), "All six existing Quick Action descriptions must be rendered");
            WrappingLabel periodLabel = onEdt(() -> namedLabel(panel, "analyticsPeriod"));
            WrappingLabel purokLabel = onEdt(() -> field(panel, "purokNote"));
            javax.swing.JLabel updatedLabel = onEdt(() -> fieldLabel(panel, "lastUpdated"));
            javax.swing.JLabel refreshLabel = onEdt(() -> fieldLabel(panel, "refreshState"));

            for (boolean dark : new boolean[]{false, true, false}) {
                onEdt(() -> {
                    ThemeManager.apply(dark ? ThemePreference.DARK : ThemePreference.LIGHT);
                    layoutTree(panel);
                    return null;
                });

                Color surface = Theme.SURFACE;
                for (WrappingLabel label : titles) {
                    assertRenderedContrast(label, surface, Theme.TEXT, "Quick Action title " + label.getName());
                }
                for (WrappingLabel label : descriptions) {
                    assertRenderedContrast(label, surface, Theme.GRAY_600,
                            "Quick Action description " + label.getName());
                }
                assertRenderedContrast(periodLabel, surface, Theme.GRAY_600, "Analytics period caption");
                assertRenderedContrast(purokLabel, surface, Theme.GRAY_600, "Purok chart caption");
                assertRenderedContrast(updatedLabel, surface, Theme.GRAY_600, "Dashboard refresh timestamp");
                assertRenderedContrast(refreshLabel, surface, Theme.GRAY_600, "Dashboard refresh state");
                assertChartSecondaryCaptions(surface);
                assertRecordListSecondaryText(surface);
            }
        } finally {
            onEdt(() -> {
                window.dispose();
                ThemeManager.apply(originalPreference);
                return null;
            });
        }
    }

    private static void assertRenderedContrast(javax.swing.JComponent label, Color background, Color expected,
                                               String description) throws Exception {
        int readablePixels = onEdt(() -> {
            if (label.getWidth() <= 0 || label.getHeight() <= 0) {
                throw new AssertionError(description + " has no drawable area");
            }
            BufferedImage image = new BufferedImage(label.getWidth(), label.getHeight(),
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.setColor(background);
                graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
                label.paint(graphics);
            } finally {
                graphics.dispose();
            }
            int count = 0;
            int surface = background.getRGB();
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int pixel = image.getRGB(x, y);
                    if (pixel != surface && contrastRatio(new Color(pixel, true), background) >= 4.5) {
                        count++;
                    }
                }
            }
            return count;
        });
        int actualForeground = onEdt(() -> label.getForeground().getRGB());
        assertEquals(expected.getRGB(), actualForeground,
                description + " must keep the active theme's foreground token");
        assertTrue(contrastRatio(expected, background) >= 4.5,
                description + " theme token must meet WCAG AA contrast");
        assertTrue(readablePixels >= 4,
                description + " should paint visible glyphs at WCAG AA contrast against the card surface"
                        + "; readable pixels=" + readablePixels
                        + ", expected token=" + Integer.toHexString(expected.getRGB())
                        + ", component foreground=" + Integer.toHexString(actualForeground));
    }

    private static void assertChartSecondaryCaptions(Color surface) throws Exception {
        BufferedImage donut = onEdt(() -> {
            Charts.Donut chart = new Charts.Donut();
            chart.setData(List.of(new Charts.Slice("Pending", 3, Theme.WARNING),
                    new Charts.Slice("Resolved", 8, Theme.SUCCESS)), "Complaints");
            return paint(chart, surface, 320, 190);
        });
        assertRegionHasReadablePixels(donut, 0, 103, 118, 124, surface,
                "Donut center chart caption");

        BufferedImage trend = onEdt(() -> {
            Charts.Line chart = new Charts.Line();
            chart.setData(List.of(
                    new Charts.TimePoint(LocalDate.of(2026, 1, 1), 3, 2),
                    new Charts.TimePoint(LocalDate.of(2026, 2, 1), 5, 4),
                    new Charts.TimePoint(LocalDate.of(2026, 3, 1), 8, 6)),
                    Charts.Line.DashboardPeriod.MONTHLY);
            return paint(chart, surface, 420, 230);
        });
        assertRegionHasReadablePixels(trend, 44, 194, 402, 224, surface,
                "Activity chart date labels");
    }

    private static void assertRecordListSecondaryText(Color surface) throws Exception {
        RecordList<String> list = onEdt(() -> {
            RecordList<String> records = new RecordList<String>(value ->
                    new RecordList.Row(null, null, "Resident activity", "Resident RES-001",
                            null, "5 minutes ago"), "No activity", Icons.Type.CLOCK)
                    .secondaryTextColor(Theme.GRAY_600);
            records.setData(List.of("synthetic"));
            records.setSize(420, 100);
            layoutTree(records);
            return records;
        });
        javax.swing.JLabel[] secondaryLabels = onEdt(() -> {
            List<javax.swing.JLabel> labels = descendants(list, javax.swing.JLabel.class);
            javax.swing.JLabel subtitle = labels.stream()
                    .filter(label -> "Resident RES-001".equals(label.getText()))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing record subtitle"));
            javax.swing.JLabel timestamp = labels.stream()
                    .filter(label -> "5 minutes ago".equals(label.getText()))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing record timestamp"));
            return new javax.swing.JLabel[]{subtitle, timestamp};
        });
        assertRenderedContrast(secondaryLabels[0], surface, Theme.GRAY_600, "Recent-record subtitle");
        assertRenderedContrast(secondaryLabels[1], surface, Theme.GRAY_600, "Recent-record timestamp");
    }

    private static BufferedImage paint(javax.swing.JComponent component, Color background,
                                       int width, int height) {
        component.setSize(width, height);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(background);
            graphics.fillRect(0, 0, width, height);
            component.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static void assertRegionHasReadablePixels(BufferedImage image, int x1, int y1, int x2, int y2,
                                                      Color background, String description) {
        int readablePixels = 0;
        for (int y = Math.max(0, y1); y < Math.min(image.getHeight(), y2); y++) {
            for (int x = Math.max(0, x1); x < Math.min(image.getWidth(), x2); x++) {
                int pixel = image.getRGB(x, y);
                if (contrastRatio(new Color(pixel, true), background) >= 4.5) {
                    readablePixels++;
                }
            }
        }
        assertTrue(readablePixels >= 4,
                description + " must paint visible glyphs at WCAG AA contrast; pixels=" + readablePixels);
    }

    private static double contrastRatio(Color first, Color second) {
        double high = Math.max(luminance(first), luminance(second));
        double low = Math.min(luminance(first), luminance(second));
        return (high + 0.05) / (low + 0.05);
    }

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed() / 255.0)
                + 0.7152 * linear(color.getGreen() / 255.0)
                + 0.0722 * linear(color.getBlue() / 255.0);
    }

    private static double linear(double value) {
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private static List<WrappingLabel> namedLabels(Container root, String prefix) {
        return descendants(root, WrappingLabel.class).stream()
                .filter(label -> label.getName() != null && label.getName().startsWith(prefix))
                .toList();
    }

    private static WrappingLabel namedLabel(Container root, String name) {
        return descendants(root, WrappingLabel.class).stream()
                .filter(label -> name.equals(label.getName()))
                .findFirst().orElseThrow(() -> new AssertionError("Missing label: " + name));
    }

    private static WrappingLabel field(AdminHomePanel panel, String name) throws ReflectiveOperationException {
        var field = AdminHomePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return (WrappingLabel) field.get(panel);
    }

    private static javax.swing.JLabel fieldLabel(AdminHomePanel panel, String name)
            throws ReflectiveOperationException {
        var field = AdminHomePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return (javax.swing.JLabel) field.get(panel);
    }

    private static <T extends Component> List<T> descendants(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            }
            if (child instanceof Container container) {
                found.addAll(descendants(container, type));
            }
        }
        return found;
    }

    private static void layoutTree(Container parent) {
        for (int pass = 0; pass < 3; pass++) {
            parent.doLayout();
            for (Component child : parent.getComponents()) {
                if (child instanceof Container container) {
                    layoutTreeOnce(container);
                }
            }
        }
    }

    private static void layoutTreeOnce(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layoutTreeOnce(container);
            }
        }
    }

    private static <T> T onEdt(java.util.concurrent.Callable<T> action) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return action.call();
        }
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
