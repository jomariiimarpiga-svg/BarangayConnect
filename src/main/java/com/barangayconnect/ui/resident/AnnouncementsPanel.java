package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Announcement;
import com.barangayconnect.model.User;
import com.barangayconnect.service.AnnouncementService;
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
import java.awt.FlowLayout;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.Graphics;

/**
 * Announcements: published barangay announcements as cards, newest first, with search and a
 * category filter. Clicking a card opens the full announcement with its attachments.
 */
public class AnnouncementsPanel extends ListPage<Announcement> {

    public AnnouncementsPanel(AppContext context, User user) {
        super(new String[]{"Published", "Category", "Title", "Important"},
                a -> new Object[]{a.publishAt(), a.category(), a.title(), a.important() ? "Important" : ""}, 25);
        JTextField search = search("Search announcements");
        JComboBox<Object> category = filter("Category", AnnouncementService.CATEGORIES.toArray());
        onOpen(a -> RecordViewer.announcement(this, context, user, a.id()));
        cards(2, AnnouncementsPanel::card);
        emptyMessage("There are no announcements yet.");
        emptyState(Icons.Type.ANNOUNCEMENT, "Announcements from the barangay office will appear here.");
        infoText(list -> UiFactory.plural(list.size(), list.size() + " announcement(s)"));
        load(() -> context.getAnnouncementService().listPublished(user, value(category), search.getText(), 500));
    }

    /** One announcement card: category and "Important" chips, date, title, the first lines and "Read more". */
    static JComponent card(Announcement a) {
        Card card = new Card(new BorderLayout(0, 10), 0, Theme.RADIUS_LG);
        card.setPadding(16, 18, 14, 18);
        card.setName("announcement." + a.id());
        if (a.important()) {
            card.accent(Theme.DANGER);
        }
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        chips.add(chip(a.category() == null ? "General" : a.category(), Theme.PRIMARY));
        if (a.important()) {
            chips.add(chip("Important", Theme.DANGER));
        }
        top.add(chips, BorderLayout.WEST);
        JLabel date = UiFactory.label(a.publishAt().format(UiFactory.DATE_LONG), Theme.FONT_SMALL, Theme.GRAY_500);
        date.setIcon(Icons.get(Icons.Type.CALENDAR, 14, Theme.GRAY_400));
        date.setIconTextGap(5);
        top.add(date, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        JPanel body = UiFactory.verticalBox();
        JLabel title = UiFactory.label(a.title(), Theme.FONT_HEADING, Theme.TEXT);
        title.setToolTipText(a.title());
        title.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        body.add(title);
        body.add(Box.createVerticalStrut(6));
        WrappingLabel excerpt = new WrappingLabel(escape(excerpt(a.body(), 190)));
        excerpt.setFont(Theme.FONT);
        excerpt.setForeground(Theme.GRAY_600);
        excerpt.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        body.add(excerpt);
        card.add(body, BorderLayout.CENTER);

        JLabel more = UiFactory.label("Read more", Theme.FONT_BOLD, Theme.PRIMARY);
        more.setIcon(Icons.get(Icons.Type.CHEVRON_RIGHT, 14, Theme.PRIMARY));
        more.setHorizontalTextPosition(JLabel.LEFT);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.GRAY_100),
                BorderFactory.createEmptyBorder(10, 0, 0, 0)));
        footer.add(UiFactory.label(a.createdBy() == null ? "Barangay Office" : "Posted by " + a.createdBy(),
                Theme.FONT_SMALL, Theme.GRAY_500), BorderLayout.WEST);
        footer.add(more, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    /** A tinted pill with text (category or "Important"). */
    static JComponent chip(String text, Color color) {
        JLabel pill = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.tint(color, 0.1));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        pill.setFont(Theme.FONT_SMALL_BOLD);
        pill.setForeground(Theme.ink(color, 0.2));
        pill.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        return pill;
    }

    static String excerpt(String text, int max) {
        if (text == null) {
            return "";
        }
        String flat = text.replaceAll("\\s+", " ").trim();
        return flat.length() <= max ? flat : flat.substring(0, max).replaceAll("\\s+\\S*$", "") + "...";
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
