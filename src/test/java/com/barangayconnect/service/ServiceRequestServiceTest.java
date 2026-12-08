package com.barangayconnect.service;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.model.ServiceRequest;
import com.barangayconnect.model.User;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Integration tests: request submission, FIFO intake queue, Binary Search and isolation. */
class ServiceRequestServiceTest {

    private AppContext context;
    private ServiceRequestService requests;
    private User admin;
    private User juan;
    private User maria;

    @BeforeEach
    void setUp() {
        context = TestDatabase.freshContext();
        requests = context.getServiceRequestService();
        admin = TestDatabase.createAdmin(context, "admin");
        juan = TestDatabase.registerAndLogin(context, "juan", "Juan", "Luna");
        maria = TestDatabase.registerAndLogin(context, "maria", "Maria", "Clara");
    }

    private static ServiceRequest input(String type, String purpose) {
        ServiceRequest s = new ServiceRequest();
        s.setRequestType(type);
        s.setPurpose(purpose);
        return s;
    }

    @Test
    void submissionGetsCodeAndPendingStatus() {
        ServiceRequest saved = requests.submit(juan, input("Barangay Clearance", "Employment"));
        assertEquals("SR-000001", saved.getRequestCode());
        assertEquals(RequestStatus.PENDING, saved.getStatus());
    }

    @Test
    void intakeQueueAcceptsRequestsInFifoOrder() {
        ServiceRequest first = requests.submit(juan, input("Barangay Clearance", "1"));
        ServiceRequest second = requests.submit(maria, input("Barangay ID", "2"));
        requests.rebuildIntakeQueue(admin);
        ServiceRequest third = requests.submit(juan, input("Certificate of Residency", "3")); // enqueued live

        assertEquals(List.of(first.getId(), second.getId(), third.getId()),
                requests.getIntakeQueue(admin).stream().map(ServiceRequest::getId).toList());

        assertEquals(first.getId(), requests.acceptNextRequest(admin).orElseThrow().getId());
        assertEquals(second.getId(), requests.acceptNextRequest(admin).orElseThrow().getId());
        assertEquals(third.getId(), requests.acceptNextRequest(admin).orElseThrow().getId());
        assertTrue(requests.acceptNextRequest(admin).isEmpty());
        assertEquals(RequestStatus.UNDER_REVIEW, requests.getById(admin, first.getId()).getStatus());
    }

    @Test
    void queueSkipsRequestsAlreadyHandledManually() {
        ServiceRequest first = requests.submit(juan, input("Barangay Clearance", "1"));
        ServiceRequest second = requests.submit(juan, input("Barangay Clearance", "2"));
        requests.rebuildIntakeQueue(admin);
        requests.updateStatus(admin, first.getId(), RequestStatus.REJECTED, "Incomplete");

        assertEquals(second.getId(), requests.acceptNextRequest(admin).orElseThrow().getId());
    }

    @Test
    void binarySearchFindsRequestByCode() {
        for (int i = 0; i < 40; i++) {
            requests.submit(i % 2 == 0 ? juan : maria, input("Barangay Clearance", "Purpose " + i));
        }
        List<String> trace = new ArrayList<>();
        ServiceRequest found = requests.findByCode(admin, "sr-000027", trace).orElseThrow();
        assertEquals("Purpose 26", found.getPurpose());
        assertTrue(trace.size() <= 6, "40 items need at most 6 steps");
        assertTrue(requests.findByCode(admin, "SR-000999", null).isEmpty());
        assertThrows(AuthorizationException.class, () -> requests.findByCode(juan, "SR-000001", null));
    }

    @Test
    void residentsOnlySeeTheirOwnRequests() {
        requests.submit(juan, input("Barangay Clearance", "Mine"));
        ServiceRequest mariaRequest = requests.submit(maria, input("Barangay ID", "Hers"));

        assertEquals(1, requests.listMine(juan, null, null, null).size());
        assertEquals("Mine", requests.listMine(juan, null, null, null).get(0).getPurpose());
        assertThrows(AuthorizationException.class, () -> requests.getById(juan, mariaRequest.getId()));
        assertThrows(AuthorizationException.class, () -> requests.listAll(juan, null, null, null, null, null));
        assertThrows(AuthorizationException.class, () -> requests.acceptNextRequest(juan));
    }

    @Test
    void statusMovesForwardOnly() {
        ServiceRequest saved = requests.submit(juan, input("Barangay Clearance", "Work"));
        // Steps cannot be skipped: Pending cannot jump to Processing.
        assertThrows(ValidationException.class,
                () -> requests.updateStatus(admin, saved.getId(), RequestStatus.PROCESSING, null));
        requests.updateStatus(admin, saved.getId(), RequestStatus.UNDER_REVIEW, null);
        requests.updateStatus(admin, saved.getId(), RequestStatus.APPROVED, null);
        requests.updateStatus(admin, saved.getId(), RequestStatus.PROCESSING, null);
        assertThrows(ValidationException.class,
                () -> requests.updateStatus(admin, saved.getId(), RequestStatus.PENDING, null));
        requests.updateStatus(admin, saved.getId(), RequestStatus.READY_FOR_RELEASE, null);
        ServiceRequest done = requests.updateStatus(admin, saved.getId(), RequestStatus.COMPLETED, "Released");
        assertNotNull(done.getCompletedAt());
        assertThrows(ValidationException.class,
                () -> requests.updateStatus(admin, saved.getId(), RequestStatus.REJECTED, "too late"));
        assertThrows(AuthorizationException.class,
                () -> requests.updateStatus(juan, saved.getId(), RequestStatus.COMPLETED, null));
    }

    @Test
    void sortingByDateUsesMergeSort() {
        requests.submit(juan, input("Barangay Clearance", "A"));
        requests.submit(juan, input("Barangay ID", "B"));
        requests.submit(juan, input("Certificate of Indigency", "C"));

        List<ServiceRequest> oldest = requests.listAll(admin, null, null, null, null,
                ServiceRequestService.SortOption.OLDEST);
        List<ServiceRequest> newest = requests.listAll(admin, null, null, null, null,
                ServiceRequestService.SortOption.NEWEST);
        assertEquals("A", oldest.get(0).getPurpose());
        assertEquals("C", newest.get(0).getPurpose());
        assertEquals("Barangay Clearance", requests.listAll(admin, null, null, null, null,
                ServiceRequestService.SortOption.TYPE).get(0).getRequestType());
    }

    @Test
    void invalidRequestTypeIsRejected() {
        assertThrows(ValidationException.class, () -> requests.submit(juan, input("Free money", "x")));
        assertThrows(ValidationException.class, () -> requests.submit(juan, input("Barangay ID", "")));
    }
}
