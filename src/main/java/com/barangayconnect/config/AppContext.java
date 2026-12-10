package com.barangayconnect.config;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.AnnouncementDAO;
import com.barangayconnect.dao.AppointmentDAO;
import com.barangayconnect.dao.AttachmentDAO;
import com.barangayconnect.dao.AuditLogDAO;
import com.barangayconnect.dao.ComplaintDAO;
import com.barangayconnect.dao.DashboardAnalyticsDAO;
import com.barangayconnect.dao.EmergencyReportDAO;
import com.barangayconnect.dao.EventDAO;
import com.barangayconnect.dao.FeedbackDAO;
import com.barangayconnect.dao.LostFoundDAO;
import com.barangayconnect.dao.NotificationDAO;
import com.barangayconnect.dao.ResidentDAO;
import com.barangayconnect.dao.ServiceRequestDAO;
import com.barangayconnect.dao.ServiceTypeDAO;
import com.barangayconnect.dao.UserDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.database.SchemaMigrator;
import com.barangayconnect.service.AnnouncementService;
import com.barangayconnect.service.AppointmentService;
import com.barangayconnect.service.AttachmentService;
import com.barangayconnect.service.AuthenticationService;
import com.barangayconnect.service.ComplaintService;
import com.barangayconnect.service.DashboardService;
import com.barangayconnect.service.EmergencyReportService;
import com.barangayconnect.service.EventService;
import com.barangayconnect.service.FeedbackService;
import com.barangayconnect.service.LostFoundService;
import com.barangayconnect.service.NotificationService;
import com.barangayconnect.service.ReportService;
import com.barangayconnect.service.ResidentService;
import com.barangayconnect.service.ServiceRequestService;
import com.barangayconnect.service.TransactionService;

/**
 * Creates and connects the application's objects once at startup
 * (configuration, DAOs and services).
 *
 * <p>The UI receives this object and asks it for the services it needs. Because
 * every object is created here, it is easy to see how the layers depend on each
 * other: UI -> services -> DAOs -> ConnectionProvider -> MySQL. The Admin and the
 * Resident screens use the same service objects, so both sides follow the same
 * business rules, statuses and workflows.</p>
 */
public class AppContext {

    private final AppConfig config;
    private final ConnectionProvider connectionProvider;
    private final SchemaMigrator schemaMigrator;
    private final AuditService auditService;
    private final AttachmentService attachmentService;
    private final NotificationService notificationService;
    private final ResidentService residentService;
    private final AuthenticationService authenticationService;
    private final ComplaintService complaintService;
    private final ServiceRequestService serviceRequestService;
    private final AppointmentService appointmentService;
    private final EmergencyReportService emergencyReportService;
    private final AnnouncementService announcementService;
    private final EventService eventService;
    private final LostFoundService lostFoundService;
    private final FeedbackService feedbackService;
    private final TransactionService transactionService;
    private final DashboardService dashboardService;
    private final ReportService reportService;

