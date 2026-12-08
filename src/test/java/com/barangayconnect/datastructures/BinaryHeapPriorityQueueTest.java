package com.barangayconnect.datastructures;

import com.barangayconnect.datastructures.priorityqueue.BinaryHeapPriorityQueue;
import com.barangayconnect.model.Complaint;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.service.ComplaintService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BinaryHeapPriorityQueueTest {

    @Test
    void extractsSmallestFirstWithNaturalOrder() {
        BinaryHeapPriorityQueue<Integer> heap = new BinaryHeapPriorityQueue<>(Comparator.naturalOrder());
        for (int value : new int[]{5, 3, 8, 1, 9, 2}) {
            heap.insert(value);
        }
        assertEquals(1, heap.peek());
        assertEquals(List.of(1, 2, 3, 5, 8, 9), drain(heap));
    }

    @Test
    void heapPropertyHoldsAfterEveryOperation() {
        BinaryHeapPriorityQueue<Integer> heap = new BinaryHeapPriorityQueue<>(Comparator.naturalOrder());
        Random random = new Random(42);
        for (int i = 0; i < 1000; i++) {
            heap.insert(random.nextInt(500));
            assertTrue(heap.isValidHeap());
        }
        int previous = Integer.MIN_VALUE;
        while (!heap.isEmpty()) {
            int value = heap.extractTop();
            assertTrue(value >= previous, "Values must come out in priority order");
            assertTrue(heap.isValidHeap());
            previous = value;
        }
    }

    @Test
    void complaintsAreOrderedByPriorityThenAge() {
        BinaryHeapPriorityQueue<Complaint> heap =
                new BinaryHeapPriorityQueue<>(ComplaintService.TRIAGE_ORDER);
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 8, 0);

        heap.insert(complaint(1, PriorityLevel.LOW, base));
        heap.insert(complaint(2, PriorityLevel.URGENT, base.plusDays(3)));
        heap.insert(complaint(3, PriorityLevel.NORMAL, base));
        heap.insert(complaint(4, PriorityLevel.URGENT, base.plusDays(1))); // older urgent
        heap.insert(complaint(5, PriorityLevel.HIGH, base));

        List<Integer> order = new ArrayList<>();
        while (!heap.isEmpty()) {
            order.add(heap.extractTop().getId());
        }
        assertEquals(List.of(4, 2, 5, 3, 1), order);
    }

    @Test
    void toPriorityOrderListDoesNotChangeTheQueue() {
        BinaryHeapPriorityQueue<Integer> heap = new BinaryHeapPriorityQueue<>(Comparator.naturalOrder());
        heap.insert(4);
        heap.insert(1);
        heap.insert(3);
        assertEquals(List.of(1, 3, 4), heap.toPriorityOrderList());
        assertEquals(3, heap.size());
        assertEquals(1, heap.peek());
    }

    @Test
    void emptyQueueThrows() {
        BinaryHeapPriorityQueue<Integer> heap = new BinaryHeapPriorityQueue<>(Comparator.naturalOrder());
        assertThrows(NoSuchElementException.class, heap::peek);
        assertThrows(NoSuchElementException.class, heap::extractTop);
    }

    private static Complaint complaint(int id, PriorityLevel priority, LocalDateTime submittedAt) {
        Complaint complaint = new Complaint();
        complaint.setId(id);
        complaint.setPriority(priority);
        complaint.setSubmittedAt(submittedAt);
        return complaint;
    }

    private static <T> List<T> drain(BinaryHeapPriorityQueue<T> heap) {
        List<T> result = new ArrayList<>();
        while (!heap.isEmpty()) {
            result.add(heap.extractTop());
        }
        return result;
    }
}
