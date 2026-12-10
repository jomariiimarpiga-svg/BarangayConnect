package com.barangayconnect.ui.admin;

import com.barangayconnect.ui.components.Theme;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Labels and colors of the Overview's Recent Activities timeline (from real audit actions). */
class AdminOverviewTextTest {

    @Test
    void auditActionsGetReadableLabels() {
        assertEquals("Signed in", AdminHomePanel.describeAction("LOGIN"));
        assertEquals("Signed out", AdminHomePanel.describeAction("LOGOUT"));
        assertEquals("Emergency report created", AdminHomePanel.describeAction("EMERGENCY_CREATE"));
        assertEquals("Profile updated", AdminHomePanel.describeAction("PROFILE_UPDATE"));
        assertEquals("Complaint status updated", AdminHomePanel.describeAction("COMPLAINT_STATUS"));
        assertEquals("Lost and found report created", AdminHomePanel.describeAction("LOST_FOUND_CREATE"));
        assertEquals("Something new", AdminHomePanel.describeAction("SOMETHING_NEW"));
        assertEquals("Activity", AdminHomePanel.describeAction(null));
    }

    @Test
    void timelineColorsFollowTheKindOfAction() {
        assertEquals(Theme.SUCCESS, AdminHomePanel.actionColor("LOGIN"));
        assertEquals(Theme.GRAY_400, AdminHomePanel.actionColor("LOGOUT"));
        assertEquals(Theme.DANGER, AdminHomePanel.actionColor("EMERGENCY_CREATE"));
        assertEquals(Theme.DANGER, AdminHomePanel.actionColor("LOGIN_FAILED"));
        assertEquals(Theme.WARNING, AdminHomePanel.actionColor("REQUEST_STATUS"));
        assertEquals(Theme.PRIMARY, AdminHomePanel.actionColor("PROFILE_UPDATE"));
    }

    @Test
    void dashboardPerformanceRatesUseOneDecimalAndStayWithinValidBounds() {
        assertEquals(65.7, AdminHomePanel.percentage(526, 801), 0.05);
        assertEquals(79.7, AdminHomePanel.percentage(717, 900), 0.05);
        assertEquals(0.0, AdminHomePanel.percentage(0, 0));
        assertEquals(100.0, AdminHomePanel.percentage(4, 3));
        assertEquals(0.0, AdminHomePanel.percentage(-1, 3));
    }
}
