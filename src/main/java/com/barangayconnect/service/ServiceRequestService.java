package com.barangayconnect.service;

import com.barangayconnect.algorithms.searching.BinarySearch;
import com.barangayconnect.algorithms.sorting.MergeSort;
import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.ServiceRequestDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.datastructures.queue.CircularQueue;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Handles service request submission, the FIFO intake queue, sorting,
 * searching by request number and status updates.
 *
 * <p><b>DSA integration:</b></p>
 * <ul>
 *   <li>{@link CircularQueue}: newly submitted requests wait in FIFO order. The
 *       Admin's "Accept next request" always takes the oldest one (dequeue).</li>
 *   <li>{@link MergeSort}: sorts requests by submission date and other fields,
 *       and sorts by request code before Binary Search.</li>
 *   <li>{@link BinarySearch}: finds a request by its exact request number in
 *       a list sorted by request number.</li>
 * </ul>
 */
public class ServiceRequestService {


    /** Minimum number of slots in the intake queue. */
    private static final int MIN_QUEUE_CAPACITY = 32;

    /** Comparator used to sort requests by request code before Binary Search. */
    public static final Comparator<ServiceRequest> BY_CODE = Comparator.comparing(ServiceRequest::getRequestCode);

    /** FIFO order for the intake queue: oldest submission first, ID breaks ties. */
    private static final Comparator<ServiceRequest> BY_SUBMISSION =
            Comparator.comparing(ServiceRequest::getSubmittedAt).thenComparingInt(ServiceRequest::getId);

    /** Sort options offered on request screens. */
    public enum SortOption {
        NEWEST("Submission date (newest)", BY_SUBMISSION.reversed()),
        OLDEST("Submission date (oldest)", BY_SUBMISSION),
        CODE("Request No.", BY_CODE),
        TYPE("Request type", Comparator.comparing(ServiceRequest::getRequestType)),
        STATUS("Status", Comparator.comparing(ServiceRequest::getStatus));

        private final String label;
        private final Comparator<ServiceRequest> comparator;

        SortOption(String label, Comparator<ServiceRequest> comparator) {
            this.label = label;
            this.comparator = comparator;
        }

