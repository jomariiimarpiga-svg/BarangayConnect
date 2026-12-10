package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.ComplaintDAO;
import com.barangayconnect.dao.DashboardAnalyticsDAO;
import com.barangayconnect.dao.ResidentDAO;
import com.barangayconnect.dao.ServiceRequestDAO;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Collects the summary numbers shown on the Admin and Resident dashboards.
 */
public class DashboardService {

    /** Numbers shown on the Admin dashboard cards and status breakdowns. */
    public record AdminSummary(int activeResidents, int totalComplaints, int totalRequests,
                               int pendingComplaints, int pendingRequests, int urgentComplaints,
                               Map<ComplaintStatus, Integer> complaintsByStatus,
                               Map<RequestStatus, Integer> requestsByStatus) {
    }

    /** Numbers shown on a Resident's personal dashboard. */
    public record ResidentSummary(int totalComplaints, int openComplaints,
                                  int totalRequests, int openRequests) {
    }

    private final ResidentDAO residentDAO;
    private final ComplaintDAO complaintDAO;
    private final ServiceRequestDAO requestDAO;
    private final ResidentService residentService;
    private final AuditService audit;
    private DashboardAnalyticsDAO analyticsDAO;

    public DashboardService(ResidentDAO residentDAO, ComplaintDAO complaintDAO, ServiceRequestDAO requestDAO,
                            ResidentService residentService, AuditService audit) {
        this.residentDAO = residentDAO;
        this.complaintDAO = complaintDAO;
        this.requestDAO = requestDAO;
        this.residentService = residentService;
        this.audit = audit;
    }

    /**
     * Admin only. "Pending" means not yet closed: complaints that are not
     * Resolved/Rejected and requests that are not Completed/Rejected.
     */
    public AdminSummary getAdminSummary(User actor) {
        AccessGuard.requireAdmin(actor);
        Map<ComplaintStatus, Integer> complaints = complaintDAO.countByStatus(null);
        Map<RequestStatus, Integer> requests = requestDAO.countByStatus(null);
        return new AdminSummary(
                residentDAO.countActive(),
                sum(complaints),
                sum(requests),
                sumOpenComplaints(complaints),
                sumOpenRequests(requests),
                complaintDAO.countOpenByPriority(PriorityLevel.URGENT),
                complaints,
                requests);
    }

    /** Resident only: counts of the logged-in Resident's own submissions. */
    public ResidentSummary getResidentSummary(User actor) {
        int residentId = residentService.getOwnResidentId(actor);
        Map<ComplaintStatus, Integer> complaints = complaintDAO.countByStatus(residentId);
        Map<RequestStatus, Integer> requests = requestDAO.countByStatus(residentId);
        return new ResidentSummary(sum(complaints), sumOpenComplaints(complaints),
                sum(requests), sumOpenRequests(requests));
    }

    /** Admin only: newest audit entries for the "Recent activities" list. */
    public List<AuditLog> getRecentActivity(User actor, int limit) {
        return audit.getRecent(actor, limit);
    }

