package com.barangayconnect.ui.dialogs;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ComplaintService;
import com.barangayconnect.ui.components.AttachmentPicker;
import com.barangayconnect.ui.components.ResidentLookupPanel;
import com.barangayconnect.ui.components.UiFactory;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Window;
import java.time.LocalDate;

/**
 * Complaint Submission Form (residents) and walk-in complaint recording (Admin).
 *
 * <p>Fields: category (15 categories; "Others" asks for the category), title, description,
 * location, date of incident, optional evidence photos or documents with preview, and a
 * confidential handling request. The resident confirms the summary before it is submitted.</p>
 */
public class ComplaintFormDialog {

    private final AppContext context;
    private final User user;
    private final Component parent;
    private Complaint saved;

    public ComplaintFormDialog(Window owner, AppContext context, User user) {
        this.parent = owner;
        this.context = context;
        this.user = user;
    }

    /** Shows the form; kept as setVisible(true) for compatibility with the existing screens. */
    public void setVisible(boolean visible) {
        if (!visible) {
            return;
        }
        FormDialog form = new FormDialog(parent, "File a Complaint", user.isAdmin()
                ? "Record a walk-in complaint" : "Complaint details");
        ResidentLookupPanel lookup = null;
        JComboBox<PriorityLevel> priority = null;
        if (user.isAdmin()) {
            lookup = form.row("Resident ID", true, new ResidentLookupPanel(context, user));
            priority = form.combo("Priority", true, PriorityLevel.NORMAL, PriorityLevel.values());
        }
        JComboBox<String> category = form.choose("Complaint category", true, ComplaintService.CATEGORIES, null);
        JTextField other = form.text("Category (please specify)", true, "Required when Others is chosen", null);
        other.setEnabled(false);
        category.addActionListener(e -> other.setEnabled(ComplaintService.OTHERS.equals(category.getSelectedItem())));
        JTextField title = form.text("Complaint title", true, "Short summary, e.g. Loud videoke every night", null);
        JTextArea description = form.area("Incident description", true, 5, null);
        JTextField location = form.text("Location of incident", true, "Street, purok or landmark", null);
        JTextField date = form.date("Date of incident", true, LocalDate.now());
        AttachmentPicker evidence = form.files("Supporting evidence (optional)", context.getAttachmentService(),
                false, 3);
        JCheckBox confidential = form.check("Request confidential handling (only authorized barangay staff "
                + "may open the details)", false);
        form.note("Fields marked with <font color='#C94C4C'>*</font> are required. Your complaint starts as "
                + "<b>Pending</b>; you will be notified of every status change.");

        ResidentLookupPanel residentLookup = lookup;
        JComboBox<PriorityLevel> priorityBox = priority;
        Complaint input = new Complaint();
        form.confirmFirst(() -> {
            fill(input, residentLookup, priorityBox, category, other, title, description, location, date, confidential);
            return "Submit this complaint?\n\nCategory: " + input.getDisplayCategory() + "\nTitle: " + input.getSubject()
                    + "\nLocation: " + input.getLocation() + "\nDate of incident: " + input.getIncidentDate()
                    + "\nEvidence files: " + evidence.getFiles().size()
                    + "\nConfidential handling: " + (input.isConfidential() ? "Yes" : "No");
        });
        form.onSubmit("Submit Complaint", () -> context.getComplaintService().submit(user, input, evidence.getFiles()),
                result -> {
                    saved = result;
                    UiFactory.showSuccess(parent, "Your complaint was submitted.\nReference number: "
                            + result.getComplaintCode() + "\nStatus: " + result.getStatus());
                });
        form.open(680, user.isAdmin() ? 760 : 700);
    }

    private static void fill(Complaint input, ResidentLookupPanel lookup, JComboBox<PriorityLevel> priority,
                             JComboBox<String> category, JTextField other, JTextField title, JTextArea description,
                             JTextField location, JTextField date, JCheckBox confidential) {
        if (lookup != null) {
            if (lookup.getSelected() == null) {
                throw new ValidationException("Please find an active resident by Resident ID first.");
            }
            input.setResidentId(lookup.getSelected().getId());
            input.setPriority((PriorityLevel) priority.getSelectedItem());
        }
        input.setCategory((String) category.getSelectedItem());
        input.setCategoryOther(other.isEnabled() ? other.getText().trim() : null);
        if (ComplaintService.OTHERS.equals(input.getCategory()) && other.getText().isBlank()) {
            throw new ValidationException("Please specify the complaint category.");
        }
        input.setSubject(title.getText().trim());
        input.setDescription(description.getText().trim());
        input.setLocation(location.getText().trim());
        input.setIncidentDate(FormDialog.parseDate(date, "Date of incident", true));
        input.setConfidential(confidential.isSelected());
        if (input.getSubject().isEmpty() || input.getDescription().isEmpty() || input.getLocation().isEmpty()) {
            throw new ValidationException("Please fill in the title, description and location.");
        }
    }

    /** @return the saved complaint, or {@code null} if the dialog was cancelled */
    public Complaint getSaved() {
        return saved;
    }
}
