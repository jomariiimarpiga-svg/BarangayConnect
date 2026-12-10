package com.barangayconnect.ui.components;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Compact list of records for dashboards: each row shows an icon (or a timeline dot), a
 * title, a secondary line and a status badge or a value on the right. Clicking a row opens
 * the record. With no records it shows an empty state.
 *
 * @param <T> the record type
 */
public class RecordList<T> extends JPanel {

    /** What one row shows. {@code badge} is a status label (colored pill) or null. */
    public record Row(Icons.Type icon, Color iconColor, String title, String subtitle, String badge, String trailing) {
    }

    private final Function<T, Row> mapper;
    private final JPanel rows = UiFactory.verticalBox();
    private final CardLayout cards = new CardLayout();
    private final PagedTablePanel.EmptyState empty;
    private final PagedTablePanel.LoadingState loading = new PagedTablePanel.LoadingState();
    private final String emptyTitle;
    private final Icons.Type emptyIcon;
    private Consumer<T> onOpen;
    private boolean timeline;
    private Function<T, Color> timelineColor;
    private Color secondaryTextColor = Theme.GRAY_500;

    public RecordList(Function<T, Row> mapper, String emptyTitle, Icons.Type emptyIcon) {
        this.mapper = mapper;
        this.emptyTitle = emptyTitle;
        this.emptyIcon = emptyIcon;
        setLayout(cards);
        setOpaque(false);
        empty = new PagedTablePanel.EmptyState(emptyIcon, emptyTitle, null);
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(rows, BorderLayout.NORTH);
        add(holder, "rows");
        add(empty, "empty");
        add(loading, "loading");
        cards.show(this, "empty");
    }

    /** Shows a vertical timeline (dots joined by a line) instead of icons. */
    public RecordList<T> timeline() {
        this.timeline = true;
        return this;
    }

    /** Color of each record's timeline dot (by default the status color, or the primary color). */
    public RecordList<T> timelineColor(Function<T, Color> color) {
        this.timelineColor = color;
        return this;
    }

    /**
     * Sets the color used for row subtitles and trailing timestamps.
     *
     * @param color theme-aware secondary text color; null restores the standard secondary token
     * @return this list for fluent configuration
     */
    public RecordList<T> secondaryTextColor(Color color) {
        this.secondaryTextColor = color == null ? Theme.GRAY_500 : color;
        return this;
    }

    public RecordList<T> onOpen(Consumer<T> action) {
        this.onOpen = action;
        return this;
    }

    public void setData(List<T> items) {
        rows.removeAll();
        for (int i = 0; i < items.size(); i++) {
            T item = items.get(i);
            rows.add(new RowPanel(item, mapper.apply(item), i == 0, i == items.size() - 1));
        }
        empty.setIcon(emptyIcon);
        empty.setTitle(emptyTitle);
        empty.setHint(null);
        cards.show(this, items.isEmpty() ? "empty" : "rows");
        revalidate();
        repaint();
    }

    /** Shows a loading indicator before the first successful dashboard retrieval. */
    public void showLoading() {
        cards.show(this, "loading");
        revalidate();
        repaint();
    }

    /** Avoids presenting an empty-result state when the first retrieval failed. */
    public void showUnavailable() {
        empty.setIcon(Icons.Type.ALERT_CIRCLE);
        empty.setTitle("Data unavailable");
        empty.setHint("Retry the dashboard refresh to load records.");
        cards.show(this, "empty");
        revalidate();
        repaint();
    }

    private final class RowPanel extends JPanel {
        private final Row row;
        private final Color dot;
        private final boolean first;
        private final boolean last;
        private boolean hover;

        RowPanel(T item, Row row, boolean first, boolean last) {
            super(new BorderLayout(12, 0));
            this.row = row;
            this.dot = timelineColor == null ? null : timelineColor.apply(item);
            this.first = first;
            this.last = last;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(8, timeline ? 22 : 8, 8, 8));
            if (!timeline && row.icon() != null) {
                Icon chip = Icons.chip(row.icon(), 34, row.iconColor() == null ? Theme.PRIMARY : row.iconColor());
                add(new JLabel(chip), BorderLayout.WEST);
            }
            JPanel text = UiFactory.verticalBox();
            JLabel title = UiFactory.label(row.title(), Theme.FONT_BOLD, Theme.TEXT);
            title.setToolTipText(row.title());
            text.add(title);
            if (row.subtitle() != null && !row.subtitle().isBlank()) {
                JLabel subtitle = UiFactory.label(row.subtitle(), Theme.FONT_SMALL, secondaryTextColor);
                subtitle.setToolTipText(row.subtitle());
                text.add(subtitle);
            }
            // Let long titles shrink (with "...") instead of pushing the badge out of the card.
            text.setMinimumSize(new Dimension(0, 0));
            title.setMinimumSize(new Dimension(0, 0));
            add(text, BorderLayout.CENTER);
            JComponent right = null;
            if (row.badge() != null) {
                right = UiFactory.badge(row.badge());
            } else if (row.trailing() != null) {
                right = UiFactory.label(row.trailing(), Theme.FONT_SMALL, secondaryTextColor);
            }
            if (right != null) {
                JPanel holder = new JPanel(new java.awt.GridBagLayout());
                holder.setOpaque(false);
                holder.add(right);
                add(holder, BorderLayout.EAST);
            }
            setMaximumSize(new Dimension(Integer.MAX_VALUE, getPreferredSize().height));
            if (onOpen != null) {
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setToolTipText("Open " + row.title());
            }
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (onOpen != null) {
                        onOpen.accept(item);
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (hover && onOpen != null) {
                g2.setColor(Theme.GRAY_50);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            }
            if (timeline) {
                Color color = dot != null ? dot : row.badge() != null && UiFactory.badgeColor(row.badge()) != null
                        ? UiFactory.badgeColor(row.badge()) : Theme.PRIMARY;
                int cx = 9;
                g2.setColor(Theme.GRAY_200);
                g2.setStroke(new java.awt.BasicStroke(2f));
                g2.drawLine(cx, first ? getHeight() / 2 : 0, cx, last ? getHeight() / 2 : getHeight());
                g2.setColor(Theme.SURFACE);
                g2.fillOval(cx - 6, getHeight() / 2 - 6, 12, 12);
                g2.setColor(color);
                g2.fillOval(cx - 4, getHeight() / 2 - 4, 8, 8);
            } else if (!last) {
                g2.setColor(Theme.GRAY_100);
                g2.fillRect(8, getHeight() - 1, getWidth() - 16, 1);
            }
            g2.dispose();
        }
    }

    /** A centered label (helper used by cards that show a single message). */
    public static JLabel centered(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(Theme.FONT_SMALL);
        label.setForeground(Theme.GRAY_500);
        return label;
    }
}
