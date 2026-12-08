package com.barangayconnect.ui.components;

import com.barangayconnect.model.Resident;
import com.barangayconnect.service.ResidentService;
import com.barangayconnect.validation.InputValidator;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;

/**
 * The personal-information form for a resident (name, birth date, gender,
 * civil status, address and contact details).
 *
 * <p>It is shared by the self-registration screen and the Admin's add/edit
 * resident dialog, so both forms always have the same fields and rules.
 * Full validation happens in {@code ResidentService}; this panel only converts
 * the typed text into a {@link Resident} object.</p>
 */
public class ResidentFieldsPanel extends JPanel {

    private final JTextField firstName = UiFactory.textField("e.g. Juan");
    private final JTextField middleName = UiFactory.textField("Optional");
    private final JTextField lastName = UiFactory.textField("e.g. Dela Cruz");
    private final JTextField birthDate = UiFactory.dateField();
    private final JComboBox<String> gender = UiFactory.comboBox(ResidentService.GENDERS.toArray(new String[0]));
    private final JComboBox<String> civilStatus =
            UiFactory.comboBox(ResidentService.CIVIL_STATUSES.toArray(new String[0]));
    private final JTextField address = UiFactory.textField("House no., street, purok");
    private final JTextField contactNumber = UiFactory.textField("09XXXXXXXXX (optional)");
    private final JTextField email = UiFactory.textField("Optional");
    private final JTextField nationality = UiFactory.textField("e.g. Filipino");
    private final JComboBox<String> purok = UiFactory.comboBox(ResidentService.PUROKS.toArray(new String[0]));

    public ResidentFieldsPanel() {
        super(new BorderLayout());
        setOpaque(false);
        // Stored values are MALE/FEMALE/OTHER; show them as Male/Female/Other.
        gender.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                                                                   int index, boolean selected, boolean focused) {
                String text = value == null ? "" : value.toString().charAt(0) + value.toString().substring(1).toLowerCase();
                return super.getListCellRendererComponent(list, text, index, selected, focused);
            }
        });
        JPanel grid = UiFactory.formGrid();
        UiFactory.addField(grid, 0, 0, 1, UiFactory.formLabel("First name", true), firstName);
        UiFactory.addField(grid, 0, 1, 1, UiFactory.formLabel("Middle name", false), middleName);
        UiFactory.addField(grid, 1, 0, 1, UiFactory.formLabel("Last name", true), lastName);
        UiFactory.addField(grid, 1, 1, 1, UiFactory.formLabel("Birth date", true), birthDate);
        UiFactory.addField(grid, 2, 0, 1, UiFactory.formLabel("Gender", true), gender);
        UiFactory.addField(grid, 2, 1, 1, UiFactory.formLabel("Civil status", true), civilStatus);
        UiFactory.addField(grid, 3, 0, 1, UiFactory.formLabel("Address", true), address);
        UiFactory.addField(grid, 3, 1, 1, UiFactory.formLabel("Purok", true), purok);
        UiFactory.addField(grid, 5, 0, 1, UiFactory.formLabel("Nationality", true), nationality);
        UiFactory.addField(grid, 4, 0, 1, UiFactory.formLabel("Contact number", false), contactNumber);
        UiFactory.addField(grid, 4, 1, 1, UiFactory.formLabel("Email", false), email);
        add(grid);
    }

    /**
     * Builds a resident from the typed values. Only the date format is checked
     * here; every other rule is checked by the service.
     *
     * @return a new resident object with the form values
     */
    public Resident toResident() {
        Resident r = new Resident();
        r.setFirstName(firstName.getText());
        r.setMiddleName(middleName.getText());
        r.setLastName(lastName.getText());
        r.setBirthDate(InputValidator.requireDate(birthDate.getText(), "Birth date"));
        r.setGender((String) gender.getSelectedItem());
        r.setCivilStatus((String) civilStatus.getSelectedItem());
        r.setAddress(address.getText());
        r.setContactNumber(contactNumber.getText());
        r.setEmail(email.getText());
        r.setNationality(nationality.getText());
        r.setPurok((String) purok.getSelectedItem());
        return r;
    }

    /** Fills the form with an existing resident's details (for editing). */
    public void fill(Resident r) {
        firstName.setText(r.getFirstName());
        middleName.setText(r.getMiddleName() == null ? "" : r.getMiddleName());
        lastName.setText(r.getLastName());
        birthDate.setText(r.getBirthDate() == null ? "" : r.getBirthDate().toString());
        gender.setSelectedItem(r.getGender());
        civilStatus.setSelectedItem(r.getCivilStatus());
        address.setText(r.getAddress());
        contactNumber.setText(r.getContactNumber() == null ? "" : r.getContactNumber());
        email.setText(r.getEmail() == null ? "" : r.getEmail());
        nationality.setText(r.getNationality() == null ? "" : r.getNationality());
        if (r.getPurok() != null) {
            purok.setSelectedItem(r.getPurok());
        }
    }
}
