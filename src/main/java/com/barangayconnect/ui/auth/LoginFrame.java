package com.barangayconnect.ui.auth;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.ui.admin.AdminDashboardFrame;
import com.barangayconnect.ui.components.AccentOutlineButton;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.resident.ResidentDashboardFrame;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.Graphics;

/**
 * Login Page.
 *
 * <p>Left: the {@link BrandPanel}. Right: "Welcome Back!" with two choices,
 * <b>Admin</b> and <b>Resident</b>, and a <b>Create Your Account</b> option.
 * Choosing Admin or Resident shows the matching login form. The form uses the
 * existing {@code AuthenticationService}; it only accepts accounts of the chosen
 * role and then opens the matching dashboard.</p>
 *
 * <p>The database connection is still checked in the background and shown at the
 * bottom, which helps with setup problems.</p>
 */
public class LoginFrame extends JFrame {

    private static final String CHOOSE_CARD = "choose";
    private static final String FORM_CARD = "form";
    private static final int FORM_WIDTH = 380;

    private final AppContext context;
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);

    private final JTextField usernameField = UiFactory.textField("Enter your username");
    private final JPasswordField passwordField = UiFactory.passwordField();
    private final JLabel formTitle = new JLabel();
    private final JLabel formSubtitle = new JLabel();
    private final AccentBar formAccent = new AccentBar();
    private final JPanel residentExtras = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final LoginButton loginButton = new LoginButton();
    private final JLabel connectionLabel = UiFactory.secondaryText("Checking database connection...");

    /** The role chosen with the Admin / Resident buttons; null while the choice screen is shown. */
    private UserRole selectedRole;

    public LoginFrame(AppContext context) {
        this(context, null, null);
    }

    /**
     * Opens the Login Page with a login form already selected, for example straight
     * after "Create Your Account" (Resident, with the new username filled in).
     *
     * @param context  the application context
     * @param role     the form to open, or {@code null} for the Admin / Resident choice
     * @param username a username to fill in, or {@code null}
     */
    public LoginFrame(AppContext context, UserRole role, String username) {
        super("BarangayConnect - Login");
        this.context = context;
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1000, 640));
        setSize(1200, 750);
        setResizable(true);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1;
        BrandPanel brand = new BrandPanel(context.getConfig().getBarangayName());
        brand.setPreferredSize(new Dimension(1, 1)); // let the weights decide the split
        gc.weightx = 0.45;
        root.add(brand, gc);
        JComponent right = buildRightPanel();
        right.setPreferredSize(new Dimension(1, 1));
        gc.weightx = 0.55;
        root.add(right, gc);
        setContentPane(root);

        if (role != null) {
            showForm(role);
            if (username != null) {
                usernameField.setText(username);
                SwingUtilities.invokeLater(passwordField::requestFocusInWindow);
            }
        }
        checkConnection();
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    private JComponent buildRightPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createEmptyBorder(24, 40, 18, 40));

        cardPanel.setOpaque(false);
        cardPanel.add(centred(buildChooseCard()), CHOOSE_CARD);
        cardPanel.add(centred(buildFormCard()), FORM_CARD);
        panel.add(cardPanel, BorderLayout.CENTER);

        connectionLabel.setHorizontalAlignment(SwingConstants.CENTER);
        panel.add(connectionLabel, BorderLayout.SOUTH);

        // Esc returns from a login form to the Admin / Resident choice.
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "back");
        panel.getActionMap().put("back", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (selectedRole != null) {
                    showChoice();
                }
            }
        });
        return panel;
    }

    /** Wraps a card so its content is centred in the white panel. */
    private static JPanel centred(JComponent content) {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);
        wrapper.add(content);
        return wrapper;
    }

    private JComponent buildChooseCard() {
        JPanel box = verticalBox();

        AccentBar bar = new AccentBar();
        JLabel welcome = label("Welcome Back!", Theme.font(Font.BOLD, 40f), Theme.BRAND_INK);
        JLabel subtitle = label("Login your account", Theme.font(Font.PLAIN, 20f), Theme.BRAND_INK_SOFT);

        AccentOutlineButton adminButton = new AccentOutlineButton("Admin", Theme.BRAND_BLUE);
        AccentOutlineButton residentButton = new AccentOutlineButton("Resident", Theme.BRAND_GREEN);
        adminButton.getAccessibleContext().setAccessibleDescription("Log in with an Admin account");
        residentButton.getAccessibleContext().setAccessibleDescription("Log in with a Resident account");
        adminButton.addActionListener(e -> showForm(UserRole.ADMIN));
        residentButton.addActionListener(e -> showForm(UserRole.RESIDENT));

        JPanel choices = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        choices.setOpaque(false);
        choices.add(adminButton);
        choices.add(Box.createHorizontalStrut(36));
        choices.add(residentButton);
        choices.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));

        JPanel createRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        createRow.setOpaque(false);
        JLabel newHere = new JLabel("New resident?  ");
        newHere.setFont(Theme.font(Font.PLAIN, 15f));
        newHere.setForeground(Theme.TEXT_SECONDARY);
        createRow.add(newHere);
        createRow.add(createAccountLink());

        for (JComponent c : new JComponent[]{bar, welcome, subtitle, choices, createRow}) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
        }
        box.add(bar);
        box.add(Box.createVerticalStrut(26));
        box.add(welcome);
        box.add(Box.createVerticalStrut(10));
        box.add(subtitle);
        box.add(Box.createVerticalStrut(46));
        box.add(choices);
        box.add(Box.createVerticalStrut(34));
        box.add(createRow);
        return box;
    }

    private JComponent buildFormCard() {
        JPanel box = fixedWidthBox(FORM_WIDTH);

        JButton back = UiFactory.linkButton("‹  Back");
        back.setFont(Theme.font(Font.BOLD, 14f));
        back.setForeground(Theme.TEXT_SECONDARY);
        back.setToolTipText("Back to Admin / Resident selection (Esc)");
        back.addActionListener(e -> showChoice());

        formTitle.setFont(Theme.font(Font.BOLD, 30f));
        formTitle.setForeground(Theme.BRAND_INK);
        formSubtitle.setFont(Theme.font(Font.PLAIN, 15f));
        formSubtitle.setForeground(Theme.BRAND_INK_SOFT);

        Dimension fieldSize = new Dimension(FORM_WIDTH, 42);
        for (JComponent field : new JComponent[]{usernameField, passwordField}) {
            field.setPreferredSize(fieldSize);
            field.setMaximumSize(fieldSize);
        }

        JCheckBox showPassword = new JCheckBox("Show password");
        showPassword.setOpaque(false);
        showPassword.setFont(Theme.FONT_SMALL);
        char hiddenChar = passwordField.getEchoChar();
        showPassword.addActionListener(e ->
                passwordField.setEchoChar(showPassword.isSelected() ? (char) 0 : hiddenChar));

        loginButton.addActionListener(e -> login());

        residentExtras.setOpaque(false);
        JLabel noAccount = new JLabel("No account yet?  ");
        noAccount.setFont(Theme.font(Font.PLAIN, 14f));
        noAccount.setForeground(Theme.TEXT_SECONDARY);
        residentExtras.add(noAccount);
        residentExtras.add(createAccountLink());

        Component[] rows = {back, Box.createVerticalStrut(18), formAccent, Box.createVerticalStrut(18),
                formTitle, Box.createVerticalStrut(6), formSubtitle, Box.createVerticalStrut(28),
                fieldLabel("Username"), Box.createVerticalStrut(6), usernameField, Box.createVerticalStrut(16),
                fieldLabel("Password"), Box.createVerticalStrut(6), passwordField, Box.createVerticalStrut(6),
                showPassword, Box.createVerticalStrut(22), loginButton, Box.createVerticalStrut(18),
                residentExtras};
        for (Component row : rows) {
            if (row instanceof JComponent c) {
                c.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
            box.add(row);
        }
        return box;
    }

    /**
     * A vertical box with a fixed width whose height always follows its content
     * (the title text changes between Admin and Resident).
     */
    static JPanel fixedWidthBox(int width) {
        JPanel box = new JPanel() {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(width, super.getPreferredSize().height);
            }
        };
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        return box;
    }

    private JButton createAccountLink() {
        JButton link = UiFactory.linkButton("Create Your Account");
        link.setFont(Theme.font(Font.BOLD, 15f));
        link.setForeground(Theme.ink(Theme.BRAND_GREEN, 0.12));
        link.getAccessibleContext().setAccessibleDescription("Register a new Resident account");
        underlineOnHover(link);
        link.addActionListener(e -> openRegistration());
        return link;
    }

    private static void underlineOnHover(JButton link) {
        String text = link.getText();
        link.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                link.setText("<html><u>" + text + "</u></html>");
            }

            @Override
            public void mouseExited(MouseEvent e) {
                link.setText(text);
            }
        });
    }

    private static JPanel verticalBox() {
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        return box;
    }

    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    private static JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.font(Font.BOLD, 14f));
        label.setForeground(Theme.BRAND_INK);
        return label;
    }

    // ------------------------------------------------------------------
    // Behaviour
    // ------------------------------------------------------------------

    /** Shows the login form for the chosen role. */
    private void showForm(UserRole role) {
        selectedRole = role;
        boolean admin = role == UserRole.ADMIN;
        Color accent = admin ? Theme.BRAND_BLUE : Theme.BRAND_GREEN;
        formTitle.setText(admin ? "Admin Login" : "Resident Login");
        formSubtitle.setText(admin ? "Sign in with your barangay Admin account."
                : "Sign in with your Resident account.");
        formAccent.setColors(accent, accent);
        loginButton.setAccent(admin ? Theme.PRIMARY : Theme.TEAL_FILL);
        residentExtras.setVisible(!admin);
        cards.show(cardPanel, FORM_CARD);
        getRootPane().setDefaultButton(loginButton); // Enter key logs in
        SwingUtilities.invokeLater(() -> (usernameField.getText().isEmpty() ? usernameField : passwordField)
                .requestFocusInWindow());
    }

    /** Returns to the Admin / Resident choice and clears the typed password. */
    private void showChoice() {
        selectedRole = null;
        passwordField.setText("");
        getRootPane().setDefaultButton(null);
        cards.show(cardPanel, CHOOSE_CARD);
    }

    private void login() {
        if (selectedRole == null) {
            return;
        }
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        UserRole role = selectedRole;
        UiFactory.runAsync(loginButton,
                () -> context.getAuthenticationService().login(username, password, role),
                this::openDashboard);
    }

    /** Opens the dashboard that matches the user's role. */
    private void openDashboard(User user) {
        passwordField.setText("");
        dispose();
        JFrame dashboard = user.isAdmin()
                ? new AdminDashboardFrame(context, user)
                : new ResidentDashboardFrame(context, user);
        dashboard.setVisible(true);
    }

    /** Replaces this window with "Create Your Account" in the same position and size. */
    private void openRegistration() {
        RegistrationFrame registration = new RegistrationFrame(context);
        Rectangle bounds = getBounds();
        int state = getExtendedState();
        dispose();
        registration.setBounds(bounds);
        registration.setExtendedState(state);
        registration.setVisible(true);
    }

    private void checkConnection() {
        String target = context.getConfig().getDbHost() + ":" + context.getConfig().getDbPort()
                + "/" + context.getConfig().getDbName();
        UiFactory.runAsync(null, () -> context.getConnectionProvider().testConnection(), ok -> {
            connectionLabel.setText(ok ? "● Connected to database " + target
                    : "● Cannot reach database " + target + " - see README (Database setup)");
            connectionLabel.setForeground(ok ? Theme.SUCCESS : Theme.ERROR);
        });
    }

    // ------------------------------------------------------------------
    // Small painted components
    // ------------------------------------------------------------------

    /** The short blue-to-green bar above the headings. */
    static final class AccentBar extends JComponent {
        private Color left = Theme.BRAND_BLUE;
        private Color right = Theme.BRAND_GREEN;

        AccentBar() {
            Dimension size = new Dimension(100, 5);
            setPreferredSize(size);
            setMaximumSize(size);
            setMinimumSize(size);
        }

        void setColors(Color left, Color right) {
            this.left = left;
            this.right = right;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new java.awt.GradientPaint(0, 0, left, getWidth(), 0, right));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
        }
    }

    /** Full-width login button filled with the colour of the chosen role. */
    static final class LoginButton extends JButton {
        private Color accent = Theme.BRAND_BLUE;

        LoginButton() {
            super("Log In");
            setFont(Theme.font(Font.BOLD, 16f));
            setForeground(Color.WHITE);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            Dimension size = new Dimension(FORM_WIDTH, 46);
            setPreferredSize(size);
            setMaximumSize(size);
        }

        void setAccent(Color accent) {
            this.accent = accent;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = !isEnabled() ? Theme.DISABLED_FILL
                    : getModel().isPressed() ? accent.darker().darker()
                    : getModel().isRollover() ? accent.darker() : accent;
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
