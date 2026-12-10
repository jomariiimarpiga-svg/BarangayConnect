package com.barangayconnect.ui.admin;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.Feedback;
import com.barangayconnect.model.FeedbackStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.ui.components.DashboardShell;
import com.barangayconnect.service.FeedbackService;
import com.barangayconnect.ui.components.ListPage;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.FormDialog;
import com.barangayconnect.ui.dialogs.RecordViewer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Feedback and Suggestions: review submissions, file them under a category, keep internal notes
 * (never shown to residents) and update the handling status.
 */
public class FeedbackManagementPanel extends ListPage<Feedback> implements DashboardShell.DashboardFilterable {

    private static final String NONE = "(Not categorised)";
    private final JPanel dashboardFilterBanner = new JPanel(new BorderLayout());
    private final JLabel dashboardFilterText = UiFactory.secondaryText(" ");
    private final JButton clearDashboardFilter = UiFactory.linkButton("Clear dashboard filter");
    private final JComboBox<Object> statusFilter;
    private boolean reviewOnly;

    public FeedbackManagementPanel(AppContext context, User admin) {
        this(context, admin, null);
    }

    public FeedbackManagementPanel(AppContext context, User admin, String initialFilter) {
        super(new String[]{"Feedback No.", "Type", "Category", "Subject", "Rating", "Resident", "Status", "Submitted"},
                f -> new Object[]{f.code(), f.type(), f.category() == null ? "-" : f.category(), f.subject(),
                        f.rating() == null ? "-" : f.rating() + " / 5", f.residentName(), f.status(), f.submittedAt()}, 40);
        JTextField search = search("Feedback No., subject or text");
        JComboBox<Object> type = filter("Type", (Object[]) Feedback.Type.values());
        JComboBox<Object> category = filter("Category", FeedbackService.CATEGORIES.toArray());
        statusFilter = filter("Status", (Object[]) FeedbackStatus.values());
        dashboardFilterBanner.setOpaque(false);
        dashboardFilterBanner.add(dashboardFilterText, BorderLayout.CENTER);
        dashboardFilterBanner.add(clearDashboardFilter, BorderLayout.EAST);
        dashboardFilterBanner.setVisible(false);
        clearDashboardFilter.addActionListener(e -> {
            applyDashboardFilter(null);
            refresh();
        });
        header(dashboardFilterBanner);
        action("View Details", UiFactory.ButtonStyle.SECONDARY, f -> RecordViewer.feedback(this, context, admin, f.id()));
        action("Review / Update", UiFactory.ButtonStyle.PRIMARY, f -> review(context, admin, f));
        onOpen(f -> RecordViewer.feedback(this, context, admin, f.id()));
        columns(105, 150, 140, 230, 70, 150, 100, 130);
        emptyMessage("No feedback matches the filters.");
        applyDashboardFilter(initialFilter);
        load(() -> {
            List<Feedback> feedback = context.getFeedbackService().listAll(admin, value(type), value(statusFilter),
                    value(category), search.getText(), null, null);
            return reviewOnly ? feedback.stream().filter(item -> item.status() == FeedbackStatus.NEW
                    || item.status() == FeedbackStatus.IN_REVIEW).toList() : feedback;
        });
    }

    @Override
    public void applyDashboardFilter(String filter) {
        reviewOnly = "feedback-review".equals(filter);
        updateFilters(() -> {
            if (!reviewOnly) {
                statusFilter.setSelectedIndex(0);
            }
        });
        dashboardFilterText.setText(reviewOnly ? "Dashboard filter: Feedback needing review" : " ");
        dashboardFilterBanner.setVisible(reviewOnly);
        revalidate();
    }

    private void review(AppContext context, User admin, Feedback f) {
        FormDialog form = new FormDialog(this, "Review " + f.code(), f.type() + ": " + f.subject());
        form.note("<b>Message:</b> " + escape(f.message()));
        List<FeedbackStatus> statuses = new ArrayList<>();
        statuses.add(f.status());
        statuses.addAll(f.status().next());
        JComboBox<FeedbackStatus> status = form.choose("Handling status", true, statuses, f.status());
        List<String> categories = new ArrayList<>();
        categories.add(NONE);
        categories.addAll(FeedbackService.CATEGORIES);
        JComboBox<String> category = form.choose("Category", false, categories, f.category() == null ? NONE : f.category());
        JTextArea notes = form.area("Internal notes (Admin only)", false, 4, f.internalNotes());
        form.onSubmit("Save", () -> context.getFeedbackService().updateHandling(admin, f.id(),
                (FeedbackStatus) status.getSelectedItem(), NONE.equals(category.getSelectedItem()) ? null
                        : (String) category.getSelectedItem(), notes.getText()), saved -> refresh());
        form.open(620, 520);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }
}
