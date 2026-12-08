package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.User;
import com.barangayconnect.reporting.Report;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Integration tests: dashboard counts and every report type. */
class ReportAndDashboardServiceTest {

    private AppContext context;
    private User admin;
    private User juan;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        admin = TestDatabase.createAdmin(context, "admin");
        juan = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");

        ComplaintService complaints = context.getComplaintService();
        for (int i = 0; i < 3; i++) {
            Complaint c = new Complaint();
            c.setCategory("Public Safety");
            c.setSubject("Broken light " + i);
            c.setDescription("No light");
            c.setLocation("Luna St.");
            c.setIncidentDate(LocalDate.now());
            complaints.submit(juan, c);
        }
        complaints.setPriority(admin, 1, PriorityLevel.URGENT);
        complaints.updateStatus(admin, 3, ComplaintStatus.RESOLVED, "Replaced bulb");

        ServiceRequest r = new ServiceRequest();
        r.setRequestType("Barangay Clearance");
        r.setPurpose("Employment");
        context.getServiceRequestService().submit(juan, r);
    }

    @Test
    void adminDashboardCountsAreCorrect() {
        DashboardService.AdminSummary s = context.getDashboardService().getAdminSummary(admin);
        assertEquals(1, s.activeResidents());
        assertEquals(3, s.totalComplaints());
        assertEquals(2, s.pendingComplaints());
        assertEquals(1, s.urgentComplaints());
        assertEquals(1, s.totalRequests());
        assertEquals(1, s.pendingRequests());
    }

    @Test
    void residentDashboardShowsOnlyOwnCounts() {
        DashboardService.ResidentSummary s = context.getDashboardService().getResidentSummary(juan);
        assertEquals(3, s.totalComplaints());
        assertEquals(2, s.openComplaints());
        assertThrows(AuthorizationException.class, () -> context.getDashboardService().getAdminSummary(juan));
    }

    @Test
    void everyReportTypeGenerates(@TempDir Path tempDir) throws Exception {
        ReportService reports = context.getReportService();
        for (Report.Type type : Report.Type.values()) {
            Report report = reports.generate(admin, type, null, null);
            assertEquals(type, report.getType());
            assertFalse(report.getColumns().isEmpty());
            assertFalse(report.getSummaryLines().isEmpty());

            Path csv = tempDir.resolve(type.name() + ".csv");
            report.exportCsv(csv);
            assertTrue(Files.readString(csv).contains(type.toString()));
        }
    }

    @Test
    void reportContentsMatchData() {
        ReportService reports = context.getReportService();
        assertEquals(1, reports.generate(admin, Report.Type.RESOLVED_COMPLAINTS, null, null).getRows().size());
        assertEquals(1, reports.generate(admin, Report.Type.PENDING_REQUESTS, null, null).getRows().size());

        Report priority = reports.generate(admin, Report.Type.PRIORITY_COMPLAINT_SUMMARY, null, null);
        assertEquals(2, priority.getRows().size());
        assertEquals(PriorityLevel.URGENT, priority.getRows().get(0)[1], "Urgent complaint must be first");
    }

    @Test
    void dateFilterExcludesOutOfRangeRecords() {
        LocalDate lastYear = LocalDate.now().minusYears(1);
        Report report = context.getReportService().generate(admin, Report.Type.RESOLVED_COMPLAINTS,
                lastYear, lastYear.plusDays(30));
        assertEquals(0, report.getRows().size());
    }

    @Test
    void residentsCannotGenerateReports() {
        assertThrows(AuthorizationException.class, () -> context.getReportService()
                .generate(juan, Report.Type.RESIDENT_LIST, null, null));
    }
}
