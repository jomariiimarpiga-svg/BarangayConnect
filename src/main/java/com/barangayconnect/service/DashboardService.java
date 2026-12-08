package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.ComplaintDAO;
import com.barangayconnect.dao.ResidentDAO;
import com.barangayconnect.dao.ServiceRequestDAO;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;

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

    public AdminOverview getAdminOverview(User actor) {
        AccessGuard.requireAdmin(actor);
        Map<ComplaintStatus, Integer> complaints = complaintDAO.countByStatus(null);
        Map<RequestStatus, Integer> requests = requestDAO.countByStatus(null);
        int[] residents = residentDAO.countRegisteredAndIncomplete();
        return new AdminOverview(residents[0], residents[1], sum(complaints),
                complaints.get(ComplaintStatus.PENDING), complaints.get(ComplaintStatus.UNDER_REVIEW),
                complaints.get(ComplaintStatus.RESOLVED), sum(requests), requests.get(RequestStatus.PENDING),
                appointmentDAO.countUpcoming(null), emergencyDAO.countActive(null), announcementDAO.countPublished(),
                eventDAO.countUpcomingPublished(), feedbackDAO.countNew(), lostFoundDAO.countUnresolved(),
                complaintDAO.countOpenByPriority(PriorityLevel.URGENT));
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
