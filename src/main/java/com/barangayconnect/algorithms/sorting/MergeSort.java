package com.barangayconnect.algorithms.sorting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A student-implemented, reusable Merge Sort.
 *
 * <h2>How it works (divide and conquer)</h2>
 * <ol>
 *   <li><b>Divide:</b> split the range into a left half and a right half.</li>
 *   <li><b>Conquer:</b> sort each half recursively. A range of size 0 or 1 is
 *       already sorted (the base case).</li>
 *   <li><b>Merge:</b> combine the two sorted halves by repeatedly taking the
 *       smaller front item. Because each half is already sorted, one pass is enough.</li>
 * </ol>
 *
 * <h2>Why Merge Sort?</h2>
 * <ul>
 *   <li>It is always O(n log n), even for already sorted or reversed input.</li>
 *   <li>It is <b>stable</b>: items that compare as equal keep their original
 *       order (the merge takes from the left half when values are equal).
 *       This matters when sorting requests by status, because requests with the
 *       same status stay in their previous order.</li>
 * </ul>
 *
 * <h2>Complexity</h2>
 * <ul>
 *   <li>Best, average and worst time: <b>O(n log n)</b> - there are log n levels
 *       of splitting and each level merges n items in total.</li>
 *   <li>Auxiliary space: <b>O(n)</b> for the temporary buffer used during merging,
 *       plus O(log n) for the recursion stack.</li>
 * </ul>
 *
 * <p>In BarangayConnect it sorts service requests by submission date (and other
 * fields), complaints and residents for display, and prepares the sorted list
 * that Binary Search needs.</p>
 */
public final class MergeSort {

    private MergeSort() {
        // Utility class: use the static sort method.
    }

    /**
     * Returns a new sorted list; the input list is not modified.
     *
     * @param input      the items to sort
     * @param comparator defines the sort order
     * @param <T>        the item type
     * @return a new list containing the same items in sorted order
     */
    public static <T> List<T> sort(List<T> input, Comparator<? super T> comparator) {
        @SuppressWarnings("unchecked")
        T[] items = (T[]) input.toArray();
        if (items.length > 1) {
            // One shared buffer is allocated once instead of once per merge.
            @SuppressWarnings("unchecked")
            T[] buffer = (T[]) new Object[items.length];
            mergeSort(items, buffer, 0, items.length - 1, comparator);
        }
        List<T> result = new ArrayList<>(items.length);
        for (T item : items) {
            result.add(item);
        }
        return result;
    }

    /**
     * Recursively sorts {@code items[left..right]} (both ends inclusive).
     */
    private static <T> void mergeSort(T[] items, T[] buffer, int left, int right,
                                      Comparator<? super T> comparator) {
        if (left >= right) {
            return; // base case: zero or one item is already sorted
        }
        int middle = left + (right - left) / 2; // avoids int overflow of (left + right)
        mergeSort(items, buffer, left, middle, comparator);
        mergeSort(items, buffer, middle + 1, right, comparator);

        // Optimization: if the halves are already in order, no merge is needed.
        if (comparator.compare(items[middle], items[middle + 1]) <= 0) {
            return;
        }
        merge(items, buffer, left, middle, right, comparator);
    }

    /**
     * Merges two sorted neighbouring ranges: {@code [left..middle]} and
     * {@code [middle+1..right]}.
     */
    private static <T> void merge(T[] items, T[] buffer, int left, int middle, int right,
                                  Comparator<? super T> comparator) {
        // Copy the range to the buffer so we can write the merged result back into items.
        System.arraycopy(items, left, buffer, left, right - left + 1);

        int i = left;        // next unused item in the left half
        int j = middle + 1;  // next unused item in the right half
        int k = left;        // next position to fill in items

        while (i <= middle && j <= right) {
            // "<= 0" takes from the left half on ties, which keeps the sort stable.
            if (comparator.compare(buffer[i], buffer[j]) <= 0) {
                items[k++] = buffer[i++];
            } else {
                items[k++] = buffer[j++];
            }
        }
        // Copy whatever is left in the left half. Leftover right-half items
        // are already in their correct final positions.
        while (i <= middle) {
            items[k++] = buffer[i++];
        }
    }
}