    private static int sum(Map<?, Integer> counts) {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static int sumOpenComplaints(Map<ComplaintStatus, Integer> counts) {
        return counts.entrySet().stream()
                .filter(e -> !e.getKey().isFinal())
                .mapToInt(Map.Entry::getValue).sum();
    }

    private static int sumOpenRequests(Map<RequestStatus, Integer> counts) {
        return counts.entrySet().stream()
                .filter(e -> !e.getKey().isFinal())
                .mapToInt(Map.Entry::getValue).sum();
    }

    // ------------------------------------------------------------------
    // Complete dashboards (version 3)
    // ------------------------------------------------------------------

    /** Every figure on the Admin Overview, counted from the database. */
    public record AdminOverview(int registeredResidents, int incompleteProfiles, int totalComplaints,
                                int pendingComplaints, int underReviewComplaints, int resolvedComplaints,
                                int totalRequests, int pendingRequests, int upcomingAppointments,
                                int activeEmergencies, int publishedAnnouncements, int upcomingEvents,
                                int pendingFeedback, int unresolvedLostFound, int urgentComplaints) {
    }

    /** One read of operational dashboard metrics, shared by the Overview widgets. */
    public record AdminMetrics(AdminOverview overview, AdminSummary summary, int pendingAppointmentApprovals) {
    }

    public record ActivityPoint(LocalDate period, int complaints, int serviceRequests) {
    }

    /** Aggregate-only historical data; no resident or confidential complaint details are returned. */
    public record AdminAnalytics(Map<ComplaintStatus, Integer> complaintsByStatus,
                                 Map<RequestStatus, Integer> requestsByStatus,
                                 List<ActivityPoint> activity,
                                 Map<String, Integer> complaintsByResidentPurok,
                                 Map<String, Integer> requestsByResidentPurok,
                                 Map<String, Integer> residentsByPurok,
                                 DashboardDateRange range) {
        public AdminAnalytics {
            complaintsByStatus = Collections.unmodifiableMap(new EnumMap<>(complaintsByStatus));
            requestsByStatus = Collections.unmodifiableMap(new EnumMap<>(requestsByStatus));
            activity = List.copyOf(activity);
            complaintsByResidentPurok = Collections.unmodifiableMap(
                    new LinkedHashMap<>(complaintsByResidentPurok));
            requestsByResidentPurok = Collections.unmodifiableMap(new LinkedHashMap<>(requestsByResidentPurok));
            residentsByPurok = Collections.unmodifiableMap(new LinkedHashMap<>(residentsByPurok));
        }

        public int totalComplaints() {
            return complaintsByStatus.values().stream().mapToInt(Integer::intValue).sum();
        }

        public int resolvedComplaints() {
            return complaintsByStatus.getOrDefault(ComplaintStatus.RESOLVED, 0);
        }

        public int openComplaints() {
            return complaintsByStatus.entrySet().stream().filter(e -> !e.getKey().isFinal())
                    .mapToInt(Map.Entry::getValue).sum();
        }

        public int totalRequests() {
            return requestsByStatus.values().stream().mapToInt(Integer::intValue).sum();
        }

        public int completedRequests() {
            return requestsByStatus.getOrDefault(RequestStatus.COMPLETED, 0);
        }

        public int openRequests() {
            return requestsByStatus.entrySet().stream().filter(e -> !e.getKey().isFinal())
                    .mapToInt(Map.Entry::getValue).sum();
        }
    }

    /** Every figure on the Resident Dashboard, counted from the resident's own records. */
    public record ResidentOverview(int pendingComplaints, int openComplaints, int activeRequests,
                                   int upcomingAppointments, int activeEmergencies, int unreadNotifications) {
    }

    private com.barangayconnect.dao.AppointmentDAO appointmentDAO;
    private com.barangayconnect.dao.EmergencyReportDAO emergencyDAO;
    private com.barangayconnect.dao.AnnouncementDAO announcementDAO;
    private com.barangayconnect.dao.EventDAO eventDAO;
    private com.barangayconnect.dao.FeedbackDAO feedbackDAO;
    private com.barangayconnect.dao.LostFoundDAO lostFoundDAO;
    private NotificationService notificationService;

    /** Wired by AppContext with the DAOs of the version 3 modules. */
    public void setModuleSources(com.barangayconnect.dao.AppointmentDAO appointmentDAO,
                                 com.barangayconnect.dao.EmergencyReportDAO emergencyDAO,
                                 com.barangayconnect.dao.AnnouncementDAO announcementDAO,
                                 com.barangayconnect.dao.EventDAO eventDAO,
                                 com.barangayconnect.dao.FeedbackDAO feedbackDAO,
                                 com.barangayconnect.dao.LostFoundDAO lostFoundDAO,
                                 NotificationService notificationService) {
        this.appointmentDAO = appointmentDAO;
        this.emergencyDAO = emergencyDAO;
        this.announcementDAO = announcementDAO;
        this.eventDAO = eventDAO;
        this.feedbackDAO = feedbackDAO;
        this.lostFoundDAO = lostFoundDAO;
        this.notificationService = notificationService;
    }

    /** Adds the aggregate query source used by Admin historical analytics. */
    public void setAnalyticsSource(DashboardAnalyticsDAO analyticsDAO) {
        this.analyticsDAO = analyticsDAO;
    }

    public AdminOverview getAdminOverview(User actor) {
        return getAdminMetrics(actor).overview();
    }

    /**
     * Loads operational dashboard metrics. Pending appointment approvals are counted independently
     * of the limited preview list.
     */
    public AdminMetrics getAdminMetrics(User actor) {
        AccessGuard.requireAdmin(actor);
        Map<ComplaintStatus, Integer> complaints = complaintDAO.countByStatus(null);
        Map<RequestStatus, Integer> requests = requestDAO.countByStatus(null);
        int[] residents = residentDAO.countRegisteredAndIncomplete();
        int totalComplaints = sum(complaints);
        int totalRequests = sum(requests);
        int urgentComplaints = complaintDAO.countOpenByPriority(PriorityLevel.URGENT);
        AdminOverview overview = new AdminOverview(residents[0], residents[1], totalComplaints,
                complaints.get(ComplaintStatus.PENDING), complaints.get(ComplaintStatus.UNDER_REVIEW),
                complaints.get(ComplaintStatus.RESOLVED), totalRequests, requests.get(RequestStatus.PENDING),
                appointmentDAO.countUpcoming(null), emergencyDAO.countActive(null), announcementDAO.countPublished(),
                eventDAO.countUpcomingPublished(), feedbackDAO.countNew(), lostFoundDAO.countUnresolved(),
                urgentComplaints);
        AdminSummary summary = new AdminSummary(residentDAO.countActive(), totalComplaints, totalRequests,
                sumOpenComplaints(complaints), sumOpenRequests(requests), urgentComplaints, complaints, requests);
        return new AdminMetrics(overview, summary, appointmentDAO.countUpcomingPending());
    }

    /** Admin-only historical analytics, grouped by submission date and current resident Purok. */
    public AdminAnalytics getAdminAnalytics(User actor, DashboardDateRange range) {
        AccessGuard.requireAdmin(actor);
        DashboardDateRange selected = range == null ? DashboardDateRange.allTime() : range;
        DashboardAnalyticsDAO.Bucket bucket = switch (selected.aggregation()) {
            case DAILY -> DashboardAnalyticsDAO.Bucket.DAY;
            case WEEKLY -> DashboardAnalyticsDAO.Bucket.WEEK;
            case MONTHLY -> DashboardAnalyticsDAO.Bucket.MONTH;
        };
        Map<ComplaintStatus, Integer> complaints =
                analyticsDAO.complaintStatusCounts(selected.from(), selected.to());
        Map<RequestStatus, Integer> requests =
                analyticsDAO.requestStatusCounts(selected.from(), selected.to());
        Map<LocalDate, Integer> complaintActivity =
                analyticsDAO.complaintActivity(selected.from(), selected.to(), bucket);
        Map<LocalDate, Integer> requestActivity =
                analyticsDAO.requestActivity(selected.from(), selected.to(), bucket);
        List<ActivityPoint> activity = fillActivity(complaintActivity, requestActivity, selected);
        return new AdminAnalytics(complaints, requests, activity,
                analyticsDAO.complaintCountsByResidentPurok(selected.from(), selected.to()),
                analyticsDAO.requestCountsByResidentPurok(selected.from(), selected.to()),
                analyticsDAO.currentResidentCountsByPurok(), selected);
    }

    private static List<ActivityPoint> fillActivity(Map<LocalDate, Integer> complaints,
                                                    Map<LocalDate, Integer> requests,
                                                    DashboardDateRange range) {
        DashboardDateRange.Aggregation aggregation = range.aggregation();
        java.util.stream.Stream<LocalDate> periods =
                java.util.stream.Stream.concat(complaints.keySet().stream(), requests.keySet().stream());
        LocalDate first = range.from() == null ? periods.min(LocalDate::compareTo).orElse(null)
                : bucketStart(range.from(), aggregation);
        java.util.stream.Stream<LocalDate> lastPeriods =
                java.util.stream.Stream.concat(complaints.keySet().stream(), requests.keySet().stream());
        LocalDate last = range.to() == null ? lastPeriods.max(LocalDate::compareTo).orElse(null)
                : bucketStart(range.to(), aggregation);
        if (first == null || last == null || first.isAfter(last)) {
            return List.of();
        }
        List<ActivityPoint> points = new ArrayList<>();
        for (LocalDate period = first; !period.isAfter(last); period = nextBucket(period, aggregation)) {
            points.add(new ActivityPoint(period, complaints.getOrDefault(period, 0),
                    requests.getOrDefault(period, 0)));
        }
        return points;
    }

    private static LocalDate bucketStart(LocalDate date, DashboardDateRange.Aggregation aggregation) {
        return switch (aggregation) {
            case DAILY -> date;
            case WEEKLY -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTHLY -> date.withDayOfMonth(1);
        };
    }

    private static LocalDate nextBucket(LocalDate date, DashboardDateRange.Aggregation aggregation) {
        return switch (aggregation) {
            case DAILY -> date.plusDays(1);
            case WEEKLY -> date.plusWeeks(1);
            case MONTHLY -> date.plusMonths(1);
        };
    }


    public ResidentOverview getResidentOverview(User actor) {
        int residentId = residentService.getOwnResidentId(actor);
        Map<ComplaintStatus, Integer> complaints = complaintDAO.countByStatus(residentId);
        Map<RequestStatus, Integer> requests = requestDAO.countByStatus(residentId);
        return new ResidentOverview(complaints.get(ComplaintStatus.PENDING), sumOpenComplaints(complaints),
                sumOpenRequests(requests), appointmentDAO.countUpcoming(residentId),
                emergencyDAO.countActive(residentId), notificationService.countUnread(actor));
    }
}
