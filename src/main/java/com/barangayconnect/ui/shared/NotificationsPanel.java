package com.barangayconnect.ui.shared;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Notification;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JCheckBox;
import javax.swing.JTextField;
import javax.swing.JPanel;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.Box;
import java.awt.Color;
import java.awt.BorderLayout;
import com.barangayconnect.ui.components.WrappingLabel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.Dialogs;
import com.barangayconnect.ui.components.Card;

/**
 * Notifications of the logged-in account (Resident or Admin): unread ones are marked with a dot,
 * and can be marked as read one by one or all at once. Opening a notification shows it and,
 * when it is about a record, opens that record.
 */
public class NotificationsPanel extends ListPage<Notification> {

    private final AppContext context;
    private final User user;
    private final DashboardShell shell;

    public NotificationsPanel(AppContext context, User user, DashboardShell shell) {
        super(new String[]{"", "Date", "Title", "Message", "About"},
                n -> new Object[]{n.read() ? "" : "● Unread", n.createdAt(), n.title(), n.message(),
                        n.recordRef() == null ? "-" : n.recordRef()}, 30);
        this.context = context;
        this.user = user;
        this.shell = shell;
        JTextField search = search("Search notifications");
        JCheckBox unreadOnly = new JCheckBox("Unread only");
        unreadOnly.setOpaque(false);
        unreadOnly.addActionListener(e -> refresh());
        toolbar(unreadOnly);
        command("Mark All as Read", UiFactory.ButtonStyle.SECONDARY, () -> UiFactory.runAsync(this,
                () -> context.getNotificationService().markAllRead(user), count -> {
                    if (count == 0) {
                        UiFactory.toast(this, "There were no unread notifications.",
                                Dialogs.Kind.INFO);
                    } else {
                        UiFactory.showSuccess(this, UiFactory.plural(count, count + " notification(s) marked as read."));
                    }
                    refreshAll();
                }));
        // Clicking a notification marks it as read, shows it and offers to open its record.
        onOpen(this::open);
        columns(80, 130, 230, 460, 110);
        cards(1, NotificationsPanel::card);
        emptyMessage("You have no notifications.");
        emptyState(Icons.Type.BELL,
                "Updates about your records and barangay news will appear here.");
        infoText(list -> UiFactory.plural(list.size(), list.size() + " notification(s), ") + list.stream().filter(n -> !n.read()).count() + " unread");
        load(() -> context.getNotificationService().listMine(user, unreadOnly.isSelected(), search.getText()));
    }

    /** One notification: module icon, title, message, related record and time; unread ones are highlighted. */
    static JComponent card(Notification n) {
        Card card = new Card(
                new BorderLayout(14, 0), 0, Theme.RADIUS);
        card.setPadding(12, 16, 12, 16);
        card.setName("notification." + n.id());
        boolean emergency = "EMERGENCY".equalsIgnoreCase(n.module());
        Color accent = n.read() ? Theme.GRAY_400 : emergency ? Theme.DANGER : Theme.PRIMARY;
        if (!n.read()) {
            card.surface(Theme.tint(accent, 0.05))
                    .border(Theme.tint(accent, 0.3));
        }
        card.add(new JLabel(Icons.chip(
                DashboardShell.moduleIcon(n.module()), 38, accent)), BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        JLabel title = UiFactory.label(n.title(), n.read() ? Theme.FONT
                : Theme.FONT_BOLD, Theme.TEXT);
        text.add(title);
        text.add(Box.createVerticalStrut(2));
        WrappingLabel message = new WrappingLabel(
                n.message().replace("&", "&amp;").replace("<", "&lt;"));
        message.setFont(Theme.FONT_SMALL);
        message.setForeground(Theme.GRAY_600);
        message.setAlignmentX(LEFT_ALIGNMENT);
        text.add(message);
        card.add(text, BorderLayout.CENTER);

        JPanel right = UiFactory.verticalBox();
        JLabel time = UiFactory.label(UiFactory.relative(n.createdAt()),
                Theme.FONT_SMALL, Theme.GRAY_500);
        time.setToolTipText(UiFactory.format(n.createdAt()));
        time.setAlignmentX(RIGHT_ALIGNMENT);
        right.add(time);
        right.add(Box.createVerticalStrut(6));
        JLabel status = UiFactory.badge(n.read() ? "Read" : "Unread");
        status.setAlignmentX(RIGHT_ALIGNMENT);
        right.add(status);
        // Show the record reference only when it is a readable code such as CMP-000801 (not an internal id).
        if (n.recordRef() != null && n.recordRef().matches(".*[A-Za-z].*")) {
            right.add(Box.createVerticalStrut(6));
            JLabel about = UiFactory.label(n.recordRef(), Theme.FONT_SMALL_BOLD,
                    Theme.PRIMARY);
            about.setAlignmentX(RIGHT_ALIGNMENT);
            right.add(about);
        }
        card.add(right, BorderLayout.EAST);
        return card;
    }

    private void refreshAll() {
        refresh();
        if (shell != null) {
            shell.refreshUnreadCount();
        }
    }

    /** Marks the notification read, shows it, and offers to open the record it is about. */
    private void open(Notification n) {
        UiFactory.runAsync(this, () -> context.getNotificationService().markRead(user, n.id()), changed -> {
            refreshAll();
            boolean hasRecord = n.module() != null && n.recordRef() != null && recordId(n.recordRef()) > 0;
            String text = n.title() + "\n" + UiFactory.format(n.createdAt()) + "\n\n" + n.message();
            String body = UiFactory.format(n.createdAt()) + "\n\n" + n.message();
            if (!hasRecord) {
                Dialogs.message(this,
                        Dialogs.Kind.INFO, n.title(), body);
                return;
            }
            int choice = Dialogs.options(this,
                    Dialogs.Kind.INFO, n.title(), body,
                    "Close", "Open " + n.recordRef());
            if (choice == 1) {
                openRecord(n.module(), recordId(n.recordRef()));
            }
        });
    }

    private void openRecord(String module, int id) {
        switch (module) {
            case AuditService.COMPLAINT -> RecordViewer.complaint(this, context, user, id);
            case AuditService.REQUEST -> RecordViewer.request(this, context, user, id);
            case AuditService.APPOINTMENT -> RecordViewer.appointment(this, context, user, id);
            case AuditService.EMERGENCY -> RecordViewer.emergency(this, context, user, id);
            case AuditService.LOST_FOUND -> RecordViewer.lostFound(this, context, user, id);
            case AuditService.FEEDBACK -> RecordViewer.feedback(this, context, user, id);
            case AuditService.ANNOUNCEMENT -> RecordViewer.announcement(this, context, user, id);
            case AuditService.EVENT -> RecordViewer.event(this, context, user, id);
            default -> UiFactory.showInfo(this, "There is nothing more to open for this notification.");
        }
    }

    /** Record codes end with the record id (CMP-000012 -> 12); announcements and events use the id itself. */
    static int recordId(String ref) {
        String digits = ref.replaceAll("^.*?-?(\\d+)$", "$1");
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
