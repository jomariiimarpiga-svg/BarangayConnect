package com.barangayconnect.ui.dialogs;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Window;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.Icons;

/**
 * Lets the logged-in user (Admin or Resident) change their password.
 * Admins can also update the display name of their account here.
 */
public class ChangePasswordDialog extends JDialog {

    private final AppContext context;
    private final User user;
    private final JPasswordField currentField = UiFactory.passwordField();
    private final JPasswordField newField = UiFactory.passwordField();
    private final JPasswordField confirmField = UiFactory.passwordField();
    private final JTextField nameField = UiFactory.textField("Full name");
    private final JButton saveButton = UiFactory.primaryButton("Save Changes");

    public ChangePasswordDialog(Window owner, AppContext context, User user) {
        super(owner, "My Account", ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.user = user;

        JPanel body = UiFactory.dialogBody();
        body.add(UiFactory.dialogHeader(Icons.Type.LOCK,
                Theme.PRIMARY, "Change password", "Account: " + user.getUsername()),
                BorderLayout.NORTH);
        JPanel grid = UiFactory.formGrid();
        int row = 0;
        if (user.isAdmin()) {
            nameField.setText(user.getFullName());
            UiFactory.addField(grid, row++, 0, 1, UiFactory.formLabel("Display name", true), nameField);
        }
        UiFactory.addField(grid, row++, 0, 1, UiFactory.formLabel("Current password", false), currentField);
        UiFactory.addField(grid, row++, 0, 1, UiFactory.formLabel("New password", false), newField);
        UiFactory.addField(grid, row, 0, 1, UiFactory.formLabel("Confirm new password", false), confirmField);
        body.add(grid, BorderLayout.CENTER);
        body.add(UiFactory.secondaryText("Leave the password fields empty to keep your current password."),
                BorderLayout.SOUTH);

        JButton cancel = UiFactory.secondaryButton("Cancel");
        cancel.addActionListener(e -> dispose());
        saveButton.addActionListener(e -> save());

        setLayout(new BorderLayout());
        add(body, BorderLayout.CENTER);
        add(UiFactory.dialogFooter(cancel, saveButton), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(saveButton);
        setSize(420, user.isAdmin() ? 430 : 370);
        setLocationRelativeTo(owner);
    }

    private void save() {
        String name = nameField.getText();
        String current = new String(currentField.getPassword());
        String newPassword = new String(newField.getPassword());
        String confirm = new String(confirmField.getPassword());
        boolean changePassword = !current.isEmpty() || !newPassword.isEmpty() || !confirm.isEmpty();

        UiFactory.runAsync(saveButton, () -> {
            if (user.isAdmin() && !name.trim().equals(user.getFullName())) {
                context.getAuthenticationService().updateAdminName(user, name);
            }
            if (changePassword) {
                context.getAuthenticationService().changePassword(user, current, newPassword, confirm);
            }
            return changePassword;
        }, passwordChanged -> {
            UiFactory.showSuccess(this, passwordChanged ? "Your password has been changed." : "Your account was updated.");
            dispose();
        });
    }
}
