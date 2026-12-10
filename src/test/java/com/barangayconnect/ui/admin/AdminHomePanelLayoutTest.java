package com.barangayconnect.ui.admin;

import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.service.DashboardDateRange;
import com.barangayconnect.ui.components.Card;
import com.barangayconnect.ui.components.Charts;
import com.barangayconnect.ui.components.RecordList;
import com.barangayconnect.ui.components.ResponsiveGridLayout;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.WrappingLabel;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** Actual Swing layout smoke coverage for the responsive Admin Overview. */
class AdminHomePanelLayoutTest {

    private record DesktopSize(int width, int height) {
    }

    private static final List<DesktopSize> DESKTOP_SIZES = List.of(
            new DesktopSize(1280, 720),
            new DesktopSize(1366, 768),
            new DesktopSize(1600, 900),
            new DesktopSize(1920, 1080));

    @Test
    void overviewFillsItsViewportAndKeepsLabelsAndChartsReadableAtDesktopSizes() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "A display is required to verify Swing component bounds");
        boolean originalTheme = Theme.isDark();
        onEdt(() -> {
            Theme.install();
            Theme.setDark(false);
            return null;
        });
        JFrame window = onEdt(() -> {
            JFrame frame = new JFrame("Admin Overview responsive layout test");
            frame.setUndecorated(true);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            return frame;
        });

        try {
            for (boolean dark : new boolean[]{false, true}) {
                AdminHomePanel panel = onEdt(() -> {
                    Theme.setDark(dark);
                    User admin = new User();
                    admin.setRole(UserRole.ADMIN);
                    AdminHomePanel overview = new AdminHomePanel(null, admin, null, false);
                    overview.setOpaque(true);
                    overview.setBackground(Theme.BACKGROUND);
                    seedSyntheticData(overview);
                    window.setContentPane(overview);
                    window.setVisible(true);
                    return overview;
                });

                for (DesktopSize desktop : DESKTOP_SIZES) {
                    for (boolean sidebarCollapsed : new boolean[]{false, true}) {
                        int sidebarWidth = sidebarCollapsed
                                ? Theme.SIDEBAR_COLLAPSED_WIDTH : Theme.SIDEBAR_WIDTH;
                        // Model the content viewport left after the real shell sidebar and its
                        // horizontal insets. Header height is excluded from the page height.
                        int viewportWidth = desktop.width() - sidebarWidth - 2 * Theme.SPACE_XL;
                        int viewportHeight = desktop.height() - 112;
                        onEdt(() -> {
                            window.setSize(viewportWidth, viewportHeight);
                            window.validate();
                            layoutTree(panel);

                            JScrollPane scroll = descendants(panel, JScrollPane.class).get(0);
                            Component content = named(panel, "admin.overview.content");
                            assertEquals(scroll.getViewport().getWidth(), content.getWidth(),
                                    "Overview sections must track the viewport width");
                            assertEquals(0, content.getX(), "Overview content must align to the left inset");
                            assertEquals(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER,
                                    scroll.getHorizontalScrollBarPolicy());

                            List<JPanel> grids = descendants(panel, JPanel.class).stream()
                                    .filter(component -> "admin.overview.grid".equals(component.getName())).toList();
                            assertTrue(grids.size() >= 5);
                            for (JPanel grid : grids) {
                                assertEquals(content.getWidth(), grid.getWidth(),
                                        "Dashboard rows must use the full available content width");
                                assertEquals(0, grid.getX());
                                assertNoOverlappingGridCards(grid);
                            }

                            List<JButton> actions = descendants(panel, JButton.class).stream()
                                    .filter(button -> button.getName() != null
                                            && button.getName().startsWith("action.")).toList();
                            assertEquals(6, actions.size(), "All existing Quick Actions must remain present");
                            for (JButton action : actions) {
                                assertTrue(action.isVisible());
                                assertEquals(1, action.getActionListeners().length,
                                        "Every Quick Action keeps its existing click destination");
                                String actionTitle = action.getName().substring("action.".length());
                                assertEquals(actionTitle, action.getAccessibleContext().getAccessibleName());
                                assertTrue(action.getAccessibleContext().getAccessibleDescription() != null
                                        && !action.getAccessibleContext().getAccessibleDescription().isBlank());
                                assertTrue(action.isRolloverEnabled());
                                List<WrappingLabel> labels = descendants(action, WrappingLabel.class);
                                assertEquals(2, labels.size(), "Each action needs a title and a description");
                                for (WrappingLabel label : labels) {
                                    assertTrue(label.getWidth() > 0 && label.getHeight() > 0,
                                            "Action text must have visible bounds: " + label.getName() + " "
                                                    + label.getWidth() + "x" + label.getHeight()
                                                    + " (parent " + label.getParent().getWidth() + "x"
                                                    + label.getParent().getHeight() + "; path "
                                                    + componentPath(label) + ")");
                                    assertTrue(label.getHeight() >= label.getPreferredSize().height,
                                            "Wrapped action copy must not be vertically clipped: " + label.getName()
                                                    + " " + label.getWidth() + "x" + label.getHeight()
                                                    + " preferred=" + label.getPreferredSize()
                                                    + " path=" + componentPath(label));
                                    assertTrue(label.getX() + label.getWidth() <= label.getParent().getWidth(),
                                            "Wrapped action text must stay inside its text panel");
                                }
                            }

                            Component purokTitle = named(panel, "heading.Purok Distribution");
                            assertTrue(purokTitle.getWidth() >= purokTitle.getPreferredSize().width,
                                    "Purok Distribution heading must not be compressed");
                            Card glance = (Card) named(panel, "card.At a Glance");
                            JPanel analyticsGrid = (JPanel) glance.getParent();
                            ResponsiveGridLayout analyticsLayout =
                                    (ResponsiveGridLayout) analyticsGrid.getLayout();
                            if (desktop.width() == 1280 && !sidebarCollapsed) {
                                assertEquals(3, analyticsLayout.columnsFor(analyticsGrid.getWidth(),
                                                analyticsGrid.getComponentCount()),
                                        "The analytics row should use three balanced columns when they fit");
                            }
                            Component periodDescription = named(panel, "analyticsPeriod");
                            assertTrue(periodDescription.getX() <= 4,
                                    "Analytics period guidance should align with the chart grid");
                            for (String title : List.of("Upcoming Appointments", "Emergency Reports")) {
                                Card emptyCard = (Card) named(panel, "card." + title);
                                assertTrue(emptyCard.getHeight() < 250,
                                        title + " should not reserve a tall empty preview area");
                            }

                            JPanel quickActions = (JPanel) named(panel, "admin.overview.quickActions");
                            ResponsiveGridLayout quickLayout = (ResponsiveGridLayout) quickActions.getLayout();
                            int quickColumns = quickLayout.columnsFor(quickActions.getWidth(),
                                    quickActions.getComponentCount());
                            assertTrue(quickColumns >= 1 && quickColumns <= 2);
                            if (desktop.width() == 1280 && !sidebarCollapsed) {
                                assertEquals(2, quickColumns,
                                        "The regular desktop action card should retain its compact two-column grid");
                            }

                            assertTrue(descendants(panel, Charts.Donut.class).get(0).isDisplayable());
                            BufferedImage viewportImage = new BufferedImage(panel.getWidth(), panel.getHeight(),
                                    BufferedImage.TYPE_INT_ARGB);
                            Graphics2D graphics = viewportImage.createGraphics();
                            try {
                                panel.paint(graphics);
                            } finally {
                                graphics.dispose();
                            }
                            if (Boolean.getBoolean("barangayconnect.captureOverview")) {
                                captureFullContent(panel, desktop, sidebarCollapsed, dark);
                            }
                            return null;
                        });
                    }
                }

                onEdt(() -> {
                    @SuppressWarnings("unchecked")
                    JComboBox<DashboardDateRange.Preset> range =
                            (JComboBox<DashboardDateRange.Preset>) field(panel, "rangeFilter");
                    range.setSelectedItem(DashboardDateRange.Preset.CUSTOM);
                    window.setSize(840, 560);
                    window.validate();
                    layoutTree(panel);
                    assertTrue(((JPanel) field(panel, "customRange")).isVisible(),
                            "Custom date controls remain available in the grouped Analytics header");
                    JPanel customRange = (JPanel) field(panel, "customRange");
                    assertTrue(customRange.getWidth() > 0
                                    && customRange.getX() + customRange.getWidth() <= customRange.getParent().getWidth(),
                            "Custom date controls must wrap within the available Analytics width");
                    JTextField from = (JTextField) field(panel, "customFrom");
                    JTextField to = (JTextField) field(panel, "customTo");
                    assertTrue(from.getAccessibleContext().getAccessibleName().contains("start date"));
                    assertTrue(to.getAccessibleContext().getAccessibleName().contains("end date"));
                    assertTrue(range.getAccessibleContext().getAccessibleName().contains("date range"));
                    return null;
                });
            }
        } finally {
            onEdt(() -> {
                Theme.setDark(originalTheme);
                window.dispose();
                return null;
            });
        }
    }

    private static void seedSyntheticData(AdminHomePanel panel) throws ReflectiveOperationException {
        Charts.Donut complaints = descendants(panel, Charts.Donut.class).get(0);
        complaints.setData(List.of(
                new Charts.Slice("Pending", 36, Theme.WARNING),
                new Charts.Slice("Under Review", 66, Theme.ink(Theme.WARNING, 0.35)),
                new Charts.Slice("In Progress", 87, Theme.VIOLET),
                new Charts.Slice("Resolved", 526, Theme.SUCCESS),
                new Charts.Slice("Rejected", 85, Theme.DANGER)), "Complaints");

        List<Charts.Bars> bars = descendants(panel, Charts.Bars.class);
        bars.get(0).setData(List.of(
                new Charts.Slice("Pending", 25, Theme.WARNING),
                new Charts.Slice("Under Review", 16, Theme.ink(Theme.WARNING, 0.35)),
                new Charts.Slice("Approved", 10, Theme.PRIMARY),
                new Charts.Slice("Processing", 8, Theme.VIOLET),
                new Charts.Slice("Ready for Release", 4, Theme.TEAL),
                new Charts.Slice("Completed", 717, Theme.SUCCESS),
                new Charts.Slice("Rejected", 134, Theme.DANGER)));
        bars.get(1).setData(List.of(
                new Charts.Slice("Purok 1", 82, Theme.PRIMARY),
                new Charts.Slice("Purok 2", 64, Theme.TEAL),
                new Charts.Slice("Purok 3", 58, Theme.SUCCESS),
                new Charts.Slice("Purok 4", 71, Theme.VIOLET),
                new Charts.Slice("Purok 5", 49, Theme.WARNING),
                new Charts.Slice("Purok 6", 62, Theme.NAVY_LIGHT),
                new Charts.Slice("Purok 7", 55, Theme.DANGER)));

        List<Charts.TimePoint> trend = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            trend.add(new Charts.TimePoint(LocalDate.of(2026, month, 1), month * 3, month * 2));
        }
        descendants(panel, Charts.Line.class).get(0).setData(trend, Charts.Line.DashboardPeriod.MONTHLY);

        JLabelValues.set(panel, "kpiValues", new String[]{"600", "800", "900", "24", "3"});
        JLabelValues.set(panel, "kpiNotes", new String[]{"0 incomplete", "36 pending", "25 in intake queue",
                "4 pending approval", "Active reports"});
        JLabelValues.text(panel, "attentionTitle", "Needs attention");
        JLabelValues.text(panel, "attentionHint", "3 items · click one to open it");
        JLabelValues.text(panel, "analyticsPeriod",
                "Historical analytics for All Time. Status charts show current statuses of records submitted in this period.");
        JLabelValues.text(panel, "purokNote",
                "Submissions are grouped by each resident's currently registered Purok, not the service location.");
        JLabelValues.text(panel, "complaintRate", "65.7%");
        JLabelValues.text(panel, "requestRate", "79.7%");
        JLabelValues.text(panel, "complaintPerformance", "526 of 800 records are currently resolved (65.7%).");
        JLabelValues.text(panel, "requestPerformance", "717 of 900 records are currently completed (79.7%).");
        JLabelValues.text(panel, "complaintOpen", "Open complaints in this period: 274");
        JLabelValues.text(panel, "requestOpen", "Open service requests in this period: 183");
        JLabelValues.text(panel, "complaintTotal", "800 complaints submitted in All Time");
        JLabelValues.text(panel, "requestTotal", "900 service requests submitted in All Time");
        for (String field : List.of("complaintProgress", "requestProgress")) {
            var progress = (javax.swing.JProgressBar) field(panel, field);
            progress.setValue(field.startsWith("complaint") ? 66 : 80);
        }
        for (RecordList<?> list : descendants(panel, RecordList.class)) {
            setEmpty(list);
        }
    }

    private static final class JLabelValues {
        static void text(Object target, String fieldName, String value) throws ReflectiveOperationException {
            ((javax.swing.JLabel) field(target, fieldName)).setText(value);
        }

        static void set(Object target, String fieldName, String[] values) throws ReflectiveOperationException {
            javax.swing.JLabel[] labels = (javax.swing.JLabel[]) field(target, fieldName);
            for (int index = 0; index < labels.length; index++) {
                labels[index].setText(values[index]);
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setEmpty(RecordList<?> list) {
        ((RecordList) list).setData(List.of());
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void assertNoOverlappingGridCards(JPanel grid) {
        Component[] cards = grid.getComponents();
        for (int first = 0; first < cards.length; first++) {
            for (int second = first + 1; second < cards.length; second++) {
                Component a = cards[first];
                Component b = cards[second];
                if (a.getY() == b.getY()) {
                    assertTrue(a.getX() + a.getWidth() <= b.getX() || b.getX() + b.getWidth() <= a.getX(),
                            "Responsive dashboard cards must not overlap");
                }
            }
        }
    }

    private static void captureFullContent(AdminHomePanel panel, DesktopSize desktop,
                                           boolean sidebarCollapsed, boolean dark) throws Exception {
        Component content = named(panel, "admin.overview.content");
        BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Theme.BACKGROUND);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
            content.paint(graphics);
        } finally {
            graphics.dispose();
        }
        Path directory = Path.of("target", "admin-overview-v1.1");
        Files.createDirectories(directory);
        String state = sidebarCollapsed ? "collapsed" : "expanded";
        String theme = dark ? "dark" : "light";
        ImageIO.write(image, "png", directory.resolve(
                "overview-" + desktop.width() + "x" + desktop.height() + "-" + state + "-" + theme + ".png").toFile());
    }

    private static Component named(Container root, String name) {
        return descendants(root, Component.class).stream()
                .filter(component -> name.equals(component.getName()))
                .findFirst().orElseThrow(() -> new AssertionError("Missing component: " + name));
    }

    private static String componentPath(Component component) {
        StringBuilder path = new StringBuilder();
        for (Component current = component; current != null; current = current.getParent()) {
            if (!path.isEmpty()) {
                path.append(" <- ");
            }
            path.append(current.getClass().getSimpleName()).append('[')
                    .append(current.getName()).append("]=")
                    .append(current.getWidth()).append('x').append(current.getHeight());
        }
        return path.toString();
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
            layoutTreeOnce(parent);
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
