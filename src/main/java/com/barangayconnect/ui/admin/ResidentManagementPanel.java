package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ResidentService;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.PagedTablePanel;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.ResidentFormDialog;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.util.List;

/**
 * Admin page for managing resident records: search, add, edit,
 * activate/deactivate and delete.
 *
 * <p>Typing an exact Resident ID (for example RES-042) searches the resident
 * hash table; other text runs a partial-name database search. Results are
 * ordered with Merge Sort according to the chosen sort option.</p>
 */
public class ResidentManagementPanel extends JPanel implements DashboardShell.Refreshable {

    private final AppContext context;
    private final User admin;
    private final JTextField searchField = UiFactory.textField("Resident ID (e.g. RES-042), name or address");
    private final JComboBox<ResidentService.SortOption> sortBox =
            UiFactory.comboBox(ResidentService.SortOption.values());
    private final JButton searchButton = UiFactory.primaryButton("Search");
    private final JLabel infoLabel = UiFactory.secondaryText(" ");
    private final PagedTablePanel<Resident> table;

    public ResidentManagementPanel(AppContext context, User admin) {
        super(new BorderLayout(0, Theme.SMALL_GAP));
        this.context = context;
        this.admin = admin;
        setOpaque(false);

        searchField.setColumns(28);
        table = new PagedTablePanel<>(
                new String[]{"Resident ID", "Name", "Gender", "Age", "Address", "Contact", "Account", "Status"},
                r -> new Object[]{r.getResidentCode(), r.getFullName(), capitalize(r.getGender()),
                        r.getBirthDate() == null ? "" : r.getAge(),
                        r.getAddress(), r.getContactNumber(), r.hasAccount() ? "Yes" : "No",
                        r.isActive() ? "Active" : "Inactive"}, 50);
        table.setColumnWidths(90, 210, 70, 50, 240, 110, 70, 80);
        table.setEmptyMessage("No residents match your search.");
        table.onDoubleClick(this::edit);

        JButton addButton = UiFactory.button("+ Add Resident", UiFactory.ButtonStyle.SUCCESS);
        JButton editButton = UiFactory.secondaryButton("View / Edit");
        JButton toggleButton = UiFactory.secondaryButton("Activate / Deactivate");
        JButton deleteButton = UiFactory.button("Delete", UiFactory.ButtonStyle.DANGER);

        searchButton.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());
        sortBox.addActionListener(e -> refresh());
        addButton.addActionListener(e -> add());
        editButton.addActionListener(e -> withSelection(this::edit));
        toggleButton.addActionListener(e -> withSelection(this::toggleActive));
        deleteButton.addActionListener(e -> withSelection(this::delete));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiFactory.toolbar(searchField, searchButton, UiFactory.secondaryText("Sort by"), sortBox),
                BorderLayout.WEST);
        top.add(UiFactory.toolbar(addButton), BorderLayout.EAST);
        top.add(UiFactory.padded(infoLabel, 6, 8, 0, 0), BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(table, BorderLayout.CENTER);
        add(UiFactory.toolbar(editButton, toggleButton, deleteButton), BorderLayout.SOUTH);
        refresh();
    }

    @Override
    public void refresh() {
        String query = searchField.getText();
        ResidentService.SortOption sort = (ResidentService.SortOption) sortBox.getSelectedItem();
        long start = System.nanoTime();
        UiFactory.runAsync(searchButton, () -> context.getResidentService().search(admin, query, sort),
                (List<Resident> residents) -> {
                    table.setData(residents);
                    double ms = (System.nanoTime() - start) / 1_000_000.0;
                    boolean exactCode = ResidentService.RESIDENT_CODE.matcher(query.trim().toUpperCase()).matches();
                    infoLabel.setText(UiFactory.plural(residents.size(), String.format("%d resident(s) found in %.1f ms%s",
                            residents.size(), ms,
                            exactCode ? "  -  exact Resident ID lookup using the custom hash table (O(1) average)"
                                    : "  -  sorted with Merge Sort by " + sort)));
                });
    }

    private void withSelection(java.util.function.Consumer<Resident> action) {
        Resident selected = table.getSelected();
        if (selected == null) {
            UiFactory.showInfo(this, "Please select a resident in the table first.");
            return;
        }
        action.accept(selected);
    }

    private void add() {
        ResidentFormDialog dialog = new ResidentFormDialog(SwingUtilities.getWindowAncestor(this), context, admin, null);
        dialog.setVisible(true);
        if (dialog.getSaved() != null) {
            searchField.setText(dialog.getSaved().getResidentCode());
            refresh();
        }
    }

    private void edit(Resident resident) {
        ResidentFormDialog dialog = new ResidentFormDialog(SwingUtilities.getWindowAncestor(this),
                context, admin, resident);
        dialog.setVisible(true);
        if (dialog.getSaved() != null) {
            refresh();
        }
    }

    private void toggleActive(Resident resident) {
        boolean activate = !resident.isActive();
        String message = activate
                ? "Activate " + resident.getFullName() + "?"
                : "Deactivate " + resident.getFullName() + "?\nTheir account will not be able to log in. "
                + "Records are kept.";
        if (!UiFactory.confirm(this, message)) {
            return;
        }
        UiFactory.runAsync(this, () -> {
            context.getResidentService().setActive(admin, resident.getId(), activate);
            return activate;
        }, done -> refresh());
    }

    private void delete(Resident resident) {
        if (!UiFactory.confirm(this, "Permanently delete " + resident.getFullName() + " ("
                + resident.getResidentCode() + ")?\nThis cannot be undone.")) {
            return;
        }
        UiFactory.runAsync(this, () -> {
            context.getResidentService().deleteResident(admin, resident.getId());
            return true;
        }, done -> {
            UiFactory.showSuccess(this, "Resident deleted.");
            refresh();
        });
    }

    private static String capitalize(String value) {
        return value == null || value.isEmpty() ? "" : value.charAt(0) + value.substring(1).toLowerCase();
    }
}
