package com.barangayconnect.ui.components;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Small charts drawn with Java2D (no chart library): a donut with legend, horizontal bars, and a
 * two-series activity line. They only display supplied numbers; empty datasets show an explicit
 * empty state instead of invented values.
 */
public final class Charts {

    private Charts() {
    }

    private static boolean paintState(Graphics2D g2, JComponent component, boolean loading, boolean unavailable) {
        if (!loading && !unavailable) {
            return false;
        }
        g2.setFont(Theme.FONT_SMALL);
        g2.setColor(Theme.GRAY_600);
        String text = loading ? "Loading dashboard data…" : "Data unavailable";
        FontMetrics metrics = g2.getFontMetrics();
        g2.drawString(text, Math.max(4, (component.getWidth() - metrics.stringWidth(text)) / 2),
                component.getHeight() / 2 + metrics.getAscent() / 2);
        return true;
    }

    /** One value of a chart: label, count and color. */
    public record Slice(String label, int value, Color color) {
    }

    public record TimePoint(LocalDate period, int complaints, int serviceRequests) {
    }

    /** Builds slices from a map, coloring each label with its status color. */
    public static List<Slice> slices(Map<?, Integer> counts) {
        List<Slice> slices = new ArrayList<>();
        Color[] fallback = {Theme.PRIMARY, Theme.TEAL, Theme.VIOLET, Theme.WARNING, Theme.SUCCESS, Theme.GRAY_400};
        int i = 0;
        for (Map.Entry<?, Integer> entry : new LinkedHashMap<>(counts).entrySet()) {
            Color color = "Under Review".equalsIgnoreCase(String.valueOf(entry.getKey()))
                    ? Theme.ink(Theme.WARNING, 0.35) : UiFactory.badgeColor(entry.getKey());
            slices.add(new Slice(String.valueOf(entry.getKey()), entry.getValue() == null ? 0 : entry.getValue(),
                    color != null ? color : fallback[i % fallback.length]));
            i++;
        }
        return slices;
    }

    /** Donut chart with the total in the middle and a legend with counts and percentages. */
    public static final class Donut extends AccessibleCanvasComponent {
        private List<Slice> slices = List.of();
        private String centerCaption = "Total";
        private int hover = -1;
        private boolean loading;
        private boolean unavailable;

