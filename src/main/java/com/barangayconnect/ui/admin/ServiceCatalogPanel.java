package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.ServiceType;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;

import javax.swing.JCheckBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.math.BigDecimal;

/**
 * Services tab of Service Request Management: the Admin manages the services residents can
 * request, with their requirements, fee and processing time, and can take a service offline.
 */
public class ServiceCatalogPanel extends ListPage<ServiceType> {

    public ServiceCatalogPanel(AppContext context, User admin) {
        super(new String[]{"Service", "Requirements", "Fee", "Processing", "Available"},
                s -> new Object[]{s.name(), s.requirements() == null ? "Not set" : s.requirements(), s.feeText(),
                        s.processingText(), s.active() ? "Active" : "Inactive"}, 30);
        command("+ Add Service", UiFactory.ButtonStyle.SUCCESS, () -> edit(context, admin, null));
        action("Edit Service", UiFactory.ButtonStyle.PRIMARY, s -> edit(context, admin, s));
        onOpen(s -> edit(context, admin, s));
        columns(220, 360, 150, 150, 90);
        emptyMessage("No services yet. Add the services the barangay offers.");
        load(() -> context.getServiceRequestService().listAllServices(admin));
    }

    private void edit(AppContext context, User admin, ServiceType s) {
        FormDialog form = new FormDialog(this, s == null ? "Add Service" : "Edit Service",
                s == null ? "New barangay service" : s.name());
        JTextField name = form.text("Service name", true, "e.g. Barangay Clearance", s == null ? null : s.name());
        JTextArea description = form.area("Description", false, 2, s == null ? null : s.description());
        JTextArea requirements = form.area("Requirements", false, 3, s == null ? null : s.requirements());
        JTextField fee = form.text("Fee in PHP (blank = not set, 0 = free)", false, "e.g. 50.00",
                s == null || s.fee() == null ? null : s.fee().toPlainString());
        JTextField days = form.text("Processing time in working days (blank = not set)", false, "1 to 60",
                s == null || s.processingDays() == null ? null : String.valueOf(s.processingDays()));
        JCheckBox active = form.check("Available for requests", s == null || s.active());
        form.note("Residents see the requirements, fee and processing time when they request the service. "
                + "Deactivate a service instead of deleting it, so past requests keep their history.");
        form.onSubmit("Save Service", () -> context.getServiceRequestService().saveService(admin, new ServiceType(
                s == null ? 0 : s.id(), name.getText(), description.getText(), requirements.getText(),
                parseFee(fee.getText()), parseDays(days.getText()), active.isSelected())), saved -> refresh());
        form.open(620, 560);
    }

    private static BigDecimal parseFee(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(text.trim().replace(",", "")).setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new ValidationException("Fee must be a number such as 50 or 50.00.");
        }
    }

    private static Integer parseDays(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Processing time must be a whole number of days.");
        }
    }
}
