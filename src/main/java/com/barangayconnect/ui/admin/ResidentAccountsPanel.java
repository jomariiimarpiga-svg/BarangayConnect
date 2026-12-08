package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.dao.UserDAO.ResidentAccount;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;

import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Resident Accounts: every Resident login account with its Resident ID, status, profile
 * completion and last login. The Admin can activate or deactivate an account and set a new
 * password for a resident who forgot theirs.
 */
public class ResidentAccountsPanel extends ListPage<ResidentAccount> {

    private static final String ACTIVE = "Active";
    private static final String INACTIVE = "Inactive";

    public ResidentAccountsPanel(AppContext context, User admin) {
        super(new String[]{"User ID", "Username", "Resident ID", "Name", "Profile", "Status", "Last login", "Created"},
                a -> new Object[]{a.userId(), a.username(), a.residentCode(), a.residentName(),
                        a.profileCompleted() ? "Complete" : "Incomplete", a.active() ? ACTIVE : INACTIVE,
                        a.lastLoginAt(), a.createdAt()}, 50);
        JTextField search = search("Username, Resident ID or name");
        JComboBox<Object> status = filter("Status", ACTIVE, INACTIVE);
        action("Activate", UiFactory.ButtonStyle.SUCCESS, a -> setActive(context, admin, a, true));
        action("Deactivate", UiFactory.ButtonStyle.DANGER, a -> setActive(context, admin, a, false));
        action("Set New Password", UiFactory.ButtonStyle.SECONDARY, a -> resetPassword(context, admin, a));
        columns(70, 140, 100, 200, 90, 80, 140, 140);
        emptyMessage("No resident accounts found.");
        load(() -> {
            Object choice = status.getSelectedItem();
            Boolean active = ACTIVE.equals(choice) ? Boolean.TRUE : INACTIVE.equals(choice) ? Boolean.FALSE : null;
            return context.getResidentService().listResidentAccounts(admin, search.getText(), active);
        });
    }

    private void setActive(AppContext context, User admin, ResidentAccount a, boolean active) {
        if (a.active() == active) {
            UiFactory.showInfo(this, a.username() + " is already " + (active ? "active" : "inactive") + ".");
            return;
        }
        if (UiFactory.confirm(this, (active ? "Activate" : "Deactivate") + " the account '" + a.username() + "'?"
                + (active ? "" : "\nThe resident will no longer be able to log in. Records are kept."))) {
            UiFactory.runAsync(this, () -> {
                context.getAuthenticationService().setResidentAccountActive(admin, a.userId(), active);
                return true;
            }, done -> refresh());
        }
    }

    private void resetPassword(AppContext context, User admin, ResidentAccount a) {
        FormDialog form = new FormDialog(this, "Set New Password", "New password for '" + a.username() + "'");
        JPasswordField password = form.row("New password", true, UiFactory.passwordField());
        JPasswordField confirm = form.row("Confirm password", true, UiFactory.passwordField());
        form.note("Give the new password to the resident in person and ask them to change it in Account Settings.");
        form.onSubmit("Set Password", () -> {
            context.getAuthenticationService().resetResidentPassword(admin, a.userId(),
                    new String(password.getPassword()), new String(confirm.getPassword()));
            return true;
        }, done -> UiFactory.showSuccess(this, "The password of '" + a.username() + "' was changed."));
        form.open(500, 330);
    }
}
