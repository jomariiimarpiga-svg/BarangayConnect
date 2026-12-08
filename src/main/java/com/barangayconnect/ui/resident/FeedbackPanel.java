package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Feedback;
import com.barangayconnect.model.FeedbackStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Feedback and Suggestions: submit feedback, suggestions, service experiences and general
 * concerns, and follow your own submissions. Other residents never see them.
 */
public class FeedbackPanel extends ListPage<Feedback> {

    private static final String NO_RATING = "No rating";

    public FeedbackPanel(AppContext context, User resident) {
        super(new String[]{"Feedback No.", "Type", "Subject", "Rating", "Status", "Submitted"},
                f -> new Object[]{f.code(), f.type(), f.subject(), f.rating() == null ? "-" : f.rating() + " / 5",
                        f.status(), f.submittedAt()}, 25);
        JComboBox<Object> status = filter("Status", (Object[]) FeedbackStatus.values());
        command("+ Submit Feedback", UiFactory.ButtonStyle.SUCCESS, () -> submit(context, resident));
        action("View Details", UiFactory.ButtonStyle.SECONDARY,
                f -> RecordViewer.feedback(this, context, resident, f.id()));
        onOpen(f -> RecordViewer.feedback(this, context, resident, f.id()));
        columns(110, 170, 330, 80, 110, 130);
        emptyMessage("You have not submitted any feedback.");
        load(() -> context.getFeedbackService().listMine(resident, value(status), null));
    }

    private void submit(AppContext context, User resident) {
        if (!ResidentProfileGuard.ready(this, context, resident)) {
            return;
        }
        FormDialog form = new FormDialog(this, "Feedback and Suggestions", "Tell the barangay what you think");
        JComboBox<Feedback.Type> type = form.combo("Type", true, Feedback.Type.FEEDBACK, Feedback.Type.values());
        JTextField subject = form.text("Subject", true, "Short summary", null);
        JTextArea message = form.area("Message", true, 5, null);
        JComboBox<Object> rating = form.combo("Rating", false, NO_RATING, NO_RATING, 5, 4, 3, 2, 1);
        form.note("A rating (1 = poor, 5 = excellent) is required for a service experience. Only you and the "
                + "barangay office can see your submission.");
        form.confirmFirst(() -> "Submit this " + type.getSelectedItem().toString().toLowerCase() + "?");
        form.onSubmit("Submit", () -> context.getFeedbackService().submit(resident, (Feedback.Type) type.getSelectedItem(),
                subject.getText(), message.getText(), rating.getSelectedItem() instanceof Integer i ? i : null), saved -> {
            UiFactory.showSuccess(this, "Thank you! Your submission was received.\nReference number: " + saved.code());
            refresh();
        });
        form.open(620, 540);
    }
}
