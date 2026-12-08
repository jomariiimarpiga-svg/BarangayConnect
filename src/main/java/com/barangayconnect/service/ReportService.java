package com.barangayconnect.service;

import com.barangayconnect.algorithms.sorting.MergeSort;
import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.ComplaintDAO;
import com.barangayconnect.dao.ResidentDAO;
import com.barangayconnect.dao.ServiceRequestDAO;
import com.barangayconnect.datastructures.priorityqueue.BinaryHeapPriorityQueue;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.User;
import com.barangayconnect.reporting.Report;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Prepares the six Admin reports. Each report can be limited to a date range
 * (based on the record's registration or submission date).
 *
 * <p>The Pending Requests report is ordered with Merge Sort (oldest first), and
 * the Priority Complaint Summary is ordered by extracting from the complaint
 * binary heap, so the reports follow the same rules as the screens.</p>
 */
public class ReportService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ResidentDAO residentDAO;
    private final ComplaintDAO complaintDAO;
    private final ServiceRequestDAO requestDAO;
    private final AuditService audit;

    public ReportService(ResidentDAO residentDAO, ComplaintDAO complaintDAO,
                         ServiceRequestDAO requestDAO, AuditService audit) {
        this.residentDAO = residentDAO;
        this.complaintDAO = complaintDAO;
        this.requestDAO = requestDAO;
        this.audit = audit;
    }

    /**
     * Admin only: builds the selected report.
     *
     * @param actor the logged-in Admin
     * @param type  which report to generate
     * @param from  optional start date (inclusive)
     * @param to    optional end date (inclusive)
     * @return the generated report
     */
    public Report generate(User actor, Report.Type type, LocalDate from, LocalDate to) {
        return generate(actor, type, from, to, null);
    }

    /**
     * Generates a report. {@code statusFilter} (for example "Pending") keeps only rows whose
     * "Status" column has that value; reports without a status column ignore it.
     */
    public Report generate(User actor, Report.Type type, LocalDate from, LocalDate to, String statusFilter) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireSelection(type, "report");
        InputValidator.requireDateRange(from, to);
        String period = describePeriod(from, to);

        Report report = switch (type) {
            case RESIDENT_LIST -> residentList(period, from, to);
            case COMPLAINT_SUMMARY -> complaintSummary(period, from, to);
            case SERVICE_REQUEST_SUMMARY -> requestSummary(period, from, to);
            case PENDING_REQUESTS -> pendingRequests(period, from, to);
            case RESOLVED_COMPLAINTS -> resolvedComplaints(period, from, to);
            case PRIORITY_COMPLAINT_SUMMARY -> priorityComplaints(period, from, to);
            case APPOINTMENTS -> appointments(period, from, to);
            case EMERGENCY_REPORTS -> emergencies(period, from, to);
            case EVENTS -> events(period, from, to);
            case LOST_AND_FOUND -> lostAndFound(period, from, to);
            case FEEDBACK -> feedback(period, from, to);
        };
        if (statusFilter != null && !statusFilter.isBlank()) {
            report = report.filterByStatus(statusFilter.trim());
        }
        audit.record(actor, AuditService.REPORT_GENERATE, AuditService.REPORT, null,
                type + " (" + period + ", " + report.getRows().size() + " rows)");
        return report;
    }

    private Report residentList(String period, LocalDate from, LocalDate to) {
        Report report = new Report(Report.Type.RESIDENT_LIST, period,
                List.of("Resident ID", "Name", "Gender", "Age", "Purok", "Nationality", "Address", "Contact",
                        "Profile", "Status"));
        int active = 0;
        List<Resident> residents = residentDAO.findCreatedBetween(from, to);
        for (Resident r : residents) {
            report.addRow(r.getResidentCode(), r.getFullName(), capitalize(r.getGender()),
                    r.getBirthDate() == null ? "-" : r.getAge(),
                    nullToDash(r.getPurok()), nullToDash(r.getNationality()), nullToDash(r.getAddress()),
                    nullToDash(r.getContactNumber()), r.isProfileCompleted() ? "Complete" : "Incomplete",
                    r.isActive() ? "Active" : "Inactive");
            if (r.isActive()) {
                active++;
            }
        }
        report.addSummary("Total residents: " + residents.size());
        report.addSummary("Active: " + active + "   Inactive: " + (residents.size() - active));
        return report;
    }

    private Report complaintSummary(String period, LocalDate from, LocalDate to) {
        List<Complaint> complaints = complaintDAO.find(null, null, null, null, from, to);
        Report report = new Report(Report.Type.COMPLAINT_SUMMARY, period,
                statusColumns("Category", ComplaintStatus.values()));

        // One row per category, one counter per status.
        Map<String, int[]> byCategory = new LinkedHashMap<>();
        for (String category : ComplaintService.CATEGORIES) {
            byCategory.put(category, new int[ComplaintStatus.values().length]);
        }
        Map<ComplaintStatus, Integer> byStatus = new EnumMap<>(ComplaintStatus.class);
        Map<PriorityLevel, Integer> byPriority = new EnumMap<>(PriorityLevel.class);
        for (Complaint c : complaints) {
            byCategory.computeIfAbsent(c.getCategory(), k -> new int[ComplaintStatus.values().length])
                    [c.getStatus().ordinal()]++;
            byStatus.merge(c.getStatus(), 1, Integer::sum);
            byPriority.merge(c.getPriority(), 1, Integer::sum);
        }
        byCategory.forEach((category, counts) -> {
            int total = 0;
            for (int count : counts) {
                total += count;
            }
            report.addRow(row(category, total, counts));
        });
        report.addSummary("Total complaints: " + complaints.size()
                + "   Confidential: " + complaints.stream().filter(Complaint::isConfidential).count());
        StringBuilder statusLine = new StringBuilder("By status: ");
        for (ComplaintStatus s : ComplaintStatus.values()) {
            statusLine.append(s).append(' ').append(byStatus.getOrDefault(s, 0)).append("   ");
        }
        report.addSummary(statusLine.toString().trim());
        StringBuilder priorityLine = new StringBuilder("By priority: ");
        for (PriorityLevel p : PriorityLevel.values()) {
            priorityLine.append(p).append(' ').append(byPriority.getOrDefault(p, 0)).append("   ");
        }
        report.addSummary(priorityLine.toString().trim());
        return report;
    }

    private Report requestSummary(String period, LocalDate from, LocalDate to) {
        List<ServiceRequest> requests = requestDAO.find(null, null, null, from, to);
        Report report = new Report(Report.Type.SERVICE_REQUEST_SUMMARY, period,
                statusColumns("Request Type", RequestStatus.values()));
        Map<String, int[]> byType = new LinkedHashMap<>();
        if (serviceTypeDAO != null) {
            serviceTypeDAO.findAll(false).forEach(t -> byType.put(t.name(), new int[RequestStatus.values().length]));
        }
        for (ServiceRequest s : requests) {
            byType.computeIfAbsent(s.getRequestType(), k -> new int[RequestStatus.values().length])
                    [s.getStatus().ordinal()]++;
        }
        int[] totals = new int[RequestStatus.values().length];
        byType.forEach((type, counts) -> {
            int total = 0;
            for (int i = 0; i < counts.length; i++) {
                total += counts[i];
                totals[i] += counts[i];
            }
            report.addRow(row(type, total, counts));
        });
        int open = 0;
        for (RequestStatus status : RequestStatus.values()) {
            if (!status.isFinal()) {
                open += totals[status.ordinal()];
            }
        }
        report.addSummary("Total service requests: " + requests.size());
        report.addSummary(String.format("Open: %d   Completed: %d   Rejected: %d", open,
                totals[RequestStatus.COMPLETED.ordinal()], totals[RequestStatus.REJECTED.ordinal()]));
        return report;
    }

    /** Header: first column, "Total", then one column per status. */
    private static List<String> statusColumns(String first, Enum<?>[] statuses) {
        List<String> columns = new java.util.ArrayList<>(List.of(first, "Total"));
        for (Enum<?> status : statuses) {
            columns.add(status.toString());
        }
        return columns;
    }

    private static Object[] row(String first, int total, int[] counts) {
        Object[] values = new Object[counts.length + 2];
        values[0] = first;
        values[1] = total;
        for (int i = 0; i < counts.length; i++) {
            values[i + 2] = counts[i];
        }
        return values;
    }

    // ---------------- version 3 modules ----------------

    private com.barangayconnect.dao.ServiceTypeDAO serviceTypeDAO;
    private com.barangayconnect.dao.AppointmentDAO appointmentDAO;
    private com.barangayconnect.dao.EmergencyReportDAO emergencyDAO;
    private com.barangayconnect.dao.EventDAO eventDAO;
    private com.barangayconnect.dao.LostFoundDAO lostFoundDAO;
    private com.barangayconnect.dao.FeedbackDAO feedbackDAO;

    /** Wired by AppContext with the DAOs of the version 3 modules. */
    public void setModuleSources(com.barangayconnect.dao.ServiceTypeDAO serviceTypeDAO,
                                 com.barangayconnect.dao.AppointmentDAO appointmentDAO,
                                 com.barangayconnect.dao.EmergencyReportDAO emergencyDAO,
                                 com.barangayconnect.dao.EventDAO eventDAO,
                                 com.barangayconnect.dao.LostFoundDAO lostFoundDAO,
                                 com.barangayconnect.dao.FeedbackDAO feedbackDAO) {
        this.serviceTypeDAO = serviceTypeDAO;
        this.appointmentDAO = appointmentDAO;
        this.emergencyDAO = emergencyDAO;
        this.eventDAO = eventDAO;
        this.lostFoundDAO = lostFoundDAO;
        this.feedbackDAO = feedbackDAO;
    }

    private static <S extends Enum<S>> void addStatusSummary(Report report, String label, Class<S> type,
                                                             Map<S, Integer> counts) {
        StringBuilder line = new StringBuilder(label);
        for (S s : type.getEnumConstants()) {
            line.append(s).append(' ').append(counts.getOrDefault(s, 0)).append("   ");
        }
        report.addSummary(line.toString().trim());
    }

    /** Appointments by appointment date. */
    private Report appointments(String period, LocalDate from, LocalDate to) {
        List<com.barangayconnect.model.Appointment> list = appointmentDAO.find(null, null, null, from, to);
        Report report = new Report(Report.Type.APPOINTMENTS, period, List.of("Appointment No.", "Resident", "Date",
                "Time", "Purpose", "Status", "Remarks"));
        Map<com.barangayconnect.model.AppointmentStatus, Integer> byStatus =
                new EnumMap<>(com.barangayconnect.model.AppointmentStatus.class);
        for (com.barangayconnect.model.Appointment a : list) {
            report.addRow(a.code(), a.residentName(), a.date().format(DATE), a.start() + " - " + a.end(), a.purpose(),
                    a.status(), nullToDash(a.adminRemarks()));
            byStatus.merge(a.status(), 1, Integer::sum);
        }
        report.addSummary("Total appointments: " + list.size());
        addStatusSummary(report, "By status: ", com.barangayconnect.model.AppointmentStatus.class, byStatus);
        return report;
    }

    /** Emergency reports by submission date, with response time. */
    private Report emergencies(String period, LocalDate from, LocalDate to) {
        List<com.barangayconnect.model.EmergencyReport> list = emergencyDAO.find(null, null, null, from, to);
        Report report = new Report(Report.Type.EMERGENCY_REPORTS, period, List.of("Report No.", "Resident",
                "Category", "Location", "Incident", "Status", "Hours to Close"));
        Map<com.barangayconnect.model.EmergencyStatus, Integer> byStatus =
                new EnumMap<>(com.barangayconnect.model.EmergencyStatus.class);
        Map<String, Integer> byCategory = new LinkedHashMap<>();
        for (com.barangayconnect.model.EmergencyReport e : list) {
            report.addRow(e.code(), e.residentName(), e.category(), e.location(), e.incidentAt().format(DATE_TIME),
                    e.status(), e.closedAt() == null ? "-" : Duration.between(e.submittedAt(), e.closedAt()).toHours());
            byStatus.merge(e.status(), 1, Integer::sum);
            byCategory.merge(e.category(), 1, Integer::sum);
        }
        report.addSummary("Total emergency reports: " + list.size());
        addStatusSummary(report, "By status: ", com.barangayconnect.model.EmergencyStatus.class, byStatus);
        if (!byCategory.isEmpty()) {
            report.addSummary("By category: " + byCategory.toString().replaceAll("[{}]", "").replace("=", " "));
        }
        return report;
    }

    /** Events by event date. */
    private Report events(String period, LocalDate from, LocalDate to) {
        List<com.barangayconnect.model.CommunityEvent> list = eventDAO.find(false, null, null, null).stream()
                .filter(e -> (from == null || !e.date().isBefore(from)) && (to == null || !e.date().isAfter(to)))
                .toList();
        Report report = new Report(Report.Type.EVENTS, period, List.of("Title", "Date", "Time", "Location",
                "Status", "Timing"));
        int published = 0;
        int cancelled = 0;
        for (com.barangayconnect.model.CommunityEvent e : list) {
            report.addRow(e.title(), e.date().format(DATE), e.start() + (e.end() == null ? "" : " - " + e.end()),
                    e.location(), e.status(), e.timing());
            published += e.status() == com.barangayconnect.model.EventStatus.PUBLISHED ? 1 : 0;
            cancelled += e.status() == com.barangayconnect.model.EventStatus.CANCELLED ? 1 : 0;
        }
        report.addSummary("Events: " + list.size() + "   Published: " + published + "   Cancelled: " + cancelled
                + "   Drafts: " + (list.size() - published - cancelled));
        return report;
    }

    /** Lost and found reports by submission date. Contact details are not included. */
    private Report lostAndFound(String period, LocalDate from, LocalDate to) {
        List<com.barangayconnect.model.LostFoundReport> list = lostFoundDAO.find(null, null, null, null, from, to);
        Report report = new Report(Report.Type.LOST_AND_FOUND, period, List.of("Report No.", "Type", "Item",
                "Category", "Date", "Location", "Status"));
        Map<com.barangayconnect.model.LostFoundStatus, Integer> byStatus =
                new EnumMap<>(com.barangayconnect.model.LostFoundStatus.class);
        int lost = 0;
        for (com.barangayconnect.model.LostFoundReport l : list) {
            report.addRow(l.code(), l.type(), l.itemName(), l.itemCategory(), l.eventDate().format(DATE), l.location(),
                    l.status());
            byStatus.merge(l.status(), 1, Integer::sum);
            lost += l.type() == com.barangayconnect.model.LostFoundReport.Type.LOST ? 1 : 0;
        }
        report.addSummary("Reports: " + list.size() + "   Lost: " + lost + "   Found: " + (list.size() - lost));
        addStatusSummary(report, "By status: ", com.barangayconnect.model.LostFoundStatus.class, byStatus);
        return report;
    }

    /** Feedback by submission date, with the average service rating. Internal notes are not included. */
    private Report feedback(String period, LocalDate from, LocalDate to) {
        List<com.barangayconnect.model.Feedback> list = feedbackDAO.find(null, null, null, null, null, from, to);
        Report report = new Report(Report.Type.FEEDBACK, period, List.of("Feedback No.", "Type", "Category",
                "Subject", "Rating", "Status", "Submitted"));
        Map<com.barangayconnect.model.FeedbackStatus, Integer> byStatus =
                new EnumMap<>(com.barangayconnect.model.FeedbackStatus.class);
        int rated = 0;
        int ratingTotal = 0;
        for (com.barangayconnect.model.Feedback f : list) {
            report.addRow(f.code(), f.type(), nullToDash(f.category()), f.subject(),
                    f.rating() == null ? "-" : f.rating(), f.status(), f.submittedAt().format(DATE));
            byStatus.merge(f.status(), 1, Integer::sum);
            if (f.rating() != null) {
                rated++;
                ratingTotal += f.rating();
            }
        }
        report.addSummary("Submissions: " + list.size()
                + (rated == 0 ? "" : String.format("   Average rating: %.1f of 5 (%d rated)", (double) ratingTotal / rated, rated)));
        addStatusSummary(report, "By status: ", com.barangayconnect.model.FeedbackStatus.class, byStatus);
        return report;
    }

    private Report pendingRequests(String period, LocalDate from, LocalDate to) {
        List<ServiceRequest> open = requestDAO.find(null, null, null, from, to).stream()
                .filter(ServiceRequest::isOpen).toList();
        // Oldest first, so the requests that have waited longest are at the top.
        List<ServiceRequest> sorted = MergeSort.sort(open, ServiceRequestService.SortOption.OLDEST.getComparator());

        Report report = new Report(Report.Type.PENDING_REQUESTS, period,
                List.of("Request No.", "Resident", "Request Type", "Purpose", "Status", "Submitted", "Days Waiting"));
        LocalDateTime now = LocalDateTime.now();
        for (ServiceRequest s : sorted) {
            report.addRow(s.getRequestCode(), s.getResidentName(), s.getRequestType(), s.getPurpose(),
                    s.getStatus(), s.getSubmittedAt().format(DATE_TIME),
                    Duration.between(s.getSubmittedAt(), now).toDays());
        }
        report.addSummary("Open service requests: " + sorted.size());
        return report;
    }

    private Report resolvedComplaints(String period, LocalDate from, LocalDate to) {
        List<Complaint> resolved = complaintDAO.find(null, ComplaintStatus.RESOLVED, null, null, from, to);
        Report report = new Report(Report.Type.RESOLVED_COMPLAINTS, period,
                List.of("Complaint No.", "Resident", "Category", "Subject", "Priority",
                        "Submitted", "Resolved", "Days to Resolve"));
        long totalDays = 0;
        for (Complaint c : resolved) {
            long days = c.getResolvedAt() == null ? 0
                    : Duration.between(c.getSubmittedAt(), c.getResolvedAt()).toDays();
            totalDays += days;
            report.addRow(c.getComplaintCode(), c.getResidentName(), c.getDisplayCategory(), c.getSubject(),
                    c.getPriority(), c.getSubmittedAt().format(DATE),
                    c.getResolvedAt() == null ? "-" : c.getResolvedAt().format(DATE), days);
        }
        report.addSummary("Resolved complaints: " + resolved.size());
        if (!resolved.isEmpty()) {
            report.addSummary(String.format("Average days to resolve: %.1f", (double) totalDays / resolved.size()));
        }
        return report;
    }

    /**
     * Open complaints in handling order: inserted into the binary heap, then
     * extracted one by one (highest priority, then oldest, first).
     */
    private Report priorityComplaints(String period, LocalDate from, LocalDate to) {
        BinaryHeapPriorityQueue<Complaint> heap = new BinaryHeapPriorityQueue<>(ComplaintService.TRIAGE_ORDER);
        for (Complaint c : complaintDAO.find(null, null, null, null, from, to)) {
            if (c.isOpen()) {
                heap.insert(c);
            }
        }
        Report report = new Report(Report.Type.PRIORITY_COMPLAINT_SUMMARY, period,
                List.of("Order", "Priority", "Complaint No.", "Subject", "Resident", "Status", "Submitted"));
        Map<PriorityLevel, Integer> byPriority = new EnumMap<>(PriorityLevel.class);
        int order = 1;
        while (!heap.isEmpty()) {
            Complaint c = heap.extractTop();
            byPriority.merge(c.getPriority(), 1, Integer::sum);
            report.addRow(order++, c.getPriority(), c.getComplaintCode(), c.getSubject(), c.getResidentName(),
                    c.getStatus(), c.getSubmittedAt().format(DATE));
        }
        report.addSummary("Open complaints: " + (order - 1));
        for (PriorityLevel p : PriorityLevel.values()) {
            report.addSummary(p + ": " + byPriority.getOrDefault(p, 0));
        }
        return report;
    }

    private static String describePeriod(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return "All dates";
        }
        return (from == null ? "Beginning" : from.format(DATE)) + " to " + (to == null ? "Today" : to.format(DATE));
    }

    private static String capitalize(String value) {
        return value == null || value.isEmpty() ? "" : value.charAt(0) + value.substring(1).toLowerCase();
    }

    private static String nullToDash(String value) {
        return value == null ? "-" : value;
    }
}