        public Comparator<ServiceRequest> getComparator() {
            return comparator;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ConnectionProvider db;
    private final ServiceRequestDAO requestDAO;
    private final ResidentService residentService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AttachmentService attachments;
    private final com.barangayconnect.dao.ServiceTypeDAO serviceTypeDAO;

    /** Requests waiting for initial processing (status PENDING), oldest at the front. */
    private CircularQueue<ServiceRequest> intakeQueue;

    public ServiceRequestService(ConnectionProvider db, ServiceRequestDAO requestDAO, ResidentService residentService,
                                 AuditService audit, NotificationService notifications,
                                 AttachmentService attachments, com.barangayconnect.dao.ServiceTypeDAO serviceTypeDAO) {
        this.db = db;
        this.requestDAO = requestDAO;
        this.residentService = residentService;
        this.audit = audit;
        this.notifications = notifications;
        this.attachments = attachments;
        this.serviceTypeDAO = serviceTypeDAO;
        // A resident may open supporting documents only of their own requests.
        attachments.registerResidentAccess(AttachmentService.REQUEST, (user, requestId) ->
                requestDAO.findById(requestId).map(r -> {
                    Resident owner = residentService.requireResident(r.getResidentId());
                    return owner.getUserId() != null && owner.getUserId() == user.getId();
                }).orElse(false));
    }

    // ------------------------------------------------------------------
    // Service catalogue (managed by the Admin)
    // ------------------------------------------------------------------

    /** Services residents can request right now. */
    public List<com.barangayconnect.model.ServiceType> listAvailableServices(User actor) {
        AccessGuard.requireLoggedIn(actor);
        return serviceTypeDAO.findAll(true);
    }

    /** Admin: every service, including inactive ones. */
    public List<com.barangayconnect.model.ServiceType> listAllServices(User actor) {
        AccessGuard.requireAdmin(actor);
        return serviceTypeDAO.findAll(false);
    }

    /**
     * Admin: adds a service (id 0) or saves changes to one. Requirements, fee and processing time
     * are shown to residents when they request the service. A service with requests on record is
     * deactivated rather than deleted, so its history stays readable.
     */
    public com.barangayconnect.model.ServiceType saveService(User actor, com.barangayconnect.model.ServiceType input) {
        AccessGuard.requireAdmin(actor);
        String name = InputValidator.requireText(input.name(), "Service name", 50);
        String description = InputValidator.optionalText(input.description(), "Description", 300);
        String requirements = InputValidator.optionalText(input.requirements(), "Requirements", 500);
        if (input.fee() != null && (input.fee().signum() < 0 || input.fee().compareTo(new java.math.BigDecimal("99999")) > 0)) {
            throw new ValidationException("Fee must be between 0 and 99,999.");
        }
        if (input.processingDays() != null && (input.processingDays() < 1 || input.processingDays() > 60)) {
            throw new ValidationException("Processing time must be 1 to 60 working days.");
        }
        serviceTypeDAO.findByName(name).filter(other -> other.id() != input.id()).ifPresent(other -> {
            throw new ValidationException("A service named '" + name + "' already exists.");
        });
        com.barangayconnect.model.ServiceType clean = new com.barangayconnect.model.ServiceType(input.id(), name,
                description, requirements, input.fee(), input.processingDays(), input.active());
        com.barangayconnect.model.ServiceType saved;
        com.barangayconnect.model.ServiceType before = null;
        if (input.id() == 0) {
            int id = serviceTypeDAO.insert(clean);
            saved = new com.barangayconnect.model.ServiceType(id, name, description, requirements, input.fee(),
                    input.processingDays(), input.active());
        } else {
            before = serviceTypeDAO.findById(input.id())
                    .orElseThrow(() -> new ValidationException("Service not found."));
            serviceTypeDAO.update(clean);
            saved = clean;
        }
        audit.recordChange(actor, AuditService.SERVICE_TYPE_SAVE, AuditService.SERVICE_TYPE, name,
                before == null ? null : (before.active() ? "Active" : "Inactive"), saved.active() ? "Active" : "Inactive",
                (before == null ? "Service added: " : "Service updated: ") + name);
        return saved;
    }

    /** Supporting documents of a request (owner or Admin). */
    public List<com.barangayconnect.model.Attachment> getDocuments(User actor, int requestId) {
        getById(actor, requestId);
        return attachments.listFor(actor, AttachmentService.REQUEST, requestId);
    }

    /** Submits a request without supporting documents. */
    public ServiceRequest submit(User actor, ServiceRequest input) {
        return submit(actor, input, List.of());
    }

    /**
     * Saves a new service request and adds it to the rear of the intake queue.
     *
     * <p>A Resident always submits for themselves. An Admin may record a
     * request for any active resident (for walk-in requests).</p>
     *
     * @param actor the logged-in user
     * @param input the request details (residentId is used only for Admins)
     * @return the saved request with its generated request number
     */
    /**
     * Saves a new request (status Pending) with optional supporting documents and adds it to the
     * rear of the intake queue.
     */
    public ServiceRequest submit(User actor, ServiceRequest input, List<com.barangayconnect.model.PendingFile> documents) {
        AccessGuard.requireLoggedIn(actor);
        ServiceRequest s = new ServiceRequest();
        if (actor.isResident()) {
            s.setResidentId(residentService.getOwnCompletedResidentId(actor));
        } else {
            Resident resident = residentService.requireResident(input.getResidentId());
            if (!resident.isProfileCompleted() || !resident.hasName()) {
                throw new ValidationException("This resident has not completed their profile yet. "
                        + "Open the resident in Residents and fill in the personal details first.");
            }
            if (!resident.isActive()) {
                throw new ValidationException("Cannot submit a request for a deactivated resident.");
            }
            s.setResidentId(resident.getId());
        }
        String type = InputValidator.requireText(input.getRequestType(), "Request type", 50);
        if (serviceTypeDAO.findByName(type).filter(com.barangayconnect.model.ServiceType::active).isEmpty()) {
            throw new ValidationException("Please select one of the available services.");
        }
        attachments.validate(documents, false);
        s.setRequestType(type);
        s.setPurpose(InputValidator.requireText(input.getPurpose(), "Purpose", 150));
        s.setDetails(InputValidator.optionalText(input.getDetails(), "Details", 500));
        s.setStatus(RequestStatus.PENDING);
        s.setSubmittedAt(LocalDateTime.now().withNano(0));

        db.inTransaction(conn -> {
            int id = requestDAO.insert(conn, s);
            attachments.saveAll(conn, AttachmentService.REQUEST, id, documents, actor);
            return id;
        });
        enqueueForIntake(s);
        audit.recordChange(actor, AuditService.REQUEST_CREATE, AuditService.REQUEST, s.getRequestCode(), null,
                s.getStatus(), "Service request submitted: " + s.getRequestType()
                        + (documents == null || documents.isEmpty() ? "" : ", " + documents.size() + " document(s)"));
        notifications.notifyResident(s.getResidentId(), "Service request submitted",
                "Your request " + s.getRequestCode() + " (" + s.getRequestType() + ") was received and is Pending.",
                AuditService.REQUEST, s.getRequestCode());
        notifications.notifyAdmins("New service request " + s.getRequestCode(), s.getRequestType(),
                AuditService.REQUEST, s.getRequestCode());
        return s;
    }

    // ------------------------------------------------------------------
    // Circular queue: intake of new requests
    // ------------------------------------------------------------------

    /**
     * Admin only: reloads all PENDING requests from the database into a new
     * circular queue, oldest first. Called when the Admin opens or refreshes the
     * Service Requests screen, so requests submitted from other computers are included.
     *
     * @return the number of requests waiting
     */
    public synchronized int rebuildIntakeQueue(User actor) {
        AccessGuard.requireAdmin(actor);
        List<ServiceRequest> waiting = MergeSort.sort(
                requestDAO.find(null, RequestStatus.PENDING, null, null, null), BY_SUBMISSION);
        intakeQueue = new CircularQueue<>(Math.max(MIN_QUEUE_CAPACITY, waiting.size() * 2));
        for (ServiceRequest request : waiting) {
            intakeQueue.enqueue(request);
        }
        return intakeQueue.size();
    }

    /**
     * Adds a new submission to the rear of the queue (O(1)). If the fixed-size
     * array is full, the queue is rebuilt with more room.
     */
    private synchronized void enqueueForIntake(ServiceRequest request) {
        if (intakeQueue == null) {
            return; // the queue is built when an Admin first opens the intake view
        }
        if (intakeQueue.isFull()) {
            CircularQueue<ServiceRequest> larger = new CircularQueue<>(intakeQueue.capacity() * 2);
            while (!intakeQueue.isEmpty()) {
                larger.enqueue(intakeQueue.dequeue());
            }
            intakeQueue = larger;
        }
        intakeQueue.enqueue(request);
    }

    /**
     * Admin only: the requests waiting for intake, front (oldest) to rear.
     */
    public synchronized List<ServiceRequest> getIntakeQueue(User actor) {
        AccessGuard.requireAdmin(actor);
        if (intakeQueue == null) {
            rebuildIntakeQueue(actor);
        }
        return intakeQueue.toList();
    }

    /**
     * Admin only: exposes the queue so the DSA demonstration screen can show its
     * front/rear indexes and slots. Rebuilt from the database first.
     */
    public synchronized CircularQueue<ServiceRequest> getQueueForInspection(User actor) {
        rebuildIntakeQueue(actor);
        return intakeQueue;
    }

    /**
     * Admin only: accepts the oldest waiting request (dequeue) and moves it to Pending.
     *
     * <p>If a queued request was already handled elsewhere (its status is no longer
     * Submitted), it is skipped and the next one is taken.</p>
     *
     * @param actor the logged-in Admin
     * @return the accepted request, or empty if the queue is empty
     */
    public synchronized Optional<ServiceRequest> acceptNextRequest(User actor) {
        AccessGuard.requireAdmin(actor);
        if (intakeQueue == null) {
            rebuildIntakeQueue(actor);
        }
        while (!intakeQueue.isEmpty()) {
            ServiceRequest next = intakeQueue.dequeue();   // O(1): always the oldest request
            if (requestDAO.acceptIfPending(next.getId())) {
                next.setStatus(RequestStatus.UNDER_REVIEW);
                audit.recordChange(actor, AuditService.REQUEST_ACCEPT, AuditService.REQUEST, next.getRequestCode(),
                        RequestStatus.PENDING, RequestStatus.UNDER_REVIEW,
                        "Accepted from intake queue: Pending -> Under Review");
                notifications.notifyResident(next.getResidentId(), "Service request Under Review",
                        "Your request " + next.getRequestCode() + " is now being reviewed by the barangay office.",
                        AuditService.REQUEST, next.getRequestCode());
                return Optional.of(next);
            }
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------
    // Listing, sorting and searching
    // ------------------------------------------------------------------

    /** Resident only: the logged-in Resident's own requests. */
    public List<ServiceRequest> listMine(User actor, RequestStatus status, String text, SortOption sort) {
        int ownId = residentService.getOwnResidentId(actor);
        return sort(requestDAO.find(ownId, status, text, null, null), sort);
    }

    /** Admin only: all requests matching the optional filters, sorted with Merge Sort. */
    public List<ServiceRequest> listAll(User actor, RequestStatus status, String text,
                                        LocalDate from, LocalDate to, SortOption sort) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        return sort(requestDAO.find(null, status, text, from, to), sort);
    }

    /** Admin dashboard preview; loads only a small newest-first window. */
    public List<ServiceRequest> listRecent(User actor, int limit) {
        AccessGuard.requireAdmin(actor);
        int boundedLimit = Math.max(1, Math.min(limit, 20));
        return sort(requestDAO.findRecent(boundedLimit), SortOption.NEWEST);
    }

    /** Sorts requests with the custom Merge Sort (O(n log n), stable). */
    public List<ServiceRequest> sort(List<ServiceRequest> requests, SortOption sort) {
        return MergeSort.sort(requests, (sort == null ? SortOption.NEWEST : sort).comparator);
    }

    /**
     * Admin only: finds a request by its exact request number using Binary Search.
     *
     * @param actor the logged-in Admin
     * @param code  the request number, for example SR-000123
     * @param trace receives the Binary Search steps (may be null)
     * @return the request, or empty if not found
     */
    public Optional<ServiceRequest> findByCode(User actor, String code, List<String> trace) {
        AccessGuard.requireAdmin(actor);
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        // Binary Search requires a list sorted by the SAME key it searches for.
        List<ServiceRequest> sortedByCode = MergeSort.sort(
                requestDAO.find(null, null, null, null, null), BY_CODE);
        int index = BinarySearch.search(sortedByCode, code.trim().toUpperCase(Locale.ROOT),
                ServiceRequest::getRequestCode, trace);
        return index == BinarySearch.NOT_FOUND ? Optional.empty() : Optional.of(sortedByCode.get(index));
    }

    // ------------------------------------------------------------------
    // Status updates and details
    // ------------------------------------------------------------------

    /**
     * Admin only: changes the status of a request.
     *
     * @throws ValidationException if the change is not allowed
     */
    public ServiceRequest updateStatus(User actor, int requestId, RequestStatus newStatus, String remarks) {
        AccessGuard.requireAdmin(actor);
        ServiceRequest request = requireRequest(requestId);
        InputValidator.requireSelection(newStatus, "status");
        if (!request.getStatus().canChangeTo(newStatus)) {
            throw new ValidationException("A request cannot be changed from "
                    + request.getStatus() + " to " + newStatus + ".");
        }
        String cleanRemarks = InputValidator.optionalText(remarks, "Remarks", 500);
        if (newStatus == RequestStatus.REJECTED && cleanRemarks == null) {
            throw new ValidationException("Please enter the reason why the request is rejected.");
        }
        LocalDateTime closedAt = newStatus.isFinal() ? LocalDateTime.now().withNano(0) : null;
        String savedRemarks = cleanRemarks != null ? cleanRemarks : request.getAdminRemarks();
        requestDAO.updateStatus(requestId, newStatus, savedRemarks, closedAt);

        audit.recordChange(actor, AuditService.REQUEST_STATUS, AuditService.REQUEST, request.getRequestCode(),
                request.getStatus(), newStatus,
                request.getStatus() + " -> " + newStatus + (cleanRemarks == null ? "" : ": " + cleanRemarks));
        notifications.notifyResident(request.getResidentId(), "Service request " + newStatus,
                "Your request " + request.getRequestCode() + " (" + request.getRequestType() + ") is now "
                        + newStatus + "." + (newStatus == RequestStatus.REJECTED ? " Reason: " + cleanRemarks
                        : newStatus == RequestStatus.READY_FOR_RELEASE ? " You may claim it at the barangay office."
                        : cleanRemarks == null ? "" : " Remarks: " + cleanRemarks),
                AuditService.REQUEST, request.getRequestCode());
        request.setStatus(newStatus);
        request.setAdminRemarks(savedRemarks);
        request.setCompletedAt(closedAt);
        return request;
    }

    /** Admin or the owning Resident: one request by ID. */
    public ServiceRequest getById(User actor, int requestId) {
        ServiceRequest request = requireRequest(requestId);
        AccessGuard.requireLoggedIn(actor);
        if (actor.isResident()) {
            Resident owner = residentService.requireResident(request.getResidentId());
            AccessGuard.requireOwnerOrAdmin(actor, owner.getUserId());
        }
        return request;
    }

    /** Admin or the owning Resident: status history from the audit trail. */
    public List<AuditLog> getHistory(User actor, int requestId) {
        ServiceRequest request = getById(actor, requestId);
        return audit.getHistory(AuditService.REQUEST, request.getRequestCode());
    }

    private ServiceRequest requireRequest(int id) {
        return requestDAO.findById(id).orElseThrow(() -> new ValidationException("Service request not found."));
    }
}
