package com.barangayconnect.datastructures;

import com.barangayconnect.datastructures.queue.CircularQueue;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class CircularQueueTest {

    @Test
    void newQueueIsEmpty() {
        CircularQueue<String> queue = new CircularQueue<>(3);
        assertTrue(queue.isEmpty());
        assertFalse(queue.isFull());
        assertEquals(0, queue.size());
        assertEquals(3, queue.capacity());
    }

    @Test
    void itemsLeaveInFifoOrder() {
        CircularQueue<String> queue = new CircularQueue<>(5);
        queue.enqueue("SR-1");
        queue.enqueue("SR-2");
        queue.enqueue("SR-3");

        assertEquals("SR-1", queue.peek());
        assertEquals("SR-1", queue.dequeue());
        assertEquals("SR-2", queue.dequeue());
        assertEquals("SR-3", queue.dequeue());
        assertTrue(queue.isEmpty());
    }

    @Test
    void peekDoesNotRemove() {
        CircularQueue<Integer> queue = new CircularQueue<>(2);
        queue.enqueue(7);
        assertEquals(7, queue.peek());
        assertEquals(1, queue.size());
    }

    @Test
    void indexesWrapAroundAndReuseFreedSlots() {
        CircularQueue<String> queue = new CircularQueue<>(4);
        queue.enqueue("A");
        queue.enqueue("B");
        queue.enqueue("C");
        queue.enqueue("D");
        assertTrue(queue.isFull());

        queue.dequeue(); // frees index 0
        queue.dequeue(); // frees index 1
        queue.enqueue("E"); // must wrap to index 0
        queue.enqueue("F"); // index 1

        assertEquals(1, queue.getRearIndex());
        assertEquals(2, queue.getFrontIndex());
        assertEquals(List.of("C", "D", "E", "F"), queue.toList());
        assertEquals("C", queue.dequeue());
        assertEquals("D", queue.dequeue());
        assertEquals("E", queue.dequeue());
        assertEquals("F", queue.dequeue());
    }

    @Test
    void enqueueOnFullQueueThrows() {
        CircularQueue<String> queue = new CircularQueue<>(1);
        queue.enqueue("A");
        assertThrows(IllegalStateException.class, () -> queue.enqueue("B"));
    }

    @Test
    void dequeueAndPeekOnEmptyQueueThrow() {
        CircularQueue<String> queue = new CircularQueue<>(2);
        assertThrows(NoSuchElementException.class, queue::dequeue);
        assertThrows(NoSuchElementException.class, queue::peek);
    }

    @Test
    void manyCyclesKeepFifoOrder() {
        CircularQueue<Integer> queue = new CircularQueue<>(7);
        int nextIn = 0;
        int nextOut = 0;
        // Repeatedly fill and partly drain so the indexes wrap many times.
        for (int round = 0; round < 200; round++) {
            while (!queue.isFull()) {
                queue.enqueue(nextIn++);
            }
            for (int i = 0; i < 4; i++) {
                assertEquals(nextOut++, queue.dequeue());
            }
        }
        while (!queue.isEmpty()) {
            assertEquals(nextOut++, queue.dequeue());
        }
        assertEquals(nextIn, nextOut);
    }
}