    public AppContext(AppConfig config) {
        this.config = config;
        this.connectionProvider = new ConnectionProvider(config);
        this.schemaMigrator = new SchemaMigrator(connectionProvider);

        UserDAO userDAO = new UserDAO(connectionProvider);
        ResidentDAO residentDAO = new ResidentDAO(connectionProvider);
        ComplaintDAO complaintDAO = new ComplaintDAO(connectionProvider);
        ServiceRequestDAO requestDAO = new ServiceRequestDAO(connectionProvider);
        AuditLogDAO auditLogDAO = new AuditLogDAO(connectionProvider);
        ServiceTypeDAO serviceTypeDAO = new ServiceTypeDAO(connectionProvider);
        AppointmentDAO appointmentDAO = new AppointmentDAO(connectionProvider);
        EmergencyReportDAO emergencyDAO = new EmergencyReportDAO(connectionProvider);
        AnnouncementDAO announcementDAO = new AnnouncementDAO(connectionProvider);
        EventDAO eventDAO = new EventDAO(connectionProvider);
        LostFoundDAO lostFoundDAO = new LostFoundDAO(connectionProvider);
        FeedbackDAO feedbackDAO = new FeedbackDAO(connectionProvider);

        this.auditService = new AuditService(auditLogDAO);
        this.attachmentService = new AttachmentService(new AttachmentDAO(connectionProvider));
        this.notificationService = new NotificationService(new NotificationDAO(connectionProvider), residentDAO,
                auditService);
        this.residentService = new ResidentService(connectionProvider, residentDAO, userDAO, auditService);
        residentService.setAttachmentService(attachmentService);
        this.authenticationService = new AuthenticationService(userDAO, residentService, auditService);
        this.complaintService = new ComplaintService(connectionProvider, complaintDAO, residentService, auditService,
                notificationService, attachmentService, userDAO);
        this.serviceRequestService = new ServiceRequestService(connectionProvider, requestDAO, residentService,
                auditService, notificationService, attachmentService, serviceTypeDAO);
        this.appointmentService = new AppointmentService(connectionProvider, appointmentDAO, residentService,
                auditService, notificationService);
        this.emergencyReportService = new EmergencyReportService(connectionProvider, emergencyDAO, residentService,
                auditService, notificationService, attachmentService);
        this.announcementService = new AnnouncementService(connectionProvider, announcementDAO, auditService,
                notificationService, attachmentService);
        this.eventService = new EventService(connectionProvider, eventDAO, auditService, notificationService,
                attachmentService);
        this.lostFoundService = new LostFoundService(connectionProvider, lostFoundDAO, residentService, auditService,
                notificationService, attachmentService);
        this.feedbackService = new FeedbackService(connectionProvider, feedbackDAO, residentService, auditService,
                notificationService);
        this.transactionService = new TransactionService(complaintService, serviceRequestService, appointmentService,
                emergencyReportService, lostFoundService, feedbackService);
        this.dashboardService = new DashboardService(residentDAO, complaintDAO, requestDAO, residentService,
                auditService);
        dashboardService.setModuleSources(appointmentDAO, emergencyDAO, announcementDAO, eventDAO, feedbackDAO,
                lostFoundDAO, notificationService);
        dashboardService.setAnalyticsSource(new DashboardAnalyticsDAO(connectionProvider));

        this.reportService = new ReportService(residentDAO, complaintDAO, requestDAO, auditService);
        reportService.setModuleSources(serviceTypeDAO, appointmentDAO, emergencyDAO, eventDAO, lostFoundDAO,
                feedbackDAO);
    }

    public AppConfig getConfig() {
        return config;
    }

    public ConnectionProvider getConnectionProvider() {
        return connectionProvider;
    }

    public SchemaMigrator getSchemaMigrator() {
        return schemaMigrator;
    }

    public AuthenticationService getAuthenticationService() {
        return authenticationService;
    }

    public ResidentService getResidentService() {
        return residentService;
    }

    public ComplaintService getComplaintService() {
        return complaintService;
    }

    public ServiceRequestService getServiceRequestService() {
        return serviceRequestService;
    }

    public AppointmentService getAppointmentService() {
        return appointmentService;
    }

    public EmergencyReportService getEmergencyReportService() {
        return emergencyReportService;
    }

    public AnnouncementService getAnnouncementService() {
        return announcementService;
    }

    public EventService getEventService() {
        return eventService;
    }

    public LostFoundService getLostFoundService() {
        return lostFoundService;
    }

    public FeedbackService getFeedbackService() {
        return feedbackService;
    }

    public TransactionService getTransactionService() {
        return transactionService;
    }

    public NotificationService getNotificationService() {
        return notificationService;
    }

    public AttachmentService getAttachmentService() {
        return attachmentService;
    }

    public DashboardService getDashboardService() {
        return dashboardService;
    }

    public ReportService getReportService() {
        return reportService;
    }

    public AuditService getAuditService() {
        return auditService;
    }
}
