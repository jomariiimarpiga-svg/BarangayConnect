package com.barangayconnect.ui.dialogs;

import com.barangayconnect.ui.components.UiFactory;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Window;
import java.util.List;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.Icons;

/**
 * Admin dialog for choosing a new status and entering remarks.
 * Works for both complaint and request statuses (any enum type).
 *
 * <p>Only the statuses allowed by the business rules are offered; the service
 * checks the rule again when saving.</p>
 *
 * @param <S> the status enum type
 */
public class StatusUpdateDialog<S> extends JDialog {

    private final JComboBox<S> statusBox = new JComboBox<>();
    private final JTextArea remarks = UiFactory.textArea(4);
    private S chosenStatus;
    private String chosenRemarks;

    /**
     * @param recordCode     the record reference shown in the title
     * @param currentStatus  the record's current status
     * @param allowedStatuses statuses the record may change to
     * @param currentRemarks existing remarks to show for editing
     */
    public StatusUpdateDialog(Window owner, String recordCode, S currentStatus,
                              List<S> allowedStatuses, String currentRemarks) {
        super(owner, "Update Status - " + recordCode, ModalityType.APPLICATION_MODAL);
        allowedStatuses.forEach(statusBox::addItem);
        remarks.setText(currentRemarks == null ? "" : currentRemarks);

        JPanel body = UiFactory.dialogBody();
        body.add(UiFactory.dialogHeader(Icons.Type.REFRESH,
                Theme.PRIMARY, "Update status of " + recordCode,
                "Current status: " + currentStatus), BorderLayout.NORTH);
        JPanel grid = UiFactory.formGrid();
        UiFactory.addField(grid, 0, 0, 1, UiFactory.formLabel("New status", true), statusBox);
        UiFactory.addField(grid, 1, 0, 1, UiFactory.formLabel("Remarks (required when rejecting)", false),
                UiFactory.scrollArea(remarks));
        body.add(grid, BorderLayout.CENTER);

        JButton cancel = UiFactory.secondaryButton("Cancel");
        cancel.addActionListener(e -> dispose());
        JButton save = UiFactory.primaryButton("Update");
        save.addActionListener(e -> {
            @SuppressWarnings("unchecked")
            S selected = (S) statusBox.getSelectedItem();
            chosenStatus = selected;
            chosenRemarks = remarks.getText();
            dispose();
        });

        setLayout(new BorderLayout());
        add(body, BorderLayout.CENTER);
        add(UiFactory.dialogFooter(cancel, save), BorderLayout.SOUTH);
        setSize(480, 400);
        setLocationRelativeTo(owner);
    }

    /** @return the selected status, or {@code null} if the dialog was cancelled */
    public S getChosenStatus() {
        return chosenStatus;
    }

    public String getChosenRemarks() {
        return chosenRemarks;
    }
}
