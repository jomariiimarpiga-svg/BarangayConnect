package com.barangayconnect.ui.dialogs;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.ServiceType;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.ResidentLookupPanel;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Window;
import java.util.List;

/**
 * Service request form: the resident chooses one of the services the barangay offers (with its
 * requirements, fee and processing time), states the purpose and may attach supporting documents.
 * The Admin uses the same form to record a walk-in request.
 */
public class ServiceRequestFormDialog {

    private final AppContext context;
    private final User user;
    private final Component parent;
    private ServiceType preselected;
    private ServiceRequest saved;

    public ServiceRequestFormDialog(Window owner, AppContext context, User user) {
        this.parent = owner;
        this.context = context;
        this.user = user;
    }

    /** Opens the form with this service already chosen. */
    public ServiceRequestFormDialog preselect(ServiceType service) {
        this.preselected = service;
        return this;
    }

    public void setVisible(boolean visible) {
        if (!visible) {
            return;
        }
        List<ServiceType> services = context.getServiceRequestService().listAvailableServices(user);
        if (services.isEmpty()) {
            UiFactory.showInfo(parent, "No services are available for requests at the moment.");
            return;
        }
        FormDialog form = new FormDialog(parent, "Request a Service",
                user.isAdmin() ? "Record a walk-in service request" : "Service request");
        ResidentLookupPanel lookup = user.isAdmin() ? form.row("Resident ID", true,
                new ResidentLookupPanel(context, user)) : null;
        JComboBox<ServiceType> service = form.choose("Service", true, services,
                preselected == null ? null : services.stream().filter(s -> s.id() == preselected.id()).findFirst()
                        .orElse(null));
        JLabel info = form.note("");
        Runnable showInfo = () -> {
            ServiceType s = (ServiceType) service.getSelectedItem();
            info.setText("<html><div style='width:420px'>" + (s == null ? "" : (s.description() == null ? ""
                    : s.description() + "<br>") + "<b>Requirements:</b> " + (s.requirements() == null
                    ? "To be confirmed by the barangay office" : s.requirements()) + "<br><b>Fee:</b> " + s.feeText()
                    + "&nbsp;&nbsp;&nbsp;<b>Processing:</b> " + s.processingText()) + "</div></html>");
        };
        service.addActionListener(e -> showInfo.run());
        showInfo.run();
        JTextField purpose = form.text("Purpose", true, "e.g. Employment requirement", null);
        JTextArea details = form.area("Additional information", false, 3, null);
        AttachmentPicker documents = form.files("Supporting documents (optional)", context.getAttachmentService(),
                false, 3);
        form.note("Requests are processed in the order they are received. You can follow the status in "
                + "Request Service and My Activities.");

        ServiceRequest input = new ServiceRequest();
        form.confirmFirst(() -> {
            if (lookup != null) {
                if (lookup.getSelected() == null) {
                    throw new ValidationException("Please find an active resident by Resident ID first.");
                }
                input.setResidentId(lookup.getSelected().getId());
            }
            ServiceType chosen = (ServiceType) service.getSelectedItem();
            input.setRequestType(chosen == null ? null : chosen.name());
            input.setPurpose(purpose.getText());
            input.setDetails(details.getText());
            if (purpose.getText().isBlank()) {
                throw new ValidationException("Purpose is required.");
            }
            return "Submit a request for " + input.getRequestType() + "?\nPurpose: " + input.getPurpose().trim()
                    + "\nDocuments: " + documents.getFiles().size();
        });
        form.onSubmit("Submit Request", () -> context.getServiceRequestService().submit(user, input,
                documents.getFiles()), result -> {
            saved = result;
            UiFactory.showSuccess(parent, "Your request was submitted.\nReference number: " + result.getRequestCode()
                    + "\nStatus: " + result.getStatus());
        });
        form.open(680, user.isAdmin() ? 660 : 620);
    }

    /** @return the saved request, or {@code null} if the dialog was cancelled */
    public ServiceRequest getSaved() {
        return saved;
    }
}
