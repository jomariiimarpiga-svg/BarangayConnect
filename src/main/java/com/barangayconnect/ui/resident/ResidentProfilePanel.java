package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ResidentService;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.shared.AccountSettingsPanel;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import javax.swing.JProgressBar;
import javax.swing.Box;
import java.awt.RenderingHints;
import java.awt.GridBagLayout;
import java.awt.GridBagConstraints;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Cursor;
import java.awt.Color;
import com.barangayconnect.ui.components.Card;
import com.barangayconnect.ui.components.Avatar;
import com.barangayconnect.ui.components.Alert;

/**
 * My Profile with four sections, chosen with four icon buttons (only the selected one is shown):
 * <ol>
 *   <li>Personal Information: picture, name, gender, birth date, age (calculated), contact,
 *       email, nationality, address and purok (Purok 1-7 dropdown). The resident completes and
 *       edits it without Admin help.</li>
 *   <li>Account Information: User ID, Resident ID, username, status, date created, last login
 *       (read-only, controlled by the system).</li>
 *   <li>Security Settings: change password.</li>
 *   <li>Profile Management: Edit, Upload/Change Picture, Save, Cancel, Change Password, Logout.</li>
 * </ol>
 */
public class ResidentProfilePanel extends JPanel implements DashboardShell.Refreshable {

    private static final String PERSONAL = "Personal Information";
    private static final String ACCOUNT = "Account Information";
    private static final String SECURITY = "Security Settings";
    private static final String MANAGE = "Profile Management";

    private final AppContext context;
    private final User resident;
    private final DashboardShell shell;
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final java.util.Map<String, JToggleButton> tabButtons = new java.util.HashMap<>();

    private final Avatar photo =
            new Avatar(76, Theme.RESIDENT_ACCENT);
    private final Alert banner = new Alert(
            "Please complete your profile. You need it to file complaints, request services and book appointments.",
            Theme.WARNING, Icons.Type.ALERT_CIRCLE);
    private final JLabel headerName = new JLabel(" ");
    private final JPanel headerChips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JLabel completionLabel = new JLabel(" ");
    private final JProgressBar completionBar = new JProgressBar(0, 100);
    private final JTextField firstName = UiFactory.textField("First name");
    private final JTextField middleName = UiFactory.textField("Optional");
    private final JTextField lastName = UiFactory.textField("Last name");
    private final JComboBox<String> gender = UiFactory.comboBox(ResidentService.GENDERS.toArray(new String[0]));
    private final JTextField birthDate = UiFactory.dateField();
    private final JLabel age = new JLabel("-");
    private final JComboBox<String> civilStatus =
            UiFactory.comboBox(ResidentService.CIVIL_STATUSES.toArray(new String[0]));
    private final JTextField contact = UiFactory.textField("09XXXXXXXXX");
    private final JTextField email = UiFactory.textField("Optional");
    private final JTextField nationality = UiFactory.textField("e.g. Filipino");
    private final JTextField address = UiFactory.textField("House no., street");
    private final JComboBox<String> purok = UiFactory.comboBox(ResidentService.PUROKS.toArray(new String[0]));
    private final JButton editButton = UiFactory.secondaryButton("Edit Profile");
    private final JButton saveButton = UiFactory.primaryButton("Save Changes");
    private final JButton cancelButton = UiFactory.secondaryButton("Cancel Changes");
    private final JPanel accountInfo = new JPanel(new GridLayout(0, 3, 24, 4));
    private Resident current;
    private boolean editing;

