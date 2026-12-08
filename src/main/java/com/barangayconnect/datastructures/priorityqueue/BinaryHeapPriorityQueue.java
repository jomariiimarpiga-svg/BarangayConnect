package com.barangayconnect.datastructures.priorityqueue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * A student-implemented priority queue stored as an array-based binary heap.
 *
 * <h2>How the heap is stored</h2>
 * <p>The heap is a complete binary tree kept inside an array. For the item at
 * index {@code i}:</p>
 * <pre>
 *     parent = (i - 1) / 2
 *     left   = 2 * i + 1
 *     right  = 2 * i + 2
 * </pre>
 *
 * <h2>Heap property</h2>
 * <p>Every parent has a priority higher than or equal to its children, so the
 * highest-priority item is always at index 0. "Higher priority" is decided by
 * the {@link Comparator}: if {@code compare(a, b) < 0}, then {@code a} is served
 * before {@code b}.</p>
 * <ul>
 *   <li><b>insert:</b> put the new item at the end, then <i>sift up</i> - swap it
 *       with its parent while it has a higher priority than the parent.</li>
 *   <li><b>extractTop:</b> remove the root, move the last item to the root, then
 *       <i>sift down</i> - swap it with its higher-priority child until both
 *       children have lower priority.</li>
 * </ul>
 *
 * <h2>Complexity</h2>
 * <ul>
 *   <li>insert: <b>O(log n)</b> - at most one swap per tree level</li>
 *   <li>extractTop: <b>O(log n)</b></li>
 *   <li>peek: <b>O(1)</b> - the top is always at index 0</li>
 *   <li>Space: O(n)</li>
 * </ul>
 *
 * <p>In BarangayConnect open complaints are inserted with a comparator that puts
 * Urgent before High, Normal and Low, and older complaints first within the same
 * level (see {@code ComplaintService}).</p>
 *
 * @param <T> the type of the stored items
 */
public class BinaryHeapPriorityQueue<T> {

    private static final int DEFAULT_CAPACITY = 16;

    private final Comparator<? super T> comparator;
    private Object[] heap;
    private int size;

    /**
     * @param comparator decides the order; {@code compare(a, b) < 0} means
     *                   {@code a} has a higher priority than {@code b}
     */
    public BinaryHeapPriorityQueue(Comparator<? super T> comparator) {
        if (comparator == null) {
            throw new IllegalArgumentException("Comparator is required");
        }
        this.comparator = comparator;
        this.heap = new Object[DEFAULT_CAPACITY];
    }

    /**
     * Adds an item and restores the heap property.
     *
     * @param item the item to insert (must not be null)
     */
    public void insert(T item) {
        if (item == null) {
            throw new IllegalArgumentException("Cannot insert null");
        }
        if (size == heap.length) {
            // Grow the array; amortized over many inserts this is still O(1) per insert.
            heap = Arrays.copyOf(heap, heap.length * 2);
        }
        heap[size] = item;
        siftUp(size);
        size++;
    }

    /**
     * Returns the highest-priority item without removing it.
     *
     * @return the item at the root of the heap
     * @throws NoSuchElementException if the queue is empty
     */
    public T peek() {
        if (isEmpty()) {
            throw new NoSuchElementException("Priority queue is empty");
        }
        return elementAt(0);
    }

    /**
     * Removes and returns the highest-priority item.
     *
     * @return the item that was at the root
     * @throws NoSuchElementException if the queue is empty
     */
    public T extractTop() {
        T top = peek();
        size--;
        // Move the last leaf to the root, then push it down to its correct place.
        heap[0] = heap[size];
        heap[size] = null;
        if (size > 0) {
            siftDown(0);
        }
        return top;
    }

    /**
     * Moves the item at {@code index} up while it has a higher priority than its parent.
     */
    private void siftUp(int index) {
        int child = index;
        while (child > 0) {
            int parent = (child - 1) / 2;
            if (comparator.compare(elementAt(child), elementAt(parent)) >= 0) {
                break; // parent already has higher (or equal) priority
            }
            swap(child, parent);
            child = parent;
        }
    }

    /**
     * Moves the item at {@code index} down, always swapping with the child
     * that has the higher priority, until the heap property holds again.
     */
    private void siftDown(int index) {
        int parent = index;
        while (true) {
            int left = 2 * parent + 1;
            int right = left + 1;
            int best = parent;

            if (left < size && comparator.compare(elementAt(left), elementAt(best)) < 0) {
                best = left;
            }
            if (right < size && comparator.compare(elementAt(right), elementAt(best)) < 0) {
                best = right;
            }
            if (best == parent) {
                return; // both children have lower priority: done
            }
            swap(parent, best);
            parent = best;
        }
    }

    private void swap(int i, int j) {
        Object temp = heap[i];
        heap[i] = heap[j];
        heap[j] = temp;
    }

    @SuppressWarnings("unchecked")
    private T elementAt(int index) {
        return (T) heap[index];
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public void clear() {
        heap = new Object[DEFAULT_CAPACITY];
        size = 0;
    }

    /**
     * Returns the heap array in storage order (index 0 is the root).
     * This is NOT fully sorted; only the heap property is guaranteed.
     *
     * @return a new list containing the heap contents
     */
    public List<T> toHeapOrderList() {
        List<T> result = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            result.add(elementAt(i));
        }
        return result;
    }

    /**
     * Returns all items from highest to lowest priority without changing this queue.
     * A copy of the heap is drained, so this costs O(n log n).
     *
     * @return a new list in priority order
     */
    public List<T> toPriorityOrderList() {
        BinaryHeapPriorityQueue<T> copy = new BinaryHeapPriorityQueue<>(comparator);
        copy.heap = Arrays.copyOf(heap, Math.max(heap.length, 1));
        copy.size = size;
        List<T> result = new ArrayList<>(size);
        while (!copy.isEmpty()) {
            result.add(copy.extractTop());
        }
        return result;
    }

    /**
     * Checks that every parent has a priority higher than or equal to its children.
     * Used by unit tests to prove the heap property is maintained.
     *
     * @return {@code true} if the heap property holds for every node
     */
    public boolean isValidHeap() {
        for (int child = 1; child < size; child++) {
            int parent = (child - 1) / 2;
            if (comparator.compare(elementAt(parent), elementAt(child)) > 0) {
                return false;
            }
        }
        return true;
    }
}
