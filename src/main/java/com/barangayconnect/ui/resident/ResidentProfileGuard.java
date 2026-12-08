package com.barangayconnect.ui.resident;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.model.User;
import com.barangayconnect.service.ResidentService;
import com.barangayconnect.ui.components.UiFactory;

import java.awt.Component;

/**
 * Checks, before a complaint or request form opens, that a newly registered resident
 * has completed the profile. This saves the resident from filling in a whole form that
 * would be refused on submit. (The services check the same rule again when saving.)
 */
final class ResidentProfileGuard {

    private ResidentProfileGuard() {
    }

    /**
     * @return {@code true} if the form may open; otherwise a message is shown and {@code false} returned
     */
    static boolean ready(Component parent, AppContext context, User resident) {
        try {
            if (context.getResidentService().isOwnProfileComplete(resident)) {
                return true;
            }
            UiFactory.showInfo(parent, ResidentService.PROFILE_REQUIRED);
        } catch (RuntimeException e) {
            UiFactory.showError(parent, e);
        }
        return false;
    }
}
