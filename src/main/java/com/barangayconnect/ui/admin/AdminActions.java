package com.barangayconnect.ui.admin;

import com.barangayconnect.model.WorkflowStatus;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.dialogs.StatusUpdateDialog;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/** Shared Admin actions used by the management pages. */
final class AdminActions {

    private AdminActions() {
    }

    /**
     * Offers only the statuses the current status may change to, asks for remarks (required by the
     * service for rejections and cancellations) and saves the change through the module's service.
     */
    static <S extends WorkflowStatus, R> void changeStatus(Component parent, String code, S current, String remarks,
                                                           BiFunction<S, String, R> save, Consumer<R> after) {
        @SuppressWarnings("unchecked")
        List<S> allowed = (List<S>) current.next();
        if (allowed.isEmpty()) {
            UiFactory.showInfo(parent, code + " is " + current + " and can no longer be changed.");
            return;
        }
        StatusUpdateDialog<S> dialog = new StatusUpdateDialog<>(SwingUtilities.getWindowAncestor(parent), code,
                current, allowed, remarks);
        dialog.setVisible(true);
        S chosen = dialog.getChosenStatus();
        if (chosen != null) {
            UiFactory.runAsync(parent, () -> save.apply(chosen, dialog.getChosenRemarks()), result -> {
                UiFactory.showSuccess(parent, code + " is now " + chosen + ". The resident has been notified.");
                after.accept(result);
            });
        }
    }
}
