package com.barangayconnect.datastructures.queue;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * A student-implemented FIFO (first in, first out) queue backed by a
 * fixed-size circular array.
 *
 * <h2>How circular indexing works</h2>
 * <p>{@code front} is the index of the oldest item and {@code rear} is the index
 * of the newest item. Instead of shifting elements after every dequeue (which
 * would cost O(n)), both indexes simply move forward. When an index reaches the
 * end of the array it "wraps around" to 0 using the modulo operator:</p>
 * <pre>
 *     next index = (index + 1) % capacity
 * </pre>
 * <p>Example with capacity 4: after enqueue A, B, C, D and dequeue A, B, the free
 * slots are 0 and 1. Enqueue E stores it at (3 + 1) % 4 = 0, reusing the space.</p>
 *
 * <h2>Complexity</h2>
 * <ul>
 *   <li>enqueue, dequeue, peek, isEmpty, isFull: <b>O(1)</b></li>
 *   <li>Space: O(capacity)</li>
 * </ul>
 *
 * <p>In BarangayConnect this queue holds newly submitted service requests so the
 * Admin accepts them strictly in the order they arrived
 * (see {@code ServiceRequestService}).</p>
 *
 * @param <T> the type of the queued items
 */
public class CircularQueue<T> {

    private final Object[] items;
    private int front;
    private int rear;
    private int size;

    /**
     * @param capacity maximum number of items the queue can hold (at least 1)
     */
    public CircularQueue(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1");
        }
        items = new Object[capacity];
        front = 0;
        // rear starts "one before" front so the first enqueue lands at index 0.
        rear = capacity - 1;
        size = 0;
    }

    /**
     * Adds an item at the rear of the queue.
     *
     * @param item the item to add (must not be null)
     * @throws IllegalStateException if the queue is full
     */
    public void enqueue(T item) {
        if (item == null) {
            throw new IllegalArgumentException("Cannot enqueue null");
        }
        if (isFull()) {
            throw new IllegalStateException("Queue is full (capacity " + items.length + ")");
        }
        rear = (rear + 1) % items.length;   // wrap around to 0 after the last slot
        items[rear] = item;
        size++;
    }

    /**
     * Removes and returns the item at the front (the oldest item).
     *
     * @return the front item
     * @throws NoSuchElementException if the queue is empty
     */
    public T dequeue() {
        T item = peek();
        items[front] = null;                 // let the garbage collector free the slot
        front = (front + 1) % items.length;  // the next-oldest item becomes the front
        size--;
        return item;
    }

    /**
     * Returns the front item without removing it.
     *
     * @return the front item
     * @throws NoSuchElementException if the queue is empty
     */
    @SuppressWarnings("unchecked")
    public T peek() {
        if (isEmpty()) {
            throw new NoSuchElementException("Queue is empty");
        }
        return (T) items[front];
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public boolean isFull() {
        return size == items.length;
    }

    public int size() {
        return size;
    }

    public int capacity() {
        return items.length;
    }

    public int getFrontIndex() {
        return front;
    }

    public int getRearIndex() {
        return rear;
    }

    /**
     * Returns the items from front to rear without changing the queue.
     *
     * @return a new list in FIFO order
     */
    @SuppressWarnings("unchecked")
    public List<T> toList() {
        List<T> result = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            result.add((T) items[(front + i) % items.length]);
        }
        return result;
    }

    /**
     * Returns a copy of the raw array slots, including empty (null) ones.
     * Used by the DSA demonstration screen to show how indexes wrap around.
     *
     * @return a copy of the internal array
     */
    public Object[] snapshotSlots() {
        return items.clone();
    }
}
