package com.barangayconnect.service;

import com.barangayconnect.algorithms.sorting.MergeSort;
import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.ComplaintDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.datastructures.priorityqueue.BinaryHeapPriorityQueue;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.AuditLog;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.validation.InputValidator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Handles complaint submission, prioritization, status updates and history.
 *
 * <p><b>DSA integration:</b> open complaints are loaded into a
 * {@link BinaryHeapPriorityQueue} ordered by {@link #TRIAGE_ORDER}. The Admin's
 * "Priority Queue" view and the "Handle next" action always take the top of the
 * heap, so the most urgent (and, within the same level, the oldest) complaint is
 * handled first. Lists are ordered with the custom {@link MergeSort}.</p>
 */
public class ComplaintService {

    public static final List<String> CATEGORIES = List.of(
            "Noise Complaint", "Neighbor Disputes", "Public Disturbance", "Property Disputes",
            "Theft and Robbery", "Vandalism", "Domestic Disputes", "Animal-Related Complaints",
            "Waste Management", "Environmental Issues", "Road and Traffic Issues", "Public Safety",
            "Alcohol-Related Complaints", "Community Violations", "Others");

    /** The category that asks the resident to type the category themselves. */
    public static final String OTHERS = "Others";

    /**
     * Heap ordering: higher priority first (Urgent, High, Normal, Low); if the
     * priority is the same, the complaint submitted earlier comes first; the ID
     * breaks any remaining tie so the order is always predictable.
     */
    public static final Comparator<Complaint> TRIAGE_ORDER =
            Comparator.comparingInt((Complaint c) -> c.getPriority().getRank())
                    .thenComparing(Complaint::getSubmittedAt)
                    .thenComparingInt(Complaint::getId);

    /** Sort options offered on complaint screens. */
    public enum SortOption {
        NEWEST("Newest first", Comparator.comparing(Complaint::getSubmittedAt).reversed()),
        OLDEST("Oldest first", Comparator.comparing(Complaint::getSubmittedAt)),
        PRIORITY("Priority (Urgent first)", TRIAGE_ORDER),
        CODE("Complaint No.", Comparator.comparing(Complaint::getComplaintCode));

        private final String label;
        private final Comparator<Complaint> comparator;

        SortOption(String label, Comparator<Complaint> comparator) {
            this.label = label;
            this.comparator = comparator;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ConnectionProvider db;
    private final ComplaintDAO complaintDAO;
    private final ResidentService residentService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final AttachmentService attachments;
    private final com.barangayconnect.dao.UserDAO userDAO;

    public ComplaintService(ConnectionProvider db, ComplaintDAO complaintDAO, ResidentService residentService,
                            AuditService audit, NotificationService notifications, AttachmentService attachments,
                            com.barangayconnect.dao.UserDAO userDAO) {
        this.db = db;
        this.complaintDAO = complaintDAO;
        this.residentService = residentService;
        this.audit = audit;
        this.notifications = notifications;
        this.attachments = attachments;
        this.userDAO = userDAO;
        // A resident may open evidence files only of their own complaints.
        attachments.registerResidentAccess(AttachmentService.COMPLAINT, (user, complaintId) ->
                complaintDAO.findById(complaintId).map(c -> isOwner(user, c)).orElse(false));
    }

    /** Files a complaint without evidence files. */
    public Complaint submit(User actor, Complaint input) {
        return submit(actor, input, List.of());
    }

    /**
     * Saves a new complaint.
     *
     * <p>A Resident always files for themselves: the resident ID is taken from
     * their own account (ignoring any value in {@code input}) and the priority is
     * set to Normal until the Admin reviews it. An Admin may record a complaint
     * for any active resident and may set the priority immediately.</p>
     *
     * @param actor the logged-in user
     * @param input the complaint details (residentId is used only for Admins)
     * @return the saved complaint with its generated complaint code
     */
    /**
     * Files a complaint with optional evidence files (photos or documents).
     * The complaint starts as <b>Pending</b>. The complaint and its files are saved in one
     * transaction; then the resident and the Admins are notified.
     */
    public Complaint submit(User actor, Complaint input, List<com.barangayconnect.model.PendingFile> evidence) {
        AccessGuard.requireLoggedIn(actor);
        Complaint c = new Complaint();
        if (actor.isResident()) {
            c.setResidentId(residentService.getOwnCompletedResidentId(actor));
            c.setPriority(PriorityLevel.NORMAL);
        } else {
            Resident resident = residentService.requireResident(input.getResidentId());
            if (!resident.isProfileCompleted() || !resident.hasName()) {
                throw new ValidationException("This resident has not completed their profile yet. "
                        + "Open the resident in Residents and fill in the personal details first.");
            }
            if (!resident.isActive()) {
                throw new ValidationException("Cannot file a complaint for a deactivated resident.");
            }
            c.setResidentId(resident.getId());
            c.setPriority(input.getPriority() == null ? PriorityLevel.NORMAL : input.getPriority());
        }
        String category = InputValidator.requireText(input.getCategory(), "Category", 40);
        if (!CATEGORIES.contains(category)) {
            throw new ValidationException("Please select a valid category.");
        }
        c.setCategory(category);
        if (OTHERS.equals(category)) {
            c.setCategoryOther(InputValidator.requireText(input.getCategoryOther(),
                    "Category (please specify)", 60));
        }
        c.setConfidential(input.isConfidential());
        attachments.validate(evidence, false);
        c.setSubject(InputValidator.requireText(input.getSubject(), "Subject", 120));
        c.setDescription(InputValidator.requireText(input.getDescription(), "Description", 2000));
        c.setLocation(InputValidator.requireText(input.getLocation(), "Location", 150));
        c.setIncidentDate(InputValidator.requireSelection(input.getIncidentDate(), "incident date"));
        InputValidator.requireNotFuture(c.getIncidentDate(), "Incident date");
        c.setStatus(ComplaintStatus.PENDING);
        c.setSubmittedAt(LocalDateTime.now().withNano(0));
        db.inTransaction(conn -> {
            int id = complaintDAO.insert(conn, c);
            attachments.saveAll(conn, AttachmentService.COMPLAINT, id, evidence, actor);
            return id;
        });
        audit.recordChange(actor, AuditService.COMPLAINT_CREATE, AuditService.COMPLAINT, c.getComplaintCode(),
                null, c.getStatus(), "Complaint filed: " + c.getSubject() + " [" + c.getPriority() + "]"
                        + (c.isConfidential() ? " (confidential)" : "")
                        + (evidence == null || evidence.isEmpty() ? "" : ", " + evidence.size() + " file(s)"));
        notifications.notifyResident(c.getResidentId(), "Complaint submitted",
                "Your complaint " + c.getComplaintCode() + " (" + c.getSubject() + ") was received and is Pending.",
                AuditService.COMPLAINT, c.getComplaintCode());
        notifications.notifyAdmins("New complaint " + c.getComplaintCode(),
                c.getDisplayCategory() + ": " + (c.isConfidential() ? "(confidential)" : c.getSubject()),
                AuditService.COMPLAINT, c.getComplaintCode());
        return c;
    }

    /**
     * Resident only: the logged-in Resident's own complaints.
     * Filtering by the Resident's own ID in SQL guarantees data isolation.
     */
    public List<Complaint> listMine(User actor, ComplaintStatus status, String text, SortOption sort) {
        int ownId = residentService.getOwnResidentId(actor);
        return sort(complaintDAO.find(ownId, status, null, text, null, null), sort);
    }

    /** Admin only: searches all complaints with optional filters. */
    public List<Complaint> listAll(User actor, ComplaintStatus status, PriorityLevel priority,
                                   String text, LocalDate from, LocalDate to, SortOption sort) {
        AccessGuard.requireAdmin(actor);
        InputValidator.requireDateRange(from, to);
        List<Complaint> complaints = complaintDAO.find(null, status, priority, text, from, to);
        // Confidential details stay hidden in lists; they are opened one at a time (and audited).
        for (Complaint c : complaints) {
            if (c.isConfidential()) {
                c.setDescription(CONFIDENTIAL_TEXT);
                c.setLocation(CONFIDENTIAL_TEXT);
            }
        }
        return sort(complaints, sort);
    }

    /** Admin dashboard preview; loads a bounded newest-first window and masks confidential details. */
    public List<Complaint> listRecent(User actor, int limit) {
        AccessGuard.requireAdmin(actor);
        int boundedLimit = Math.max(1, Math.min(limit, 20));
        List<Complaint> recent = complaintDAO.findRecent(boundedLimit);
        for (Complaint complaint : recent) {
            if (complaint.isConfidential()) {
                complaint.setDescription(CONFIDENTIAL_TEXT);
                complaint.setLocation(CONFIDENTIAL_TEXT);
            }
        }
        return sort(recent, SortOption.NEWEST);
    }

    public List<Complaint> sort(List<Complaint> complaints, SortOption sort) {
        return MergeSort.sort(complaints, (sort == null ? SortOption.NEWEST : sort).comparator);
    }

    /**
     * Admin only: builds the complaint priority queue from all open complaints.
     * n inserts of O(log n) each = O(n log n).
     *
     * @param actor the logged-in Admin
     * @return a binary heap whose top is the complaint to handle next
     */
    public BinaryHeapPriorityQueue<Complaint> buildTriageQueue(User actor) {
        AccessGuard.requireAdmin(actor);
        BinaryHeapPriorityQueue<Complaint> heap = new BinaryHeapPriorityQueue<>(TRIAGE_ORDER);
        for (Complaint complaint : complaintDAO.findOpen()) {
            heap.insert(complaint);
        }
        return heap;
    }

    /**
     * Admin only: open complaints in the exact order they should be handled,
     * produced by repeatedly extracting the top of the heap.
     */
    public List<Complaint> getTriageOrder(User actor) {
        return buildTriageQueue(actor).toPriorityOrderList();
    }

    /**
     * Admin only: the single complaint that should be handled next (heap peek, O(1)
     * after the heap is built).
     *
     * @return the most urgent open complaint, or {@code null} if none are open
     */
    public Complaint peekMostUrgent(User actor) {
        BinaryHeapPriorityQueue<Complaint> heap = buildTriageQueue(actor);
        return heap.isEmpty() ? null : heap.peek();
    }

    /**
     * Admin only: changes the status of a complaint and records remarks.
     *
     * @throws ValidationException if the change is not allowed (for example reopening a resolved complaint)
     */
    public Complaint updateStatus(User actor, int complaintId, ComplaintStatus newStatus, String remarks) {
        AccessGuard.requireAdmin(actor);
        Complaint complaint = requireComplaint(complaintId);
        InputValidator.requireSelection(newStatus, "status");
        if (!complaint.getStatus().canChangeTo(newStatus)) {
            throw new ValidationException("A complaint cannot be changed from "
                    + complaint.getStatus() + " to " + newStatus + ".");
        }
        String cleanRemarks = InputValidator.optionalText(remarks, "Remarks", 500);
        if (newStatus == ComplaintStatus.REJECTED && cleanRemarks == null) {
            throw new ValidationException("Please enter the reason why the complaint is rejected.");
        }
        LocalDateTime closedAt = newStatus.isFinal() ? LocalDateTime.now().withNano(0) : null;
        String savedRemarks = cleanRemarks != null ? cleanRemarks : complaint.getAdminRemarks();
        complaintDAO.updateStatus(complaintId, newStatus, savedRemarks, closedAt);
        audit.recordChange(actor, AuditService.COMPLAINT_STATUS, AuditService.COMPLAINT, complaint.getComplaintCode(),
                complaint.getStatus(), newStatus,
                complaint.getStatus() + " -> " + newStatus + (cleanRemarks == null ? "" : ": " + cleanRemarks));
        notifications.notifyResident(complaint.getResidentId(), "Complaint " + newStatus,
                "Your complaint " + complaint.getComplaintCode() + " is now " + newStatus + "."
                        + (newStatus == ComplaintStatus.REJECTED ? " Reason: " + cleanRemarks
                        : cleanRemarks == null ? "" : " Remarks: " + cleanRemarks),
                AuditService.COMPLAINT, complaint.getComplaintCode());
        complaint.setStatus(newStatus);
        complaint.setAdminRemarks(savedRemarks);
        complaint.setResolvedAt(closedAt);
        return complaint;
    }

    /**
     * Admin only: assigns a priority level. Closed complaints keep their final priority.
     */
    public Complaint setPriority(User actor, int complaintId, PriorityLevel priority) {
        AccessGuard.requireAdmin(actor);
        Complaint complaint = requireComplaint(complaintId);
        InputValidator.requireSelection(priority, "priority");
        if (!complaint.isOpen()) {
            throw new ValidationException("The priority of a closed complaint cannot be changed.");
        }
        if (complaint.getPriority() == priority) {
            return complaint;
        }
        complaintDAO.updatePriority(complaintId, priority);
        audit.record(actor, AuditService.COMPLAINT_PRIORITY, AuditService.COMPLAINT, complaint.getComplaintCode(),
                "Priority " + complaint.getPriority() + " -> " + priority);
        complaint.setPriority(priority);
        return complaint;
    }

    /**
     * Admin or the owning Resident: one complaint by ID.
     */
    public Complaint getById(User actor, int complaintId) {
        Complaint complaint = requireComplaint(complaintId);
        requireAccess(actor, complaint);
        return complaint;
    }

    /**
     * Admin or the owning Resident: status history of a complaint
     * (taken from the audit trail entries for that complaint code).
     */
    public List<AuditLog> getHistory(User actor, int complaintId) {
        Complaint complaint = getById(actor, complaintId);
        return audit.getHistory(AuditService.COMPLAINT, complaint.getComplaintCode());
    }

    /**
     * Admin: assigns the complaint to an Admin account to handle it (null clears the assignment).
     */
    public Complaint assign(User actor, int complaintId, Integer adminUserId) {
        AccessGuard.requireAdmin(actor);
        Complaint complaint = requireComplaint(complaintId);
        String newName = null;
        if (adminUserId != null) {
            User handler = userDAO.findById(adminUserId)
                    .filter(u -> u.isAdmin() && u.isActive())
                    .orElseThrow(() -> new ValidationException("Please choose an active Admin account."));
            newName = handler.getFullName();
        }
        complaintDAO.updateAssignment(complaintId, adminUserId);
        audit.recordChange(actor, AuditService.COMPLAINT_ASSIGN, AuditService.COMPLAINT, complaint.getComplaintCode(),
                complaint.getAssignedAdminName(), newName,
                newName == null ? "Assignment cleared" : "Assigned to " + newName);
        complaint.setAssignedAdminId(adminUserId);
        complaint.setAssignedAdminName(newName);
        return complaint;
    }

    /** Admin accounts a complaint can be assigned to. */
    public List<User> listHandlers(User actor) {
        AccessGuard.requireAdmin(actor);
        return userDAO.findAdmins();
    }

    /**
     * Opens a complaint for viewing. For a <b>confidential</b> complaint the Admin sees the
     * description, location and evidence only after confirming, and every such view is recorded
     * in the audit trail. The resident who filed it always sees their own complaint.
     *
     * @param revealConfidential the Admin confirmed opening the confidential details
     */
    public Complaint getDetails(User actor, int complaintId, boolean revealConfidential) {
        Complaint complaint = getById(actor, complaintId);
        if (actor.isAdmin() && complaint.isConfidential()) {
            if (!revealConfidential) {
                complaint.setDescription(CONFIDENTIAL_TEXT);
                complaint.setLocation(CONFIDENTIAL_TEXT);
            } else {
                audit.record(actor, AuditService.CONFIDENTIAL_VIEW, AuditService.COMPLAINT,
                        complaint.getComplaintCode(), "Confidential complaint details opened");
            }
        }
        return complaint;
    }

    /** Text shown instead of confidential details until the Admin chooses to open them. */
    public static final String CONFIDENTIAL_TEXT = "(Confidential - use \"Open confidential details\" to view)";

    /** Evidence files of a complaint (owner or Admin; confidential evidence only after revealing). */
    public List<com.barangayconnect.model.Attachment> getEvidence(User actor, int complaintId,
                                                                  boolean revealConfidential) {
        Complaint complaint = getById(actor, complaintId);
        if (actor.isAdmin() && complaint.isConfidential() && !revealConfidential) {
            return List.of();
        }
        return attachments.listFor(actor, AttachmentService.COMPLAINT, complaintId);
    }

    private boolean isOwner(User user, Complaint complaint) {
        Resident owner = residentService.requireResident(complaint.getResidentId());
        return owner.getUserId() != null && owner.getUserId() == user.getId();
    }

    private void requireAccess(User actor, Complaint complaint) {
        AccessGuard.requireLoggedIn(actor);
        if (actor.isResident()) {
            Resident owner = residentService.requireResident(complaint.getResidentId());
            AccessGuard.requireOwnerOrAdmin(actor, owner.getUserId());
        }
    }

    private Complaint requireComplaint(int id) {
        return complaintDAO.findById(id).orElseThrow(() -> new ValidationException("Complaint not found."));
    }
}
