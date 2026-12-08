package com.barangayconnect.algorithms;

import com.barangayconnect.algorithms.searching.BinarySearch;
import com.barangayconnect.algorithms.sorting.MergeSort;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class BinarySearchTest {

    private static final Function<String, String> IDENTITY = s -> s;

    @Test
    void findsEveryExistingKey() {
        List<String> codes = new ArrayList<>();
        for (int i = 1; i <= 1000; i++) {
            codes.add(String.format("SR-%06d", i));
        }
        for (int i = 0; i < codes.size(); i++) {
            assertEquals(i, BinarySearch.search(codes, codes.get(i), IDENTITY));
        }
    }

    @Test
    void returnsNotFoundForMissingKeys() {
        List<String> codes = List.of("SR-000002", "SR-000004", "SR-000006");
        assertEquals(BinarySearch.NOT_FOUND, BinarySearch.search(codes, "SR-000001", IDENTITY));
        assertEquals(BinarySearch.NOT_FOUND, BinarySearch.search(codes, "SR-000005", IDENTITY));
        assertEquals(BinarySearch.NOT_FOUND, BinarySearch.search(codes, "SR-000009", IDENTITY));
        assertEquals(BinarySearch.NOT_FOUND, BinarySearch.search(codes, null, IDENTITY));
    }

    @Test
    void handlesEmptyAndSingleItemLists() {
        assertEquals(BinarySearch.NOT_FOUND, BinarySearch.search(List.<String>of(), "X", IDENTITY));
        assertEquals(0, BinarySearch.search(List.of("X"), "X", IDENTITY));
    }

    @Test
    void worksAfterSortingWithMergeSort() {
        List<String> unsorted = List.of("RES-00031", "RES-00002", "RES-00450", "RES-00017");
        List<String> sorted = MergeSort.sort(unsorted, Comparator.naturalOrder());
        int index = BinarySearch.search(sorted, "RES-00017", IDENTITY);
        assertEquals("RES-00017", sorted.get(index));
    }

    @Test
    void needsAtMostLogNComparisons() {
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < 1024; i++) {
            numbers.add(i);
        }
        List<String> trace = new ArrayList<>();
        BinarySearch.search(numbers, 1023, n -> n, trace);
        // log2(1024) = 10, plus one for the final match.
        assertTrue(trace.size() <= 11, "Took " + trace.size() + " steps");
    }
}
