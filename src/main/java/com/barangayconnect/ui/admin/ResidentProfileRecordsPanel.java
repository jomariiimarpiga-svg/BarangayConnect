package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ResidentService;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.RecordDetailsDialog;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Resident Profile Records: the complete profile of every resident (with picture, purok and
 * nationality), filterable by purok and by profile completion, to follow up residents who have
 * not completed their profile yet.
 */
public class ResidentProfileRecordsPanel extends ListPage<Resident>
        implements DashboardShell.DashboardFilterable {

    private static final String COMPLETE = "Complete";
    private static final String INCOMPLETE = "Incomplete";
    private final JComboBox<Object> profileFilter;
    private final JPanel dashboardFilterBanner = new JPanel(new BorderLayout());
    private final JLabel dashboardFilterText = UiFactory.secondaryText(" ");
    private final JButton clearDashboardFilter = UiFactory.linkButton("Clear dashboard filter");

    public ResidentProfileRecordsPanel(AppContext context, User admin) {
        this(context, admin, null);
    }

    public ResidentProfileRecordsPanel(AppContext context, User admin, String initialFilter) {
        super(new String[]{"Resident ID", "Name", "Purok", "Nationality", "Age", "Contact", "Account", "Profile"},
                r -> new Object[]{r.getResidentCode(), r.getFullName(), r.getPurok(), r.getNationality(),
                        r.getBirthDate() == null ? "" : r.getAge(), r.getContactNumber(), r.hasAccount() ? "Yes" : "No",
                        r.isProfileCompleted() && r.hasName() ? COMPLETE : INCOMPLETE}, 50);
        JTextField search = search("Name or Resident ID");
        JComboBox<Object> purok = filter("Purok", ResidentService.PUROKS.toArray());
        profileFilter = filter("Profile", COMPLETE, INCOMPLETE);
        dashboardFilterBanner.setOpaque(false);
        dashboardFilterBanner.add(dashboardFilterText, BorderLayout.CENTER);
        dashboardFilterBanner.add(clearDashboardFilter, BorderLayout.EAST);
        dashboardFilterBanner.setVisible(false);
        clearDashboardFilter.addActionListener(e -> {
            applyDashboardFilter(null);
            refresh();
        });
        header(dashboardFilterBanner);
        action("View Profile", UiFactory.ButtonStyle.PRIMARY, r -> view(context, admin, r));
        onOpen(r -> view(context, admin, r));
        columns(100, 230, 90, 110, 60, 120, 80, 100);
        emptyMessage("No residents match the filters.");
        infoText(list -> UiFactory.plural(list.size(), list.size() + " resident(s), ") + list.stream().filter(r -> !r.isProfileCompleted()).count()
                + " with incomplete profile");
        applyDashboardFilter(initialFilter);
        load(() -> context.getResidentService().search(admin, search.getText(), ResidentService.SortOption.CODE).stream()
                .filter(r -> value(purok) == null || value(purok).equals(r.getPurok()))
                .filter(r -> value(profileFilter) == null
                        || (COMPLETE.equals(value(profileFilter)) == (r.isProfileCompleted() && r.hasName())))
                .toList());
    }

    @Override
    public void applyDashboardFilter(String filter) {
        boolean incomplete = "incomplete-profiles".equals(filter);
        updateFilters(() -> profileFilter.setSelectedItem(incomplete ? INCOMPLETE : ListPage.ALL));
        dashboardFilterText.setText(incomplete ? "Dashboard filter: Incomplete resident profiles" : " ");
        dashboardFilterBanner.setVisible(incomplete);
        revalidate();
    }

    private void view(AppContext context, User admin, Resident r) {
        UiFactory.runAsync(this, () -> {
            byte[] photo = context.getResidentService().getProfilePhoto(admin, r);
            return photo == null ? new byte[0] : photo;
        }, photo -> {
            Map<String, String> f = new LinkedHashMap<>();
            f.put("Resident ID", r.getResidentCode());
            f.put("Name", r.getFullName());
            f.put("Gender", r.getGender());
            f.put("Date of birth", r.getBirthDate() == null ? "-" : r.getBirthDate() + " (age " + r.getAge() + ")");
            f.put("Civil status", r.getCivilStatus());
            f.put("Nationality", r.getNationality());
            f.put("Address", r.getAddress());
            f.put("Purok", r.getPurok());
            f.put("Contact number", r.getContactNumber());
            f.put("Email", r.getEmail());
            f.put("Login account", r.hasAccount() ? "Yes" : "No (walk-in record)");
            f.put("Profile", r.isProfileCompleted() ? "Complete" : "Not yet completed");
            f.put("Record status", r.isActive() ? "Active" : "Inactive");
            f.put("Registered", UiFactory.format(r.getCreatedAt()));
            JLabel picture = new JLabel(photo.length == 0 ? null : AttachmentPicker.thumbnail(photo, 160));
            if (picture.getIcon() == null) {
                picture.setText("No profile picture uploaded.");
            }
            RecordDetailsDialog.of(SwingUtilities.getWindowAncestor(this), "Resident Profile " + r.getResidentCode(), f,
                    context.getAuditService().getHistory("RESIDENT", r.getResidentCode()),
                    new RecordDetailsDialog.Section("Profile picture", picture)).setVisible(true);
        });
    }
}
