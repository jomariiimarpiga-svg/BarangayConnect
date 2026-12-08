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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small charts drawn with Java2D (no chart library): a donut chart with a legend and a
 * horizontal bar chart. They only display the numbers they are given; with no data they show
 * an empty message instead of an invented chart.
 */
public final class Charts {

    private Charts() {
    }

    /** One value of a chart: label, count and color. */
    public record Slice(String label, int value, Color color) {
    }

    /** Builds slices from a map, coloring each label with its status color. */
    public static List<Slice> slices(Map<?, Integer> counts) {
        List<Slice> slices = new ArrayList<>();
        Color[] fallback = {Theme.PRIMARY, Theme.TEAL, Theme.VIOLET, Theme.WARNING, Theme.SUCCESS, Theme.GRAY_400};
        int i = 0;
        for (Map.Entry<?, Integer> entry : new LinkedHashMap<>(counts).entrySet()) {
            Color color = UiFactory.badgeColor(entry.getKey());
            slices.add(new Slice(String.valueOf(entry.getKey()), entry.getValue() == null ? 0 : entry.getValue(),
                    color != null ? color : fallback[i % fallback.length]));
            i++;
        }
        return slices;
    }

    /** Donut chart with the total in the middle and a legend with counts and percentages. */
    public static final class Donut extends JComponent {
        private List<Slice> slices = List.of();
        private String centerCaption = "Total";
        private int hover = -1;

        public Donut() {
            setPreferredSize(new Dimension(320, 190));
            setOpaque(false);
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
            StringBuilder tip = new StringBuilder("<html>");
            for (Slice s : data) {
                tip.append(s.label()).append(": <b>").append(s.value()).append("</b><br>");
            }
            setToolTipText(tip.append("</html>").toString());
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
            int total = total();
            int size = Math.max(60, Math.min(Math.min(getHeight() - 16, 150), (int) (getWidth() * 0.4)));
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
            g2.setColor(Theme.GRAY_500);
            String shortCaption = caption.length() > 16 ? caption.substring(0, 15) + "." : caption;
            g2.drawString(shortCaption, x + (size - fm.stringWidth(shortCaption)) / 2, y + size / 2 + 22);

            // Legend.
            int lx = x + size + 22;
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
                String value = s.value() + (total > 0 && getWidth() >= 330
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
    public static final class Bars extends JComponent {
        private List<Slice> bars = List.of();

        public Bars() {
            setPreferredSize(new Dimension(320, 190));
            setOpaque(false);
        }

        public void setData(List<Slice> data) {
            this.bars = List.copyOf(data);
            setPreferredSize(new Dimension(320, Math.max(120, data.size() * 30 + 8)));
            StringBuilder tip = new StringBuilder("<html>");
            for (Slice s : data) {
                tip.append(s.label()).append(": <b>").append(s.value()).append("</b><br>");
            }
            setToolTipText(tip.append("</html>").toString());
            revalidate();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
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
                String value = String.valueOf(s.value());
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
}
