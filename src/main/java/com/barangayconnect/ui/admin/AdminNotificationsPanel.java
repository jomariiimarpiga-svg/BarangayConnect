package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Notification;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.ResidentLookupPanel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.shared.NotificationsPanel;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;

/**
 * Admin notifications: "My Alerts" (new complaints, requests, emergencies and other tasks for the
 * Admins), "Sent to Residents" (monitoring of every notification the system sent) and sending a
 * message to all residents or to one resident.
 */
public class AdminNotificationsPanel extends JPanel implements DashboardShell.Refreshable {

    private static final String EVERYONE = "All residents";
    private static final String ONE = "One resident";

    private final NotificationsPanel inbox;
    private final ListPage<Notification> sent;

    public AdminNotificationsPanel(AppContext context, User admin, DashboardShell shell) {
        super(new BorderLayout());
        setOpaque(false);
        inbox = new NotificationsPanel(context, admin, shell);
        sent = new ListPage<>(new String[]{"Date", "Recipient", "Title", "Message", "Read"},
                n -> new Object[]{n.createdAt(), n.recipient(), n.title(), n.message(), n.read() ? "Read" : "Unread"}, 50);
        JTextField search = sent.search("Recipient, title or reference");
        JTextField from = sent.dateFilter("From");
        JTextField to = sent.dateFilter("To");
        sent.command("Send Message to Residents", UiFactory.ButtonStyle.SUCCESS, () -> compose(context, admin));
        sent.columns(130, 130, 230, 420, 80);
        sent.emptyMessage("No notifications have been sent yet.");
        sent.load(() -> context.getNotificationService().listAllSent(admin, search.getText(),
                ListPage.date(from, "From date"), ListPage.date(to, "To date")));

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BOLD);
        tabs.addTab("My Alerts", inbox);
        tabs.addTab("Sent to Residents", sent);
        tabs.addChangeListener(e -> refresh());
        add(tabs, BorderLayout.CENTER);
    }

    private void compose(AppContext context, User admin) {
        FormDialog form = new FormDialog(this, "Send Message", "Message to residents");
        JComboBox<String> to = form.combo("Send to", true, EVERYONE, EVERYONE, ONE);
        ResidentLookupPanel lookup = form.row("Resident ID (for one resident)", false,
                new ResidentLookupPanel(context, admin));
        JTextField title = form.text("Title", true, null, null);
        JTextArea message = form.area("Message", true, 4, null);
        form.confirmFirst(() -> EVERYONE.equals(to.getSelectedItem())
                ? "Send this message to every active resident account?" : null);
        form.onSubmit("Send", () -> {
            if (EVERYONE.equals(to.getSelectedItem())) {
                return context.getNotificationService().broadcast(admin, title.getText(), message.getText());
            }
            if (lookup.getSelected() == null) {
                throw new com.barangayconnect.exception.ValidationException("Please find the resident by Resident ID.");
            }
            context.getNotificationService().sendToResident(admin, lookup.getSelected().getId(), title.getText(),
                    message.getText());
            return 1;
        }, count -> {
            UiFactory.showSuccess(this, UiFactory.plural(count, "Message sent to " + count + " resident account(s)."));
            refresh();
        });
        form.open(620, 480);
    }

    @Override
    public void refresh() {
        inbox.refresh();
        sent.refresh();
    }
}
