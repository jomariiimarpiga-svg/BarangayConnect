package com.barangayconnect.algorithms;

import com.barangayconnect.algorithms.sorting.MergeSort;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MergeSortTest {

    @Test
    void sortsRandomNumbers() {
        Random random = new Random(7);
        List<Integer> input = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            input.add(random.nextInt(10_000));
        }
        List<Integer> sorted = MergeSort.sort(input, Comparator.naturalOrder());

        assertEquals(input.size(), sorted.size());
        for (int i = 1; i < sorted.size(); i++) {
            assertTrue(sorted.get(i - 1) <= sorted.get(i));
        }
    }

    @Test
    void handlesEmptySingleAndAlreadySortedLists() {
        assertEquals(List.of(), MergeSort.sort(List.<Integer>of(), Comparator.naturalOrder()));
        assertEquals(List.of(1), MergeSort.sort(List.of(1), Comparator.naturalOrder()));
        assertEquals(List.of(1, 2, 3), MergeSort.sort(List.of(1, 2, 3), Comparator.naturalOrder()));
        assertEquals(List.of(1, 2, 3), MergeSort.sort(List.of(3, 2, 1), Comparator.naturalOrder()));
    }

    @Test
    void sortsInDescendingOrderWithReversedComparator() {
        List<Integer> sorted = MergeSort.sort(List.of(2, 9, 4), Comparator.reverseOrder());
        assertEquals(List.of(9, 4, 2), sorted);
    }

    @Test
    void doesNotModifyInputList() {
        List<Integer> input = new ArrayList<>(List.of(3, 1, 2));
        MergeSort.sort(input, Comparator.naturalOrder());
        assertEquals(List.of(3, 1, 2), input);
    }

    @Test
    void isStableForEqualKeys() {
        // Records with the same status must keep their original relative order.
        List<String[]> records = List.of(
                new String[]{"PENDING", "first"},
                new String[]{"COMPLETED", "a"},
                new String[]{"PENDING", "second"},
                new String[]{"COMPLETED", "b"},
                new String[]{"PENDING", "third"});

        List<String[]> sorted = MergeSort.sort(records, Comparator.comparing(r -> r[0]));

        assertEquals("a", sorted.get(0)[1]);
        assertEquals("b", sorted.get(1)[1]);
        assertEquals("first", sorted.get(2)[1]);
        assertEquals("second", sorted.get(3)[1]);
        assertEquals("third", sorted.get(4)[1]);
    }
}
