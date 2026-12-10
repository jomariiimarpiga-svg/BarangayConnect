package com.barangayconnect.ui;

import com.barangayconnect.model.AppointmentStatus;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.EmergencyStatus;
import com.barangayconnect.model.EventStatus;
import com.barangayconnect.model.FeedbackStatus;
import com.barangayconnect.model.LostFoundStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.PublicationStatus;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.Resident;
import com.barangayconnect.ui.components.Avatar;
import com.barangayconnect.ui.components.Charts;
import com.barangayconnect.ui.components.Icons;
import com.barangayconnect.ui.components.Theme;
import com.barangayconnect.ui.components.UiFactory;
import com.barangayconnect.ui.resident.ResidentHomePanel;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks of the design system's own logic (no window is opened): every status has a badge
 * color, initials, profile completion, chart data, relative times and dialog icons.
 */
class DesignSystemTest {

    @Test
    void everyWorkflowStatusAndPriorityHasABadgeColor() {
        List<Enum<?>> values = new ArrayList<>();
        values.addAll(List.of(ComplaintStatus.values()));
        values.addAll(List.of(RequestStatus.values()));
        values.addAll(List.of(AppointmentStatus.values()));
        values.addAll(List.of(EmergencyStatus.values()));
        values.addAll(List.of(EventStatus.values()));
        values.addAll(List.of(FeedbackStatus.values()));
        values.addAll(List.of(LostFoundStatus.values()));
        values.addAll(List.of(PublicationStatus.values()));
        values.addAll(List.of(PriorityLevel.values()));
        for (Enum<?> value : values) {
            assertNotNull(UiFactory.badgeColor(value.toString()),
                    "No badge color for " + value.getDeclaringClass().getSimpleName() + "." + value + " (\"" + value + "\")");
        }
        assertEquals(Theme.SUCCESS, UiFactory.badgeColor("Resolved"));
        assertEquals(Theme.DANGER, UiFactory.badgeColor("rejected"), "lookup ignores case");
        assertEquals(null, UiFactory.badgeColor("Water Supply"), "ordinary text is not a status");
    }

    @Test
    void initialsUseFirstAndLastName() {
        assertEquals("TD", Avatar.initialsOf("Domingo, Teresa Diaz"));
        assertEquals("BS", Avatar.initialsOf("Barangay Secretary"));
        assertEquals("L", Avatar.initialsOf("liza.santos"));
        assertEquals("?", Avatar.initialsOf(null));
        assertEquals("?", Avatar.initialsOf("  "));
    }

    @Test
    void profileCompletionIsCountedFromTheRecord() {
        Resident empty = new Resident();
        assertEquals(0, ResidentHomePanel.completion(empty, false));

        Resident required = new Resident();
        required.setFirstName("Liza");
        required.setLastName("Santos");
        required.setBirthDate(LocalDate.of(1998, 4, 12));
        required.setGender("FEMALE");
        required.setCivilStatus("Single");
        required.setContactNumber("09181234567");
        required.setAddress("45 Rizal St.");
        required.setPurok("Purok 4");
        required.setNationality("Filipino");
        assertEquals(82, ResidentHomePanel.completion(required, false), "9 of 11 items");

        required.setEmail("liza@example.com");
        assertEquals(100, ResidentHomePanel.completion(required, true));
    }

    @Test
    void chartSlicesKeepOrderZeroCountsAndStatusColors() {
        Map<ComplaintStatus, Integer> counts = new EnumMap<>(ComplaintStatus.class);
        for (ComplaintStatus status : ComplaintStatus.values()) {
            counts.put(status, 0);
        }
        counts.put(ComplaintStatus.RESOLVED, 7);
        List<Charts.Slice> slices = Charts.slices(counts);
        assertEquals(ComplaintStatus.values().length, slices.size(), "zero counts are kept, not dropped");
        assertEquals(ComplaintStatus.values()[0].toString(), slices.get(0).label());
        Charts.Slice resolved = slices.stream().filter(s -> s.label().equals("Resolved")).findFirst().orElseThrow();
        assertEquals(7, resolved.value());
        assertEquals(Theme.SUCCESS, resolved.color());
    }

    @Test
    void clickableCardsActivateWhenTheirChildIsClicked() {
        JPanel card = new JPanel(new BorderLayout());
        JPanel content = new JPanel(new BorderLayout());
        JLabel statistic = new JLabel("12");
        content.add(statistic, BorderLayout.CENTER);
        card.add(content, BorderLayout.CENTER);
        AtomicInteger activations = new AtomicInteger();
        UiFactory.clickable(card, "Open appointments", activations::incrementAndGet);

        statistic.dispatchEvent(new MouseEvent(statistic, MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, 2, 2, 1, false, MouseEvent.BUTTON1));

        assertEquals(1, activations.get(), "the full card, including nested labels, should activate");
        assertTrue(card.isFocusable());
        assertEquals("Open appointments", card.getAccessibleContext().getAccessibleDescription());
    }

    @Test
    void barChartTooltipsShowTheHoveredCategoryAndFormattedCount() {
        Charts.Bars chart = new Charts.Bars();
        chart.setData(List.of(
                new Charts.Slice("Purok 1", 1234, Theme.PRIMARY),
                new Charts.Slice("Purok 2", 0, Theme.PRIMARY)));
        chart.setSize(400, 100);
        MouseEvent overFirstRow = new MouseEvent(chart, MouseEvent.MOUSE_MOVED,
                System.currentTimeMillis(), 0, 100, 35, 0, false);

        assertEquals("<html><b>Purok 1</b>: <b>1,234</b></html>", chart.getToolTipText(overFirstRow));
    }

    @Test
    void relativeTimesAreReadable() {
        assertEquals("Just now", UiFactory.relative(LocalDateTime.now()));
        assertEquals("5 min ago", UiFactory.relative(LocalDateTime.now().minusMinutes(5).minusSeconds(10)));
        assertEquals("3 h ago", UiFactory.relative(LocalDateTime.now().minusHours(3).minusMinutes(1)));
        assertEquals("-", UiFactory.relative(null));
        assertTrue(UiFactory.relative(LocalDateTime.of(2020, 1, 15, 9, 0)).contains("2020"));
    }

    @Test
    void dialogsGetTheIconOfTheirSubject() {
        assertEquals(Icons.Type.EMERGENCY, UiFactory.iconFor("Emergency Report")[0]);
        assertEquals(Theme.DANGER, UiFactory.iconFor("Report an emergency")[1]);
        assertEquals(Icons.Type.COMPLAINTS, UiFactory.iconFor("Complaint details")[0]);
        assertEquals(Icons.Type.REQUESTS, UiFactory.iconFor("Request a service")[0]);
        assertEquals(Icons.Type.CALENDAR, UiFactory.iconFor("New appointment schedule")[0]);
        assertEquals(Icons.Type.EDIT, UiFactory.iconFor("Something else")[0]);
    }
}
