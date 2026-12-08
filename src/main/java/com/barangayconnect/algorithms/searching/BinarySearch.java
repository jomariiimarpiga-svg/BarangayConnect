package com.barangayconnect.algorithms.searching;

import java.util.List;
import java.util.function.Function;

/**
 * A student-implemented iterative Binary Search.
 *
 * <h2>Why the input must be sorted</h2>
 * <p>Binary Search compares the target with the middle item and then throws
 * away the half that cannot contain the target. This is only correct if the
 * list is sorted by <b>the same key</b> that is being searched. For example,
 * a list sorted by submission date cannot be searched by request code.
 * The caller must sort first (BarangayConnect uses {@code MergeSort}).</p>
 *
 * <h2>Steps</h2>
 * <ol>
 *   <li>Start with the whole range: {@code low = 0}, {@code high = n - 1}.</li>
 *   <li>Look at the middle item.</li>
 *   <li>If it matches, return its index. If the target is smaller, search the
 *       left half ({@code high = mid - 1}); otherwise search the right half
 *       ({@code low = mid + 1}).</li>
 *   <li>Stop when the range is empty ({@code low > high}): the key is missing.</li>
 * </ol>
 *
 * <h2>Complexity</h2>
 * <ul>
 *   <li>Best: <b>O(1)</b> - the first middle item matches.</li>
 *   <li>Average and worst: <b>O(log n)</b> - the range halves every step, so
 *       1,000 records need at most 10 comparisons.</li>
 *   <li>Auxiliary space: <b>O(1)</b> - the iterative version uses only a few
 *       index variables (no recursion stack).</li>
 * </ul>
 */
public final class BinarySearch {

    /** Index returned when the key is not found. */
    public static final int NOT_FOUND = -1;

    private BinarySearch() {
        // Utility class: use the static search methods.
    }

    /**
     * Searches a list that is sorted in ascending order by {@code keyExtractor}.
     *
     * @param sortedItems  items sorted ascending by the extracted key
     * @param target       the key to look for
     * @param keyExtractor gets the key from an item (for example {@code ServiceRequest::getRequestCode})
     * @param <T>          the item type
     * @param <K>          the key type
     * @return the index of a matching item, or {@link #NOT_FOUND}
     */
    public static <T, K extends Comparable<? super K>> int search(
            List<T> sortedItems, K target, Function<T, K> keyExtractor) {
        return search(sortedItems, target, keyExtractor, null);
    }

    /**
     * Same as {@link #search(List, Comparable, Function)} but records every step
     * so the DSA demonstration screen can show how the range shrinks.
     *
     * @param sortedItems  items sorted ascending by the extracted key
     * @param target       the key to look for
     * @param keyExtractor gets the key from an item
     * @param trace        receives one line per comparison; may be {@code null}
     * @param <T>          the item type
     * @param <K>          the key type
     * @return the index of a matching item, or {@link #NOT_FOUND}
     */
    public static <T, K extends Comparable<? super K>> int search(
            List<T> sortedItems, K target, Function<T, K> keyExtractor, List<String> trace) {
        if (target == null) {
            return NOT_FOUND;
        }
        int low = 0;
        int high = sortedItems.size() - 1;
        int step = 1;

        while (low <= high) {
            int mid = low + (high - low) / 2; // avoids int overflow of (low + high)
            K midKey = keyExtractor.apply(sortedItems.get(mid));
            int comparison = target.compareTo(midKey);

            if (trace != null) {
                trace.add(String.format("Step %d: low=%d, mid=%d, high=%d, mid key=%s -> %s",
                        step++, low, mid, high, midKey,
                        comparison == 0 ? "FOUND" : comparison < 0 ? "go left" : "go right"));
            }

            if (comparison == 0) {
                return mid;
            } else if (comparison < 0) {
                high = mid - 1; // target is smaller: it can only be in the left half
            } else {
                low = mid + 1;  // target is larger: it can only be in the right half
            }
        }
        return NOT_FOUND;
    }
}
