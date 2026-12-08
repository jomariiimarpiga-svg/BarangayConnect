package com.barangayconnect.ui.shared;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import com.barangayconnect.ui.components.AppearanceSelector;
import com.barangayconnect.ui.components.Icons;

/**
 * Account Settings (both roles): read-only account information, Appearance (Light, Dark or
 * System default, saved per account), password change (current password checked, new one
 * hashed with BCrypt), and notification preferences. The Admin can
 * also change the name shown on the account.
 */
public class AccountSettingsPanel extends JPanel implements DashboardShell.Refreshable {

    private final AppContext context;
    private final User user;
    private final JPanel accountInfo = new JPanel(new GridLayout(0, 3, 24, 4));

    public AccountSettingsPanel(AppContext context, User user, DashboardShell shell) {
        super(new BorderLayout());
        this.context = context;
        this.user = user;
        setOpaque(false);
        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        accountInfo.setOpaque(false);
        column.add(section("Account Information", accountInfo));
        column.add(Box.createVerticalStrut(Theme.GAP));
        // Appearance: applied at once and saved to this account (Admin and Resident accounts
        // keep separate settings).
        column.add(section("Appearance", new AppearanceSelector(shell::saveThemePreference)));
        column.add(Box.createVerticalStrut(Theme.GAP));
        column.add(section("Security Settings", securityForm(context, user)));
        column.add(Box.createVerticalStrut(Theme.GAP));

        JCheckBox notify = new JCheckBox("Notify me about new announcements and events", user.isNotifyAnnouncements());
        notify.setOpaque(false);
        notify.addActionListener(e -> UiFactory.runAsync(notify, () -> {
            context.getAuthenticationService().setNotifyAnnouncements(user, notify.isSelected());
            return notify.isSelected();
        }, on -> UiFactory.showSuccess(this, on ? "You will be notified about announcements and events."
                : "You will no longer be notified about announcements and events.")));
        JPanel prefs = UiFactory.verticalBox();
        prefs.add(notify);
        prefs.add(UiFactory.secondaryText("Notifications about your own complaints, requests and appointments are "
                + "always sent."));
        column.add(section("Notification Preferences", prefs));

        if (user.isAdmin()) {
            column.add(Box.createVerticalStrut(Theme.GAP));
            JTextField name = UiFactory.textField("Name shown on the account");
            name.setText(user.getFullName());
            JButton save = UiFactory.primaryButton("Save Name");
            save.addActionListener(e -> UiFactory.runAsync(save, () -> {
                context.getAuthenticationService().updateAdminName(user, name.getText());
                return name.getText().trim();
            }, saved -> {
                shell.refreshUserName();
                UiFactory.showSuccess(this, "Name saved.");
                refresh();
            }));
            column.add(section("Admin Name", UiFactory.toolbar(name, save)));
        }
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(column, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        add(scroll, BorderLayout.CENTER);
        refresh();
    }

    /** The password-change form used here and in My Profile (Security Settings). */
    public static JPanel securityForm(AppContext context, User user) {
        JPanel form = new JPanel(new BorderLayout(0, 8));
        form.setOpaque(false);
        JPasswordField current = UiFactory.passwordField();
        JPasswordField next = UiFactory.passwordField();
        JPasswordField confirm = UiFactory.passwordField();
        JPanel grid = UiFactory.formGrid();
        UiFactory.addField(grid, 0, 0, 1, UiFactory.formLabel("Current password", true), current);
        UiFactory.addField(grid, 0, 1, 1, new JLabel(" "), Box.createHorizontalStrut(10));
        UiFactory.addField(grid, 1, 0, 1, UiFactory.formLabel("New password", true), next);
        UiFactory.addField(grid, 1, 1, 1, UiFactory.formLabel("Confirm new password", true), confirm);
        form.add(grid, BorderLayout.CENTER);
        JButton change = UiFactory.withIcon(UiFactory.primaryButton("Change Password"),
                Icons.get(Icons.Type.LOCK, 16, Theme.ON_PRIMARY));
        change.addActionListener(e -> UiFactory.runAsync(change, () -> {
            context.getAuthenticationService().changePassword(user, new String(current.getPassword()),
                    new String(next.getPassword()), new String(confirm.getPassword()));
            return true;
        }, ok -> {
            current.setText("");
            next.setText("");
            confirm.setText("");
            UiFactory.showSuccess(form, "Your password was changed.");
        }));
        JPanel actions = new JPanel(new BorderLayout(12, 0));
        actions.setOpaque(false);
        JPanel buttonHolder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttonHolder.setOpaque(false);
        buttonHolder.add(change);
        actions.add(buttonHolder, BorderLayout.WEST);
        actions.add(UiFactory.secondaryText("At least 8 characters with a letter and a number."), BorderLayout.CENTER);
        form.add(actions, BorderLayout.SOUTH);
        return form;
    }

    private static JPanel section(String title, Component content) {
        JPanel card = UiFactory.card(16);
        card.setAlignmentX(LEFT_ALIGNMENT);
        JLabel heading = UiFactory.heading(title);
        heading.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        card.add(heading, BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);
        // Width is limited for readability; the height follows the content (which loads later).
        card.setMaximumSize(new Dimension(860, Integer.MAX_VALUE));
        return card;
    }

    @Override
    public void refresh() {
        UiFactory.runAsync(null, () -> {
            User loaded = context.getAuthenticationService().getAccount(user);
            String code = "-";
            if (loaded.isResident()) {
                try {
                    code = context.getResidentService().getOwnProfile(user).getResidentCode();
                } catch (RuntimeException ignored) {
                    code = "(not linked)";
                }
            }
            return new Object[]{loaded, code};
        }, result -> {
            User account = (User) result[0];
            String residentId = (String) result[1];
            accountInfo.removeAll();
            String[][] rows = {{"User ID", String.valueOf(account.getId())},
                    {"Resident ID", account.isResident() ? residentId : "Not applicable (Admin)"},
                    {"Username", account.getUsername()}, {"Role", account.getRole().toString()},
                    {"Account status", account.isActive() ? "Active" : "Inactive"},
                    {"Date created", UiFactory.format(account.getCreatedAt())},
                    {"Last login (before this session)", UiFactory.format(user.getLastLoginAt())}};
            for (String[] row : rows) {
                JPanel item = UiFactory.verticalBox();
                item.add(UiFactory.overline(row[0]));
                item.add(Box.createVerticalStrut(4));
                JLabel value = new JLabel(row[1]);
                value.setFont(Theme.FONT_BOLD);
                value.setForeground(Theme.TEXT);
                item.add(value);
                item.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.GRAY_100),
                        BorderFactory.createEmptyBorder(6, 0, 10, 0)));
                accountInfo.add(item);
            }
            accountInfo.revalidate();
            accountInfo.repaint();
        });
    }
}