        public Donut() {
            setPreferredSize(new Dimension(320, 190));
            setOpaque(false);
            setAccessibleMetadata("Donut chart", "Distribution by category. The legend lists values and percentages.");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int index = legendIndexAt(e.getY());
                    if (index != hover) {
                        hover = index;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = -1;
                    repaint();
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
        }

        public void setData(List<Slice> data, String caption) {
            this.slices = List.copyOf(data);
            this.centerCaption = caption;
            loading = false;
            unavailable = false;
            setAccessibleDescription(describeSlices("Donut chart", this.slices, caption));
            StringBuilder tip = new StringBuilder("<html>");
            int total = total();
            for (Slice s : data) {
                tip.append(s.label()).append(": <b>").append(s.value()).append("</b>");
                if (total > 0) {
                    tip.append(" (").append(String.format(Locale.US, "%.1f%%", s.value() * 100.0 / total))
                            .append(')');
                }
                tip.append("<br>");
            }
            setToolTipText(tip.append("</html>").toString());
            repaint();
        }

        public void showLoading() {
            loading = true;
            unavailable = false;
            setAccessibleDescription("Donut chart data is loading.");
            repaint();
        }

        public void showUnavailable() {
            loading = false;
            unavailable = true;
            setAccessibleDescription("Donut chart data is unavailable. Retry the dashboard refresh.");
            repaint();
        }

        private int total() {
            return slices.stream().mapToInt(Slice::value).sum();
        }

        private int legendTop() {
            return Math.max(8, (getHeight() - slices.size() * 26) / 2);
        }

        private int legendIndexAt(int y) {
            int index = (y - legendTop()) / 26;
            return y >= legendTop() && index < slices.size() ? index : -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (paintState(g2, this, loading, unavailable)) {
                g2.dispose();
                return;
            }
            int total = total();
            int size = Math.max(64, Math.min(Math.min(getHeight() - 16, 150), (int) (getWidth() * 0.34)));
            int x = 4;
            int y = (getHeight() - size) / 2;
            float thickness = size * 0.17f;
            g2.setStroke(new BasicStroke(thickness, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            double inset = thickness / 2.0;
            if (total == 0) {
                g2.setColor(Theme.GRAY_100);
                g2.draw(new Arc2D.Double(x + inset, y + inset, size - thickness, size - thickness, 0, 360, Arc2D.OPEN));
            } else {
                double start = 90;
                for (int i = 0; i < slices.size(); i++) {
                    Slice s = slices.get(i);
                    if (s.value() == 0) {
                        continue;
                    }
                    double extent = -360.0 * s.value() / total;
                    g2.setColor(hover == -1 || hover == i ? s.color() : Theme.tint(s.color(), 0.35));
                    double gap = slices.size() > 1 ? Math.signum(extent) * Math.min(1.2, Math.abs(extent) / 4) : 0;
                    g2.draw(new Arc2D.Double(x + inset, y + inset, size - thickness, size - thickness, start,
                            extent - gap, Arc2D.OPEN));
                    start += extent;
                }
            }
            // Total in the middle.
            String number = hover >= 0 ? String.valueOf(slices.get(hover).value()) : String.valueOf(total);
            String caption = hover >= 0 ? slices.get(hover).label() : centerCaption;
            g2.setFont(Theme.FONT_STAT.deriveFont(22f));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(Theme.TEXT);
            g2.drawString(number, x + (size - fm.stringWidth(number)) / 2, y + size / 2 + 4);
            g2.setFont(Theme.FONT_SMALL);
            fm = g2.getFontMetrics();
            g2.setColor(Theme.GRAY_600);
            String shortCaption = caption.length() > 16 ? caption.substring(0, 15) + "." : caption;
            g2.drawString(shortCaption, x + (size - fm.stringWidth(shortCaption)) / 2, y + size / 2 + 22);

            // Legend.
            int lx = x + size + (getWidth() < 330 ? 10 : 18);
            int ly = legendTop();
            for (int i = 0; i < slices.size(); i++) {
                Slice s = slices.get(i);
                int rowY = ly + i * 26;
                if (hover == i) {
                    g2.setColor(Theme.GRAY_50);
                    g2.fillRoundRect(lx - 6, rowY - 2, getWidth() - lx, 24, 8, 8);
                }
                g2.setColor(s.color());
                g2.fillRoundRect(lx, rowY + 6, 10, 10, 4, 4);
                // Narrow cards show only the count; the tooltip still lists every value.
                String value = s.value() + (total > 0 && getWidth() >= 240
                        ? "  " + Math.round(100.0 * s.value() / total) + "%" : "");
                g2.setFont(Theme.FONT_SMALL_BOLD);
                FontMetrics valueMetrics = g2.getFontMetrics();
                int valueWidth = valueMetrics.stringWidth(value);
                g2.setColor(Theme.TEXT);
                g2.drawString(value, getWidth() - valueWidth - 4, rowY + 15);
                g2.setFont(Theme.FONT_SMALL);
                g2.setColor(Theme.GRAY_700);
                g2.drawString(Bars.clip(s.label(), g2.getFontMetrics(), getWidth() - valueWidth - lx - 30),
                        lx + 18, rowY + 15);
            }
            g2.dispose();
        }
    }

    /** Horizontal bars: label, bar scaled to the largest value, and the value. */
    public static final class Bars extends AccessibleCanvasComponent {
        private List<Slice> bars = List.of();
        private int hover = -1;
        private boolean loading;
        private boolean unavailable;

        public Bars() {
            setPreferredSize(new Dimension(320, 190));
            setOpaque(false);
            setAccessibleMetadata("Bar chart", "Category values are displayed as horizontal bars.");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent event) {
                    int index = rowAt(event.getY());
                    if (index != hover) {
                        hover = index;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent event) {
                    hover = -1;
                    repaint();
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
        }

        public void setData(List<Slice> data) {
            this.bars = List.copyOf(data);
            loading = false;
            unavailable = false;
            setAccessibleDescription(describeSlices(
                    "Bar chart. Bar lengths are relative to the highest category count", this.bars, null));
            setPreferredSize(new Dimension(320, Math.max(120, data.size() * 30 + 8)));
            StringBuilder tip = new StringBuilder("<html>");
            for (Slice s : data) {
                tip.append(s.label()).append(": <b>").append(s.value()).append("</b><br>");
            }
            setToolTipText(tip.append("</html>").toString());
            revalidate();
            repaint();
        }

        public void showLoading() {
            loading = true;
            unavailable = false;
            setAccessibleDescription("Bar chart data is loading.");
            repaint();
        }

        public void showUnavailable() {
            loading = false;
            unavailable = true;
            setAccessibleDescription("Bar chart data is unavailable. Retry the dashboard refresh.");
            repaint();
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            int index = rowAt(event.getY());
            if (index < 0 || loading || unavailable) {
                return null;
            }
            Slice bar = bars.get(index);
            return "<html><b>" + bar.label() + "</b>: <b>"
                    + String.format(Locale.US, "%,d", bar.value()) + "</b></html>";
        }

        private int rowAt(int y) {
            if (bars.isEmpty()) {
                return -1;
            }
            int rowHeight = 30;
            int top = Math.max(0, (getHeight() - bars.size() * rowHeight) / 2);
            int index = (y - top) / rowHeight;
            return y >= top && index >= 0 && index < bars.size() ? index : -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (paintState(g2, this, loading, unavailable)) {
                g2.dispose();
                return;
            }
            int max = bars.stream().mapToInt(Slice::value).max().orElse(0);
            g2.setFont(Theme.FONT_SMALL);
            FontMetrics fm = g2.getFontMetrics();
            int labelWidth = 0;
            for (Slice s : bars) {
                labelWidth = Math.max(labelWidth, fm.stringWidth(s.label()));
            }
            labelWidth = Math.min(labelWidth + 12, getWidth() / 2);
            int valueWidth = 44;
            int barArea = Math.max(10, getWidth() - labelWidth - valueWidth);
            int rowHeight = 30;
            int top = Math.max(0, (getHeight() - bars.size() * rowHeight) / 2);
            for (int i = 0; i < bars.size(); i++) {
                Slice s = bars.get(i);
                int y = top + i * rowHeight;
                if (hover == i) {
                    g2.setColor(Theme.GRAY_50);
                    g2.fillRoundRect(0, y, getWidth(), rowHeight, 8, 8);
                }
                g2.setFont(Theme.FONT_SMALL);
                g2.setColor(Theme.GRAY_700);
                g2.drawString(clip(s.label(), fm, labelWidth - 10), 0, y + 19);
                g2.setColor(Theme.GRAY_100);
                g2.fillRoundRect(labelWidth, y + 9, barArea, 12, 12, 12);
                int width = max == 0 ? 0 : (int) Math.round((double) barArea * s.value() / max);
                if (width > 0) {
                    g2.setColor(s.color());
                    g2.fillRoundRect(labelWidth, y + 9, Math.max(width, 12), 12, 12, 12);
                }
                g2.setFont(Theme.FONT_SMALL_BOLD);
                g2.setColor(Theme.TEXT);
                String value = String.format(Locale.US, "%,d", s.value());
                g2.drawString(value, getWidth() - g2.getFontMetrics().stringWidth(value) - 2, y + 19);
            }
            g2.dispose();
        }

        static String clip(String text, FontMetrics fm, int width) {
            if (fm.stringWidth(text) <= width) {
                return text;
            }
            String result = text;
            while (result.length() > 1 && fm.stringWidth(result + "...") > width) {
                result = result.substring(0, result.length() - 1);
            }
            return result + "...";
        }
    }

    /** Responsive two-series activity chart with period and count tooltips. */
    public static final class Line extends AccessibleCanvasComponent {
        private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("MMM d");
        private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yy");
        private List<TimePoint> points = List.of();
        private DashboardPeriod period = DashboardPeriod.MONTHLY;
        private boolean loading;
        private boolean unavailable;

        public enum DashboardPeriod {
            DAILY, WEEKLY, MONTHLY
        }

        public Line() {
            setPreferredSize(new Dimension(540, 230));
            setMinimumSize(new Dimension(240, 180));
            setOpaque(false);
            setAccessibleMetadata("Activity trend chart",
                    "Two-series line chart. Hover a data point to inspect the period counts.");
        }

        /** Replaces the displayed trend with an immutable snapshot of the supplied points. */
        public void setData(List<TimePoint> points, DashboardPeriod period) {
            this.points = points.stream().sorted(Comparator.comparing(TimePoint::period)).toList();
            this.period = period == null ? DashboardPeriod.MONTHLY : period;
            loading = false;
            unavailable = false;
            setAccessibleDescription(describeActivity());
            setToolTipText(points.isEmpty() ? null : "Activity by period");
            repaint();
        }

        public void showLoading() {
            loading = true;
            unavailable = false;
            setAccessibleDescription("Activity trend chart data is loading.");
            repaint();
        }

        public void showUnavailable() {
            loading = false;
            unavailable = true;
            setAccessibleDescription("Activity trend chart data is unavailable. Retry the dashboard refresh.");
            repaint();
        }

        private String describeActivity() {
            if (points.isEmpty()) {
                return "Activity trend chart has no records for the selected period.";
            }
            long complaints = points.stream().mapToLong(TimePoint::complaints).sum();
            long requests = points.stream().mapToLong(TimePoint::serviceRequests).sum();
            String periodLabel = switch (period) {
                case DAILY -> "daily";
                case WEEKLY -> "weekly";
                case MONTHLY -> "monthly";
            };
            return String.format(Locale.US,
                    "Activity trend chart with %d %s periods: %,d complaints and %,d service requests in total. "
                            + "Hover a data point to inspect the counts for that period.",
                    points.size(), periodLabel, complaints, requests);
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            if (points.isEmpty()) {
                return null;
            }
            int x = event.getX();
            int left = 44;
            int right = getWidth() - 18;
            if (x < left || x > right) {
                return null;
            }
            int index = nearestIndex(x, left, right);
            TimePoint point = points.get(index);
            String date = period == DashboardPeriod.MONTHLY
                    ? point.period().format(MONTH_LABEL) : point.period().format(DAY_LABEL);
            return "<html><b>" + date + "</b><br>Complaints: " + point.complaints()
                    + "<br>Service requests: " + point.serviceRequests() + "</html>";
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (paintState(g2, this, loading, unavailable)) {
                g2.dispose();
                return;
            }
            int left = 44;
            int top = 18;
            int right = Math.max(left + 50, getWidth() - 18);
            int bottom = Math.max(top + 50, getHeight() - 42);
            int maxValue = points.stream().mapToInt(p -> Math.max(p.complaints(), p.serviceRequests()))
                    .max().orElse(0);
            int step = Math.max(1, (int) Math.ceil(Math.max(1, maxValue) / 4.0));
            int scaleMax = Math.max(step, (int) Math.ceil(Math.max(1, maxValue) / (double) step) * step);
            g2.setFont(Theme.FONT_SMALL);
            FontMetrics metrics = g2.getFontMetrics();

            for (int value = 0; value <= scaleMax; value += step) {
                int y = bottom - (int) Math.round((bottom - top) * value / (double) scaleMax);
                g2.setColor(Theme.GRAY_100);
                g2.drawLine(left, y, right, y);
                String label = String.valueOf(value);
                g2.setColor(Theme.GRAY_600);
                g2.drawString(label, left - metrics.stringWidth(label) - 8, y + metrics.getAscent() / 2 - 1);
            }
            g2.setColor(Theme.BORDER);
            g2.drawLine(left, top, left, bottom);
            g2.drawLine(left, bottom, right, bottom);

            boolean hasActivity = points.stream()
                    .anyMatch(point -> point.complaints() > 0 || point.serviceRequests() > 0);
            if (!hasActivity) {
                g2.setColor(Theme.GRAY_600);
                String empty = "No activity in this period";
                g2.drawString(empty, Math.max(left + 4, (getWidth() - metrics.stringWidth(empty)) / 2),
                        (top + bottom) / 2);
                g2.dispose();
                return;
            }

            drawSeries(g2, left, top, right, bottom, scaleMax, true, Theme.PRIMARY);
            drawSeries(g2, left, top, right, bottom, scaleMax, false, Theme.TEAL);

            int widestLabel = 0;
            for (TimePoint point : points) {
                String label = period == DashboardPeriod.MONTHLY
                        ? point.period().format(MONTH_LABEL) : point.period().format(DAY_LABEL);
                widestLabel = Math.max(widestLabel, metrics.stringWidth(label));
            }
            int plotWidth = Math.max(0, right - left);
            int ticksThatFit = Math.max(1, plotWidth / Math.max(1, widestLabel + 10) + 1);
            int labelCount = Math.min(points.size(), Math.min(6, ticksThatFit));
            for (int i = 0; i < labelCount; i++) {
                int index = labelCount == 1 ? 0 : (int) Math.round(i * (points.size() - 1.0) / (labelCount - 1));
                int x = xAt(index, left, right);
                String label = period == DashboardPeriod.MONTHLY
                        ? points.get(index).period().format(MONTH_LABEL)
                        : points.get(index).period().format(DAY_LABEL);
                int labelX = Math.max(left, Math.min(right - metrics.stringWidth(label),
                        x - metrics.stringWidth(label) / 2));
                g2.setColor(Theme.GRAY_600);
                g2.drawString(label, labelX, bottom + metrics.getAscent() + 8);
            }

            drawLegend(g2, left, top, Theme.PRIMARY, "Complaints");
            drawLegend(g2, left + 118, top, Theme.TEAL, "Service requests");
            g2.dispose();
        }

        private void drawSeries(Graphics2D g2, int left, int top, int right, int bottom,
                                int scaleMax, boolean complaints, Color color) {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(2f));
            int previousX = -1;
            int previousY = -1;
            for (int i = 0; i < points.size(); i++) {
                TimePoint point = points.get(i);
                int value = complaints ? point.complaints() : point.serviceRequests();
                int x = xAt(i, left, right);
                int y = bottom - (int) Math.round((bottom - top) * value / (double) scaleMax);
                if (previousX >= 0) {
                    g2.drawLine(previousX, previousY, x, y);
                }
                g2.fill(new Ellipse2D.Double(x - 3, y - 3, 6, 6));
                previousX = x;
                previousY = y;
            }
        }

        private int xAt(int index, int left, int right) {
            return points.size() <= 1 ? left
                    : left + (int) Math.round((right - left) * index / (double) (points.size() - 1));
        }

        private int nearestIndex(int x, int left, int right) {
            if (points.size() <= 1 || right <= left) {
                return 0;
            }
            return Math.max(0, Math.min(points.size() - 1,
                    (int) Math.round((x - left) * (points.size() - 1.0) / (right - left))));
        }

        private static void drawLegend(Graphics2D g2, int x, int y, Color color, String label) {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(2f));
            g2.drawLine(x, y, x + 18, y);
            g2.fill(new Ellipse2D.Double(x + 7, y - 3, 6, 6));
            g2.setFont(Theme.FONT_SMALL);
            g2.setColor(Theme.GRAY_700);
            g2.drawString(label, x + 24, y + 4);
        }
    }

    private static String describeSlices(String chartType, List<Slice> slices, String caption) {
        if (slices.isEmpty()) {
            return chartType + " has no category data.";
        }
        StringBuilder description = new StringBuilder(chartType);
        if (caption != null && !caption.isBlank()) {
            description.append(" for ").append(caption);
        }
        description.append(". ");
        int total = slices.stream().mapToInt(Slice::value).sum();
        for (int index = 0; index < slices.size(); index++) {
            if (index > 0) {
                description.append("; ");
            }
            Slice slice = slices.get(index);
            description.append(slice.label()).append(": ").append(slice.value());
            if (total > 0) {
                description.append(" (")
                        .append(String.format(Locale.US, "%.1f%%", slice.value() * 100.0 / total))
                        .append(')');
            }
        }
        return description.append('.').toString();
    }
}
