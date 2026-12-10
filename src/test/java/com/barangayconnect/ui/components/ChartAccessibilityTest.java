package com.barangayconnect.ui.components;

import org.junit.jupiter.api.Test;

import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartAccessibilityTest {

    @Test
    void everyChartHasCanvasRoleAndSupportsAccessibleNamesAndDescriptions() {
        List<JComponent> charts = List.of(new Charts.Donut(), new Charts.Bars(), new Charts.Line());
        int index = 0;
        for (JComponent chart : charts) {
            var context = chart.getAccessibleContext();
            assertNotNull(context, chart.getClass().getSimpleName() + " must create its own context");
            assertEquals(AccessibleRole.CANVAS, context.getAccessibleRole());

            String name = "Chart " + ++index;
            String description = "Accessible chart description " + index;
            UiFactory.setAccessibleName(chart, name);
            UiFactory.setAccessibleDescription(chart, description);
            assertEquals(name, context.getAccessibleName());
            assertEquals(description, context.getAccessibleDescription());
        }
    }

    @Test
    void chartDescriptionsTrackLoadingUnavailableAndSuppliedData() {
        Charts.Donut donut = new Charts.Donut();
        donut.showLoading();
        assertTrue(donut.getAccessibleContext().getAccessibleDescription().contains("loading"));
        donut.setData(List.of(new Charts.Slice("Resolved", 4, Theme.SUCCESS)), "Complaints");
        assertTrue(donut.getAccessibleContext().getAccessibleDescription().contains("Resolved: 4"));

        Charts.Bars bars = new Charts.Bars();
        bars.setData(List.of(new Charts.Slice("Purok 2", 7, Theme.PRIMARY)));
        assertTrue(bars.getAccessibleContext().getAccessibleDescription().contains("Purok 2: 7"));
        bars.showUnavailable();
        assertTrue(bars.getAccessibleContext().getAccessibleDescription().contains("unavailable"));

        Charts.Line line = new Charts.Line();
        line.setData(List.of(new Charts.TimePoint(LocalDate.of(2026, 12, 1), 3, 5)),
                Charts.Line.DashboardPeriod.MONTHLY);
        assertTrue(line.getAccessibleContext().getAccessibleDescription().contains("3 complaints"));
        assertTrue(line.getAccessibleContext().getAccessibleDescription().contains("5 service requests"));
    }

    @Test
    void statusChartsExposePercentagesAndDifferentiateUnderReviewFromPending() {
        Charts.Donut donut = new Charts.Donut();
        donut.setSize(280, 200);
        donut.setData(Charts.slices(java.util.Map.of("Pending", 25, "Under Review", 75)), "Complaints");

        List<Charts.Slice> slices = Charts.slices(java.util.Map.of("Pending", 25, "Under Review", 75));
        assertNotEquals(slices.get(0).color().getRGB(), slices.get(1).color().getRGB());
        assertTrue(donut.getAccessibleContext().getAccessibleDescription().contains("Pending: 25 (25.0%)"));
        assertTrue(donut.getAccessibleContext().getAccessibleDescription().contains("Under Review: 75 (75.0%)"));
    }

    @Test
    void activityTrendSortsPointsChronologicallyForItsTooltips() {
        Charts.Line line = new Charts.Line();
        line.setSize(500, 230);
        line.setData(List.of(
                new Charts.TimePoint(LocalDate.of(2026, 12, 3), 3, 4),
                new Charts.TimePoint(LocalDate.of(2026, 12, 1), 1, 2),
                new Charts.TimePoint(LocalDate.of(2026, 12, 2), 2, 3)),
                Charts.Line.DashboardPeriod.DAILY);

        String firstPoint = line.getToolTipText(new MouseEvent(line, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 44, 100, 0, false));
        assertTrue(firstPoint.contains("Dec 1"), firstPoint);
    }

    @Test
    void safeMetadataHelpersDoNotFailForDirectJComponentWithoutAnAccessibleContext() {
        JComponent customComponentWithoutAccessibility = new JComponent() {
            @Override
            protected void paintComponent(java.awt.Graphics graphics) {
                // No painting is needed for this accessibility-boundary test.
            }
        };
        assertNull(customComponentWithoutAccessibility.getAccessibleContext());

        assertDoesNotThrow(() -> UiFactory.setAccessibleName(customComponentWithoutAccessibility, "Optional name"));
        assertDoesNotThrow(() -> UiFactory.setAccessibleDescription(
                customComponentWithoutAccessibility, "Optional description"));
    }

    @Test
    void avatarCreatesAnIconContextAndUpdatesItsAccessibleName() {
        Avatar avatar = new Avatar(48, Theme.PRIMARY);
        assertNotNull(avatar.getAccessibleContext());
        assertEquals(AccessibleRole.ICON, avatar.getAccessibleContext().getAccessibleRole());

        avatar.setPerson("Juan Dela Cruz");
        assertEquals("Profile picture of Juan Dela Cruz", avatar.getAccessibleContext().getAccessibleName());
        assertTrue(avatar.getAccessibleContext().getAccessibleDescription().contains("JC"));
    }
}
