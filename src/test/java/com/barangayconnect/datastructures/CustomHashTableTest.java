package com.barangayconnect.datastructures;

import com.barangayconnect.datastructures.hashmap.CustomHashTable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CustomHashTableTest {

    @Test
    void putAndGetReturnStoredValue() {
        CustomHashTable<String> table = new CustomHashTable<>();
        table.put("RES-00001", "Juan");
        table.put("RES-00002", "Maria");

        assertEquals("Juan", table.get("RES-00001"));
        assertEquals("Maria", table.get("RES-00002"));
        assertEquals(2, table.size());
    }

    @Test
    void getMissingKeyReturnsNull() {
        CustomHashTable<String> table = new CustomHashTable<>();
        table.put("RES-00001", "Juan");
        assertNull(table.get("RES-99999"));
        assertFalse(table.containsKey("RES-99999"));
    }

    @Test
    void putExistingKeyUpdatesValueWithoutGrowing() {
        CustomHashTable<String> table = new CustomHashTable<>();
        table.put("RES-00001", "Juan");
        String previous = table.put("RES-00001", "Juan Dela Cruz");

        assertEquals("Juan", previous);
        assertEquals("Juan Dela Cruz", table.get("RES-00001"));
        assertEquals(1, table.size());
    }

    @Test
    void removeDeletesOnlyTheGivenKey() {
        CustomHashTable<String> table = new CustomHashTable<>();
        table.put("A", "1");
        table.put("B", "2");

        assertEquals("1", table.remove("A"));
        assertNull(table.get("A"));
        assertEquals("2", table.get("B"));
        assertEquals(1, table.size());
        assertNull(table.remove("A"), "Removing twice returns null");
    }

    @Test
    void collisionsAreHandledBySeparateChaining() {
        // "Aa" and "BB" have the same polynomial hash (65*31+97 = 66*31+66 = 2112),
        // so they always land in the same bucket regardless of capacity.
        CustomHashTable<Integer> colliding = new CustomHashTable<>(64);
        colliding.put("Aa", 1);
        colliding.put("BB", 2);

        assertEquals(colliding.indexFor("Aa"), colliding.indexFor("BB"));
        assertEquals(2, colliding.getChainLength(colliding.indexFor("Aa")));
        assertEquals(1, colliding.getCollisionCount());
        assertEquals(1, colliding.get("Aa"));
        assertEquals(2, colliding.get("BB"));

        // Deleting the head and the tail of a chain both work.
        colliding.remove("BB");
        assertEquals(1, colliding.get("Aa"));
        assertNull(colliding.get("BB"));
        assertEquals(0, colliding.getCollisionCount());
    }

    @Test
    void resizeKeepsAllEntriesReachable() {
        CustomHashTable<Integer> table = new CustomHashTable<>(4);
        for (int i = 1; i <= 1000; i++) {
            table.put(String.format("RES-%05d", i), i);
        }
        assertEquals(1000, table.size());
        assertTrue(table.getCapacity() > 4, "Table should have grown");
        assertTrue(table.getLoadFactor() <= 0.75);
        for (int i = 1; i <= 1000; i++) {
            assertEquals(i, table.get(String.format("RES-%05d", i)));
        }
        assertEquals(1000, table.keys().size());
        assertEquals(1000, table.values().size());
    }

    @Test
    void sequentialCodesSpreadAcrossBuckets() {
        // Regression test: without the mix() step, 600 sequential codes used only ~240 of 1,024 buckets.
        CustomHashTable<Integer> table = new CustomHashTable<>();
        for (int i = 1; i <= 600; i++) {
            table.put(String.format("RES-%05d", i), i);
        }
        assertEquals(1024, table.getCapacity());
        assertTrue(table.getUsedBucketCount() > 420, "Used buckets: " + table.getUsedBucketCount());
        assertTrue(table.getLongestChain() <= 6, "Longest chain: " + table.getLongestChain());
    }

    @Test
    void nullKeyIsRejected() {
        CustomHashTable<String> table = new CustomHashTable<>();
        assertThrows(IllegalArgumentException.class, () -> table.put(null, "x"));
        assertThrows(IllegalArgumentException.class, () -> table.get(null));
    }

    @Test
    void clearRemovesEverything() {
        CustomHashTable<String> table = new CustomHashTable<>();
        table.put("A", "1");
        table.clear();
        assertTrue(table.isEmpty());
        assertNull(table.get("A"));
    }
}
