package com.barangayconnect.ui.auth;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.validation.InputValidator;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import com.barangayconnect.ui.components.Dialogs;

/**
 * "Create Your Account": public self-registration for residents.
 *
 * <p>Only a username, password and password confirmation are asked for. The new
 * account always gets the Resident role and a unique Resident ID (RES-001 ..
 * RES-700). Personal details are completed later, after the first login.</p>
 *
 * <p>Flow: Create Account -> Resident Login (username filled in) -> Resident
 * Dashboard -> Complete Profile.</p>
 */
public class RegistrationFrame extends JFrame {

    private static final int FORM_WIDTH = 380;

    private final AppContext context;
    private final JTextField usernameField = UiFactory.textField("4-30 letters, numbers, . or _");
    private final JPasswordField passwordField = UiFactory.passwordField();
    private final JPasswordField confirmField = UiFactory.passwordField();
    private final LoginFrame.LoginButton createButton = new LoginFrame.LoginButton();

    /** Username of the account just created; the login screen opens with it filled in. */
    private String createdUsername;

    public RegistrationFrame(AppContext context) {
        super("BarangayConnect - Create Your Account");
        this.context = context;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                // After success: Resident Login with the new username. Otherwise: the Login Page.
                LoginFrame login = createdUsername == null
                        ? new LoginFrame(context)
                        : new LoginFrame(context, UserRole.RESIDENT, createdUsername);
                login.setBounds(getBounds());
                login.setExtendedState(getExtendedState());
                login.setVisible(true);
            }
        });
        setMinimumSize(new Dimension(1000, 640));
        setSize(1200, 750);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1;
        BrandPanel brand = new BrandPanel(context.getConfig().getBarangayName());
        brand.setPreferredSize(new Dimension(1, 1));
        gc.weightx = 0.45;
        root.add(brand, gc);
        JComponent right = buildFormPanel();
        right.setPreferredSize(new Dimension(1, 1));
        gc.weightx = 0.55;
        root.add(right, gc);
        setContentPane(root);

        getRootPane().setDefaultButton(createButton);
        SwingUtilities.invokeLater(usernameField::requestFocusInWindow);
    }

    private JComponent buildFormPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createEmptyBorder(24, 40, 24, 40));

        JPanel box = LoginFrame.fixedWidthBox(FORM_WIDTH);

        JButton back = UiFactory.linkButton("‹  Back to Login");
        back.setFont(Theme.font(Font.BOLD, 14f));
        back.setForeground(Theme.TEXT_SECONDARY);
        back.setToolTipText("Return to the Login Page (Esc)");
        back.addActionListener(e -> dispose());

        LoginFrame.AccentBar bar = new LoginFrame.AccentBar();
        bar.setColors(Theme.BRAND_GREEN, Theme.BRAND_GREEN);
        JLabel title = new JLabel("Create Your Account");
        title.setFont(Theme.font(Font.BOLD, 30f));
        title.setForeground(Theme.BRAND_INK);
        JLabel subtitle = new JLabel("Register as a resident of " + context.getConfig().getBarangayName() + ".");
        subtitle.setFont(Theme.font(Font.PLAIN, 15f));
        subtitle.setForeground(Theme.BRAND_INK_SOFT);

        Dimension fieldSize = new Dimension(FORM_WIDTH, 42);
        for (JComponent field : new JComponent[]{usernameField, passwordField, confirmField}) {
            field.setPreferredSize(fieldSize);
            field.setMaximumSize(fieldSize);
        }

        JCheckBox showPasswords = new JCheckBox("Show passwords");
        showPasswords.setOpaque(false);
        showPasswords.setFont(Theme.FONT_SMALL);
        char hiddenChar = passwordField.getEchoChar();
        showPasswords.addActionListener(e -> {
            char echo = showPasswords.isSelected() ? (char) 0 : hiddenChar;
            passwordField.setEchoChar(echo);
            confirmField.setEchoChar(echo);
        });

        JLabel rules = UiFactory.secondaryText("<html>Password: at least " + InputValidator.MIN_PASSWORD_LENGTH
                + " characters with at least one letter and one number.<br>"
                + "You will complete your personal information after you log in.</html>");
        rules.setFont(Theme.FONT_SMALL);

        createButton.setText("Create Account");
        createButton.setAccent(Theme.TEAL_FILL);
        createButton.addActionListener(e -> register());

        JPanel loginRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        loginRow.setOpaque(false);
        JLabel haveAccount = new JLabel("Already have an account?  ");
        haveAccount.setFont(Theme.font(Font.PLAIN, 14f));
        haveAccount.setForeground(Theme.TEXT_SECONDARY);
        JButton loginLink = UiFactory.linkButton("Log in");
        loginLink.setFont(Theme.font(Font.BOLD, 14f));
        loginLink.setForeground(Theme.BRAND_BLUE);
        loginLink.addActionListener(e -> dispose());
        loginRow.add(haveAccount);
        loginRow.add(loginLink);

        Component[] rows = {back, Box.createVerticalStrut(18), bar, Box.createVerticalStrut(18),
                title, Box.createVerticalStrut(6), subtitle, Box.createVerticalStrut(26),
                fieldLabel("Username"), Box.createVerticalStrut(6), usernameField, Box.createVerticalStrut(14),
                fieldLabel("Password"), Box.createVerticalStrut(6), passwordField, Box.createVerticalStrut(14),
                fieldLabel("Confirm Password"), Box.createVerticalStrut(6), confirmField, Box.createVerticalStrut(6),
                showPasswords, Box.createVerticalStrut(8), rules, Box.createVerticalStrut(20),
                createButton, Box.createVerticalStrut(16), loginRow};
        for (Component row : rows) {
            if (row instanceof JComponent c) {
                c.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
            box.add(row);
        }
        panel.add(box);

        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "back");
        panel.getActionMap().put("back", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        return panel;
    }

    private static JLabel fieldLabel(String text) {
        JLabel label = new JLabel("<html>" + text + " <font color='#C94C4C'>*</font></html>");
        label.setFont(Theme.font(Font.BOLD, 14f));
        label.setForeground(Theme.BRAND_INK);
        return label;
    }

    private void register() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

        UiFactory.runAsync(createButton,
                () -> context.getAuthenticationService().registerAccount(username, password, confirm),
                this::registered);
    }

    private void registered(Resident saved) {
        passwordField.setText("");
        confirmField.setText("");
        Dialogs.message(this,
                Dialogs.Kind.SUCCESS, "Account created",
                "Your account has been created.\n\n"
                        + "Resident ID:  " + saved.getResidentCode() + "\n"
                        + "Username:  " + usernameField.getText().trim() + "\n\n"
                        + "Please log in now, then complete your profile in My Profile.");
        createdUsername = usernameField.getText().trim();
        dispose(); // windowClosed opens Resident Login with the username filled in
    }
}
