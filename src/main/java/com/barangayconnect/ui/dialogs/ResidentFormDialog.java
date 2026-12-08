package com.barangayconnect.ui.dialogs;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.ResidentFieldsPanel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Window;
import com.barangayconnect.ui.components.Icons;

/**
 * Admin dialog for adding a new resident or editing an existing one.
 * When adding, the Admin may also create a login account for the resident.
 */
public class ResidentFormDialog extends JDialog {

    private final AppContext context;
    private final User admin;
    private final Resident existing;
    private final ResidentFieldsPanel fields = new ResidentFieldsPanel();
    private final JCheckBox createAccount = new JCheckBox("Create a login account for this resident");
    private final JTextField usernameField = UiFactory.textField("Username");
    private final JPasswordField passwordField = UiFactory.passwordField();
    private final JButton saveButton = UiFactory.primaryButton("Save");
    private Resident saved;

    /**
     * @param existing the resident to edit, or {@code null} to add a new resident
     */
    public ResidentFormDialog(Window owner, AppContext context, User admin, Resident existing) {
        super(owner, existing == null ? "Add Resident" : "Edit Resident " + existing.getResidentCode(),
                ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.admin = admin;
        this.existing = existing;

        JPanel body = UiFactory.dialogBody();
        body.add(UiFactory.dialogHeader(Icons.Type.USER_PLUS,
                        Theme.NAVY_LIGHT,
                        existing == null ? "New resident record" : existing.getFullName(),
                        existing == null ? "Fields marked * are required." : existing.getResidentCode()),
                BorderLayout.NORTH);
        JPanel center = UiFactory.verticalBox();
        center.add(fields);
        if (existing == null) {
            center.add(buildAccountSection());
        } else {
            fields.fill(existing);
        }
        body.add(center, BorderLayout.CENTER);

        JButton cancel = UiFactory.secondaryButton("Cancel");
        cancel.addActionListener(e -> dispose());
        saveButton.addActionListener(e -> save());

        setLayout(new BorderLayout());
        add(body, BorderLayout.CENTER);
        add(UiFactory.dialogFooter(cancel, saveButton), BorderLayout.SOUTH);
        setSize(660, existing == null ? 720 : 580);
        setLocationRelativeTo(owner);
    }

    private JPanel buildAccountSection() {
        JPanel section = new JPanel(new BorderLayout());
        section.setOpaque(false);
        section.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(8, 0, 0, 0)));
        createAccount.setOpaque(false);
        JPanel grid = UiFactory.formGrid();
        UiFactory.addField(grid, 0, 0, 1, UiFactory.formLabel("Username", false), usernameField);
        UiFactory.addField(grid, 0, 1, 1, UiFactory.formLabel("Temporary password", false), passwordField);
        setAccountFieldsEnabled(false);
        createAccount.addActionListener(e -> setAccountFieldsEnabled(createAccount.isSelected()));
        section.add(createAccount, BorderLayout.NORTH);
        section.add(grid, BorderLayout.CENTER);
        return section;
    }

    private void setAccountFieldsEnabled(boolean enabled) {
        usernameField.setEnabled(enabled);
        passwordField.setEnabled(enabled);
    }

    private void save() {
        Resident input;
        try {
            input = fields.toResident();
        } catch (RuntimeException e) {
            UiFactory.showError(this, e);
            return;
        }
        String username = createAccount.isSelected() ? usernameField.getText() : "";
        String password = createAccount.isSelected() ? new String(passwordField.getPassword()) : "";

        UiFactory.runAsync(saveButton, () -> {
            if (existing == null) {
                return context.getResidentService().addResident(admin, input, username, password);
            }
            input.setId(existing.getId());
            return context.getResidentService().updateResident(admin, input);
        }, result -> {
            saved = result;
            UiFactory.showSuccess(this, existing == null
                    ? "Resident saved with ID " + result.getResidentCode() + "."
                    : "Resident details updated.");
            dispose();
        });
    }

    /** @return the saved resident, or {@code null} if the dialog was cancelled */
    public Resident getSaved() {
        return saved;
    }
}