    public ResidentProfilePanel(AppContext context, User resident, DashboardShell shell) {
        super(new BorderLayout(0, Theme.SMALL_GAP));
        this.context = context;
        this.resident = resident;
        this.shell = shell;
        setOpaque(false);
        // Stored values are MALE/FEMALE/OTHER; show them as Male/Female/Other.
        gender.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                                   boolean selected, boolean focused) {
                String text = value == null ? "" : value.toString().charAt(0) + value.toString().substring(1).toLowerCase();
                return super.getListCellRendererComponent(list, text, index, selected, focused);
            }
        });

        // Underline tabs for the four sections (same look as every tab bar in the application).
        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.BORDER);
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        tabs.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        Object[][] items = {{PERSONAL, Icons.Type.PROFILE}, {ACCOUNT, Icons.Type.KEY}, {SECURITY, Icons.Type.LOCK},
                {MANAGE, Icons.Type.SETTINGS}};
        for (Object[] item : items) {
            String title = (String) item[0];
            Icons.Type iconType = (Icons.Type) item[1];
            JToggleButton button = new JToggleButton(title) {
                @Override
                protected void paintComponent(Graphics g) {
                    boolean on = isSelected();
                    setForeground(on ? Theme.PRIMARY : getModel().isRollover() ? Theme.TEXT : Theme.GRAY_500);
                    setIcon(Icons.get(iconType, 16, on ? Theme.PRIMARY : Theme.GRAY_400));
                    if (on) {
                        g.setColor(Theme.PRIMARY);
                        g.fillRect(4, getHeight() - 2, getWidth() - 8, 2);
                    }
                    super.paintComponent(g);
                }
            };
            button.setName("tab." + title);
            button.setIconTextGap(8);
            button.setFont(Theme.FONT_BOLD);
            button.setContentAreaFilled(false);
            button.setBorderPainted(false);
            button.setFocusPainted(false);
            button.setRolloverEnabled(true);
            button.setBorder(BorderFactory.createEmptyBorder(10, 14, 12, 14));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(e -> cards.show(cardPanel, title));
            group.add(button);
            tabs.add(button);
            tabButtons.put(title, button);
        }
        JPanel north = UiFactory.verticalBox();
        JComponent header = buildHeader();
        header.setAlignmentX(LEFT_ALIGNMENT);
        tabs.setAlignmentX(LEFT_ALIGNMENT);
        north.add(header);
        north.add(Box.createVerticalStrut(Theme.SPACE_MD));
        north.add(tabs);
        add(north, BorderLayout.NORTH);

        cardPanel.setOpaque(false);
        cardPanel.add(card(buildPersonal()), PERSONAL);
        cardPanel.add(card(buildAccount()), ACCOUNT);
        cardPanel.add(card(AccountSettingsPanel.securityForm(context, resident)), SECURITY);
        cardPanel.add(card(buildManagement()), MANAGE);
        add(cardPanel, BorderLayout.CENTER);
        show(PERSONAL);

        birthDate.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateAge();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateAge();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateAge();
            }
        });
        refresh();
    }

    private static JPanel card(JComponent content) {
        JPanel card = UiFactory.card(18);
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(content, BorderLayout.NORTH);
        card.add(holder, BorderLayout.CENTER);
        return card;
    }

    /** Profile header: photo, name, Resident ID, purok, account status and profile completion. */
    private JComponent buildHeader() {
        Card card = new Card(
                new BorderLayout(18, 0), 0, Theme.RADIUS_LG);
        card.setPadding(16, 20, 16, 20);
        card.add(photo, BorderLayout.WEST);
        JPanel text = UiFactory.verticalBox();
        headerName.setFont(Theme.FONT_HEADING.deriveFont(18f));
        headerName.setForeground(Theme.TEXT);
        headerChips.setOpaque(false);
        headerChips.setAlignmentX(LEFT_ALIGNMENT);
        text.add(headerName);
        text.add(Box.createVerticalStrut(8));
        text.add(headerChips);
        JPanel textHolder = new JPanel(new GridBagLayout());
        textHolder.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        textHolder.add(text, c);
        card.add(textHolder, BorderLayout.CENTER);

        JPanel right = UiFactory.verticalBox();
        completionLabel.setFont(Theme.FONT_SMALL_BOLD);
        completionLabel.setForeground(Theme.GRAY_600);
        completionBar.setPreferredSize(new Dimension(220, 8));
        completionBar.setMaximumSize(new Dimension(220, 8));
        completionBar.setForeground(Theme.RESIDENT_ACCENT);
        completionBar.setBorderPainted(false);
        completionBar.setAlignmentX(RIGHT_ALIGNMENT);
        completionLabel.setAlignmentX(RIGHT_ALIGNMENT);
        JButton upload = UiFactory.withIcon(UiFactory.secondaryButton("Upload / Change Picture"),
                Icons.get(Icons.Type.CAMERA, 16, Theme.GRAY_600));
        upload.setAlignmentX(RIGHT_ALIGNMENT);
        upload.addActionListener(e -> uploadPhoto());
        right.add(completionLabel);
        right.add(Box.createVerticalStrut(6));
        right.add(completionBar);
        right.add(Box.createVerticalStrut(12));
        right.add(upload);
        JPanel rightHolder = new JPanel(new GridBagLayout());
        rightHolder.setOpaque(false);
        rightHolder.add(right);
        card.add(rightHolder, BorderLayout.EAST);
        return card;
    }

    private static JComponent chip(Icons.Type icon, String text, Color color) {
        JLabel label = new JLabel(text, Icons.get(icon, 14, color), JLabel.LEFT) {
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
        label.setIconTextGap(6);
        label.setFont(Theme.FONT_SMALL_BOLD);
        label.setForeground(Theme.ink(color, 0.2));
        label.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 12));
        return label;
    }

    private void show(String section) {
        tabButtons.get(section).setSelected(true);
        cards.show(cardPanel, section);
    }

    // ------------------------------------------------------------------ sections

    private JComponent buildPersonal() {
        JPanel panel = new JPanel(new BorderLayout(24, 10));
        panel.setOpaque(false);
        panel.add(banner, BorderLayout.NORTH);

        JPanel grid = UiFactory.formGrid();
        int row = 0;
        UiFactory.addField(grid, row, 0, 1, UiFactory.formLabel("First name", true), firstName);
        UiFactory.addField(grid, row++, 1, 1, UiFactory.formLabel("Last name", true), lastName);
        UiFactory.addField(grid, row, 0, 1, UiFactory.formLabel("Middle name", false), middleName);
        UiFactory.addField(grid, row++, 1, 1, UiFactory.formLabel("Gender", true), gender);
        UiFactory.addField(grid, row, 0, 1, UiFactory.formLabel("Date of birth (YYYY-MM-DD)", true), birthDate);
        age.setFont(Theme.FONT_BOLD);
        UiFactory.addField(grid, row++, 1, 1, UiFactory.formLabel("Age (calculated)", false), age);
        UiFactory.addField(grid, row, 0, 1, UiFactory.formLabel("Contact number", false), contact);
        UiFactory.addField(grid, row++, 1, 1, UiFactory.formLabel("Email address", false), email);
        UiFactory.addField(grid, row, 0, 1, UiFactory.formLabel("Nationality", true), nationality);
        UiFactory.addField(grid, row++, 1, 1, UiFactory.formLabel("Civil status", true), civilStatus);
        UiFactory.addField(grid, row, 0, 1, UiFactory.formLabel("Complete address", true), address);
        UiFactory.addField(grid, row++, 1, 1, UiFactory.formLabel("Purok", true), purok);
        panel.add(grid, BorderLayout.CENTER);

        editButton.addActionListener(e -> setEditing(true));
        saveButton.addActionListener(e -> save());
        cancelButton.addActionListener(e -> cancel());
        panel.add(UiFactory.toolbar(editButton, saveButton, cancelButton), BorderLayout.SOUTH);
        return panel;
    }

    private JComponent buildAccount() {
        accountInfo.setOpaque(false);
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);
        panel.add(accountInfo, BorderLayout.CENTER);
        panel.add(UiFactory.secondaryText("This information is controlled by the system. To change your account "
                + "status or username, contact the barangay office."), BorderLayout.SOUTH);
        return panel;
    }

    private JComponent buildManagement() {
        JPanel panel = new JPanel(new GridLayout(0, 3, 14, 14));
        panel.setOpaque(false);
        Object[][] actions = {
                {"Edit Profile", Icons.Type.PROFILE, (Runnable) () -> {
                    show(PERSONAL);
                    setEditing(true);
                }},
                {"Upload / Change Profile Picture", Icons.Type.CAMERA, (Runnable) this::uploadPhoto},
                {"Save Changes", Icons.Type.REQUESTS, (Runnable) () -> {
                    show(PERSONAL);
                    save();
                }},
                {"Cancel Changes", Icons.Type.LOGOUT, (Runnable) () -> {
                    show(PERSONAL);
                    cancel();
                }},
                {"Change Password", Icons.Type.LOCK, (Runnable) () -> show(SECURITY)},
                {"Logout", Icons.Type.LOGOUT, (Runnable) shell::requestLogout}};
        for (Object[] action : actions) {
            JButton button = UiFactory.withIcon(UiFactory.secondaryButton((String) action[0]),
                    Icons.chip((Icons.Type) action[1], 32, Theme.PRIMARY));
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setPreferredSize(new Dimension(230, 60));
            button.addActionListener(e -> ((Runnable) action[2]).run());
            panel.add(button);
        }
        return panel;
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    public void refresh() {
        if (editing) {
            return; // do not overwrite what the resident is typing
        }
        UiFactory.runAsync(this, () -> context.getResidentService().getOwnProfile(resident), this::display);
    }

    private void display(Resident r) {
        current = r;
        firstName.setText(nz(r.getFirstName()));
        middleName.setText(nz(r.getMiddleName()));
        lastName.setText(nz(r.getLastName()));
        gender.setSelectedItem(r.getGender() == null ? "FEMALE" : r.getGender());
        birthDate.setText(r.getBirthDate() == null ? "" : r.getBirthDate().toString());
        civilStatus.setSelectedItem(r.getCivilStatus() == null ? "Single" : r.getCivilStatus());
        contact.setText(nz(r.getContactNumber()));
        email.setText(nz(r.getEmail()));
        nationality.setText(nz(r.getNationality()));
        address.setText(nz(r.getAddress()));
        purok.setSelectedItem(r.getPurok() == null ? ResidentService.PUROKS.get(0) : r.getPurok());
        updateAge();
        boolean incomplete = !r.isProfileCompleted() || !r.hasName();
        banner.setVisible(incomplete);
        headerName.setText(r.hasName() ? r.getFullName() : resident.getUsername());
        photo.setPerson(r.hasName() ? r.getFullName() : resident.getUsername());
        headerChips.removeAll();
        headerChips.add(chip(Icons.Type.TAG, "Resident ID: " + r.getResidentCode(), Theme.PRIMARY));
        if (r.getPurok() != null) {
            headerChips.add(chip(Icons.Type.MAP_PIN, r.getPurok(), Theme.TEAL));
        }
        headerChips.add(incomplete ? chip(Icons.Type.ALERT_CIRCLE, "Profile incomplete", Theme.WARNING)
                : chip(Icons.Type.CHECK_CIRCLE, "Profile complete", Theme.SUCCESS));
        headerChips.revalidate();
        setEditing(incomplete);
        loadPhoto(r);
        fillAccountInfo(r);
    }

    private void fillAccountInfo(Resident r) {
        UiFactory.runAsync(null, () -> context.getAuthenticationService().getAccount(resident), account -> {
            accountInfo.removeAll();
            String[][] rows = {{"User ID", String.valueOf(account.getId())}, {"Resident ID", r.getResidentCode()},
                    {"Username", account.getUsername()},
                    {"Account status", account.isActive() ? "Active" : "Inactive"},
                    {"Profile", r.isProfileCompleted() ? "Complete" : "Not yet completed"},
                    {"Date created", UiFactory.format(account.getCreatedAt())},
                    {"Last login (before this session)", UiFactory.format(resident.getLastLoginAt())}};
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
        });
    }

    private void loadPhoto(Resident r) {
        UiFactory.runAsync(null, () -> {
            byte[] data = context.getResidentService().getProfilePhoto(resident, r);
            return data == null ? new byte[0] : data;
        }, data -> {
            photo.setPhoto(data.length == 0 ? null : data);
            int percent = ResidentHomePanel.completion(r, data.length > 0);
            completionLabel.setText("Profile " + percent + "% complete");
            completionBar.setValue(percent);
        });
    }

    private void setEditing(boolean on) {
        editing = on;
        for (JComponent field : new JComponent[]{firstName, middleName, lastName, gender, birthDate, civilStatus,
                contact, email, nationality, address, purok}) {
            field.setEnabled(on);
        }
        editButton.setEnabled(!on);
        saveButton.setEnabled(on);
        cancelButton.setEnabled(on && current != null && current.isProfileCompleted());
    }

    private void updateAge() {
        try {
            LocalDate date = LocalDate.parse(birthDate.getText().trim());
            age.setText(date.isAfter(LocalDate.now()) ? "-" : Period.between(date, LocalDate.now()).getYears() + " years old");
        } catch (DateTimeParseException e) {
            age.setText("-");
        }
    }

    private void save() {
        if (!editing) {
            UiFactory.showInfo(this, "Click Edit Profile first.");
            return;
        }
        Resident input = new Resident();
        try {
            input.setFirstName(firstName.getText());
            input.setMiddleName(middleName.getText());
            input.setLastName(lastName.getText());
            input.setGender((String) gender.getSelectedItem());
            String dateText = birthDate.getText().trim();
            if (dateText.isEmpty()) {
                throw new ValidationException("Date of birth is required.");
            }
            input.setBirthDate(LocalDate.parse(dateText));
        } catch (DateTimeParseException e) {
            UiFactory.showError(this, new ValidationException("Date of birth must look like 1995-05-20."));
            return;
        } catch (RuntimeException e) {
            UiFactory.showError(this, e);
            return;
        }
        input.setCivilStatus((String) civilStatus.getSelectedItem());
        input.setContactNumber(contact.getText());
        input.setEmail(email.getText());
        input.setNationality(nationality.getText());
        input.setAddress(address.getText());
        input.setPurok((String) purok.getSelectedItem());
        boolean wasComplete = current != null && current.isProfileCompleted();
        UiFactory.runAsync(saveButton, () -> context.getResidentService().saveOwnProfile(resident, input), saved -> {
            editing = false;
            display(saved);
            shell.refreshUserName();
            UiFactory.showSuccess(this, wasComplete ? "Your profile was saved."
                    : "Thank you! Your profile is complete.\nYou can now use all barangay services.");
        });
    }

    private void cancel() {
        editing = false;
        refresh();
    }

    private void uploadPhoto() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Images (JPG, PNG, GIF)", "jpg", "jpeg", "png", "gif"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        UiFactory.runAsync(this, () -> {
            var file = context.getAttachmentService().readFile(chooser.getSelectedFile().toPath(), true);
            return context.getResidentService().setOwnProfilePhoto(resident, file);
        }, updated -> {
            loadPhoto(updated);
            shell.refreshAvatar();
            UiFactory.showSuccess(this, "Your profile picture was changed.");
        });
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}
