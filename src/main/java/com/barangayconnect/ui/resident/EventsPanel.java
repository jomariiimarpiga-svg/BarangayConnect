package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.CommunityEvent;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.Card;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.components.WrappingLabel;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Events and Activities: upcoming (soonest first) or past (latest first) barangay events as
 * cards with a calendar date, time, place and status. Clicking a card opens the event.
 */
public class EventsPanel extends ListPage<CommunityEvent> {

    private static final String UPCOMING = "Upcoming events";
    private static final String PAST = "Past events";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH);

    public EventsPanel(AppContext context, User user) {
        super(new String[]{"Date", "Time", "Event", "Location", "Status"},
                e -> new Object[]{e.date(), e.start() + (e.end() == null ? "" : " - " + e.end()), e.title(),
                        e.location(), e.timing()}, 25);
        JComboBox<String> when = UiFactory.comboBox(UPCOMING, PAST);
        toolbar(UiFactory.secondaryText("Show"));
        toolbar(when);
        JTextField search = search("Search events");
        when.addActionListener(e -> refresh());
        onOpen(e -> RecordViewer.event(this, context, user, e.id()));
        cards(2, EventsPanel::card);
        emptyMessage("No events to show.");
        emptyState(Icons.Type.EVENT, "Barangay events and activities will appear here.");
        infoText(list -> UiFactory.plural(list.size(), list.size() + " event(s)"));
        load(() -> context.getEventService().listForResidents(user, UPCOMING.equals(when.getSelectedItem()),
                search.getText()));
    }

    /** One event card: calendar date tile, title, time and place, the first lines and the status. */
    static JComponent card(CommunityEvent e) {
        Card card = new Card(new BorderLayout(16, 0), 0, Theme.RADIUS_LG);
        card.setPadding(16, 16, 16, 18);
        card.setName("event." + e.id());
        String timing = e.timing();
        Color color = "Cancelled".equals(timing) || "Past".equals(timing) ? Theme.GRAY_500
                : "Today".equals(timing) ? Theme.SUCCESS : Theme.PRIMARY;
        card.add(new DateTile(e.date().getMonth().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH)
                .toUpperCase(Locale.ROOT), String.valueOf(e.date().getDayOfMonth()), color), BorderLayout.WEST);

        JPanel text = UiFactory.verticalBox();
        JPanel titleRow = new JPanel(new BorderLayout(8, 0));
        titleRow.setOpaque(false);
        JLabel title = UiFactory.label(e.title(), Theme.FONT_HEADING, "Cancelled".equals(timing) ? Theme.GRAY_500
                : Theme.TEXT);
        title.setToolTipText(e.title());
        title.setMinimumSize(new Dimension(0, 0));
        titleRow.add(title, BorderLayout.CENTER);
        JPanel badgeHolder = new JPanel(new java.awt.GridBagLayout());
        badgeHolder.setOpaque(false);
        badgeHolder.add(UiFactory.badge(timing));
        titleRow.add(badgeHolder, BorderLayout.EAST);
        titleRow.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        text.add(titleRow);
        text.add(Box.createVerticalStrut(6));
        String time = e.date().format(WEEKDAY) + (e.start() == null ? "" : ",  " + e.start().format(TIME)
                + (e.end() == null ? "" : " - " + e.end().format(TIME)));
        text.add(line(Icons.Type.CLOCK, time));
        if (e.location() != null && !e.location().isBlank()) {
            text.add(Box.createVerticalStrut(3));
            text.add(line(Icons.Type.MAP_PIN, e.location()));
        }
        if (e.description() != null && !e.description().isBlank()) {
            text.add(Box.createVerticalStrut(8));
            WrappingLabel excerpt = new WrappingLabel(AnnouncementsPanel.escape(
                    AnnouncementsPanel.excerpt(e.description(), 150)));
            excerpt.setFont(Theme.FONT_SMALL);
            excerpt.setForeground(Theme.GRAY_600);
            excerpt.setAlignmentX(JComponent.LEFT_ALIGNMENT);
            text.add(excerpt);
        }
        card.add(text, BorderLayout.CENTER);
        return card;
    }

    private static JComponent line(Icons.Type icon, String value) {
        JLabel label = UiFactory.label(value, Theme.FONT_SMALL, Theme.GRAY_600);
        label.setIcon(Icons.get(icon, 14, Theme.GRAY_400));
        label.setIconTextGap(6);
        label.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        label.setToolTipText(value);
        return label;
    }

    /** Calendar-style date: month on a colored band, the day in large figures. */
    private static final class DateTile extends JComponent {
        private final String month;
        private final String day;
        private final Color color;

        DateTile(String month, String day, Color color) {
            this.month = month;
            this.day = day;
            this.color = color;
            setPreferredSize(new Dimension(58, 64));
            setBorder(BorderFactory.createEmptyBorder());
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = 58;
            int h = 64;
            g2.setColor(Theme.tint(color, 0.1));
            g2.fillRoundRect(0, 0, w, h, 14, 14);
            g2.setColor(color);
            g2.fillRoundRect(0, 0, w, 20, 14, 14);
            g2.fillRect(0, 10, w, 10);
            g2.setColor(Color.WHITE);
            g2.setFont(Theme.FONT_CAPTION);
            g2.drawString(month, (w - g2.getFontMetrics().stringWidth(month)) / 2, 14);
            g2.setColor(Theme.ink(color, 0.25));
            g2.setFont(Theme.FONT_STAT.deriveFont(24f));
            g2.drawString(day, (w - g2.getFontMetrics().stringWidth(day)) / 2, 51);
            g2.dispose();
        }
    }
}
