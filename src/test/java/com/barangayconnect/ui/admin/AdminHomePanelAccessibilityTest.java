package com.barangayconnect.ui.admin;

import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.ui.components.Charts;
import com.barangayconnect.ui.components.Theme;
import org.junit.jupiter.api.Test;

import javax.accessibility.AccessibleRole;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class AdminHomePanelAccessibilityTest {

    @Test
    void overviewBuildsAllChartsWithAccessibleMetadataInLightAndDarkThemes() throws Exception {
        boolean originalTheme = Theme.isDark();
        try {
            for (boolean dark : new boolean[]{false, true}) {
                AdminHomePanel panel = onEdt(() -> {
                    Theme.setDark(dark);
                    User admin = new User();
                    admin.setRole(UserRole.ADMIN);
                    return assertDoesNotThrow(() -> new AdminHomePanel(null, admin, null, false),
                            "Overview must initialize without a database or accessibility exception");
                });

                List<Charts.Donut> donuts = descendants(panel, Charts.Donut.class);
                List<Charts.Bars> bars = descendants(panel, Charts.Bars.class);
                List<Charts.Line> lines = descendants(panel, Charts.Line.class);
                assertEquals(1, donuts.size());
                assertEquals(2, bars.size());
                assertEquals(1, lines.size());

                onEdt(() -> {
                    donuts.get(0).setData(List.of(
                            new Charts.Slice("Pending", 3, Theme.WARNING),
                            new Charts.Slice("Resolved", 8, Theme.SUCCESS)), "Complaints");
                    bars.get(0).setData(List.of(new Charts.Slice("Pending", 4, Theme.WARNING),
                            new Charts.Slice("Completed", 7, Theme.SUCCESS)));
                    bars.get(1).setData(List.of(new Charts.Slice("Purok 1", 12, Theme.PRIMARY),
                            new Charts.Slice("Purok 2", 9, Theme.TEAL)));
                    lines.get(0).setData(List.of(
                            new Charts.TimePoint(LocalDate.of(2026, 12, 1), 5, 3),
                            new Charts.TimePoint(LocalDate.of(2026, 12, 2), 8, 6)),
                            Charts.Line.DashboardPeriod.DAILY);
                    for (var chart : List.of(donuts.get(0), bars.get(0), bars.get(1), lines.get(0))) {
                        chart.setSize(420, 230);
                        BufferedImage image = new BufferedImage(420, 230, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D graphics = image.createGraphics();
                        try {
                            chart.paint(graphics);
                        } finally {
                            graphics.dispose();
                        }
                    }
                    return null;
                });

                List<javax.swing.JComponent> charts = new ArrayList<>();
                charts.addAll(donuts);
                charts.addAll(bars);
                charts.addAll(lines);
                for (var chart : charts) {
                    assertNotNull(chart.getAccessibleContext());
                    assertEquals(AccessibleRole.CANVAS, chart.getAccessibleContext().getAccessibleRole());
                    assertTrue(chart.getAccessibleContext().getAccessibleName() != null
                            && !chart.getAccessibleContext().getAccessibleName().isBlank());
                    assertTrue(chart.getAccessibleContext().getAccessibleDescription() != null
                            && !chart.getAccessibleContext().getAccessibleDescription().isBlank());
                }
                assertEquals("Complaint and service request activity trend",
                        lines.get(0).getAccessibleContext().getAccessibleName());
            }
        } finally {
            onEdt(() -> {
                Theme.setDark(originalTheme);
                return null;
            });
        }
    }

    @Test
    void overviewCanBeShownAndPaintedInASwingWindowWithoutDatabaseAccess() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "A display is required for a real-window smoke test");
        AdminHomePanel panel = onEdt(() -> {
            User admin = new User();
            admin.setRole(UserRole.ADMIN);
            return new AdminHomePanel(null, admin, null, false);
        });
        JFrame frame = onEdt(() -> {
            JFrame window = new JFrame("Admin Overview accessibility smoke test");
            window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            window.setContentPane(panel);
            window.setSize(1100, 820);
            window.setLocationByPlatform(true);
            window.setVisible(true);
            return window;
        });
        try {
            assertTrue(frame.isShowing());
            assertTrue(panel.isShowing());
            assertEquals(1, descendants(panel, Charts.Line.class).size());
        } finally {
            onEdt(() -> {
                frame.dispose();
                return null;
            });
        }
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

    private static <T> T onEdt(java.util.concurrent.Callable<T> action) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return action.call();
        }
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
