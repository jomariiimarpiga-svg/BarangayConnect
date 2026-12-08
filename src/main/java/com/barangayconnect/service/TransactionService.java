package com.barangayconnect.service;

import com.barangayconnect.algorithms.sorting.MergeSort;
import com.barangayconnect.model.Transaction;
import com.barangayconnect.model.User;
import com.barangayconnect.security.AccessGuard;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * My Activities (formerly "My Transactions"): one combined history of a resident's complaints, service requests,
 * appointments, emergency reports, lost and found reports and feedback.
 *
 * <p>Every row comes from the resident's own records of one module (each module service
 * already limits the list to the logged-in resident), so a record appears exactly once and
 * never belongs to another resident.</p>
 */
public class TransactionService {

    public enum Sort {
        NEWEST("Newest first"), OLDEST("Oldest first"), RECENTLY_UPDATED("Recently updated");

        private final String label;

        Sort(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ComplaintService complaints;
    private final ServiceRequestService requests;
    private final AppointmentService appointments;
    private final EmergencyReportService emergencies;
    private final LostFoundService lostFound;
    private final FeedbackService feedback;

    public TransactionService(ComplaintService complaints, ServiceRequestService requests,
                              AppointmentService appointments, EmergencyReportService emergencies,
                              LostFoundService lostFound, FeedbackService feedback) {
        this.complaints = complaints;
        this.requests = requests;
        this.appointments = appointments;
        this.emergencies = emergencies;
        this.lostFound = lostFound;
        this.feedback = feedback;
    }

    /**
     * @param kind   only this type, or null for all
     * @param status only rows whose status text matches (for example "Pending"), or null
     * @param text   searched in code and title, or null
     */
    public List<Transaction> listMine(User actor, Transaction.Kind kind, String status, String text, Sort sort) {
        AccessGuard.requireResident(actor);
        List<Transaction> all = new ArrayList<>();
        if (kind == null || kind == Transaction.Kind.COMPLAINT) {
            complaints.listMine(actor, null, null, null).forEach(c -> all.add(new Transaction(
                    Transaction.Kind.COMPLAINT, c.getId(), c.getComplaintCode(),
                    c.getDisplayCategory() + ": " + c.getSubject(), c.getStatus().toString(), c.getSubmittedAt(),
                    c.getUpdatedAt())));
        }
        if (kind == null || kind == Transaction.Kind.SERVICE_REQUEST) {
            requests.listMine(actor, null, null, null).forEach(s -> all.add(new Transaction(
                    Transaction.Kind.SERVICE_REQUEST, s.getId(), s.getRequestCode(),
                    s.getRequestType() + ": " + s.getPurpose(), s.getStatus().toString(), s.getSubmittedAt(),
                    s.getUpdatedAt())));
        }
        if (kind == null || kind == Transaction.Kind.APPOINTMENT) {
            appointments.listMine(actor, null, null).forEach(a -> all.add(new Transaction(
                    Transaction.Kind.APPOINTMENT, a.id(), a.code(), a.purpose() + " on " + a.date() + " " + a.start(),
                    a.status().toString(), a.createdAt(), a.updatedAt())));
        }
        if (kind == null || kind == Transaction.Kind.EMERGENCY) {
            emergencies.listMine(actor, null, null).forEach(e -> all.add(new Transaction(
                    Transaction.Kind.EMERGENCY, e.id(), e.code(), e.category() + " at " + e.location(),
                    e.status().toString(), e.submittedAt(), e.updatedAt())));
        }
        if (kind == null || kind == Transaction.Kind.LOST_FOUND) {
            lostFound.listMine(actor, null, null).forEach(l -> all.add(new Transaction(
                    Transaction.Kind.LOST_FOUND, l.id(), l.code(), l.type() + ": " + l.itemName(),
                    l.status().toString(), l.submittedAt(), l.updatedAt())));
        }
        if (kind == null || kind == Transaction.Kind.FEEDBACK) {
            feedback.listMine(actor, null, null).forEach(f -> all.add(new Transaction(
                    Transaction.Kind.FEEDBACK, f.id(), f.code(), f.type() + ": " + f.subject(),
                    f.status().toString(), f.submittedAt(), f.updatedAt())));
        }
        String needle = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        List<Transaction> filtered = all.stream()
                .filter(t -> status == null || t.status().equalsIgnoreCase(status))
                .filter(t -> needle.isEmpty() || t.code().toLowerCase(Locale.ROOT).contains(needle)
                        || t.title().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
        Comparator<Transaction> bySubmitted = Comparator.comparing(Transaction::submittedAt,
                Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())).thenComparing(Transaction::code);
        Comparator<Transaction> order = switch (sort == null ? Sort.NEWEST : sort) {
            case NEWEST -> bySubmitted.reversed();
            case OLDEST -> bySubmitted;
            case RECENTLY_UPDATED -> Comparator.comparing(Transaction::updatedAt,
                    Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())).reversed();
        };
        return MergeSort.sort(filtered, order);
    }
}
