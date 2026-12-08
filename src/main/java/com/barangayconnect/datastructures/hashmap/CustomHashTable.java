package com.barangayconnect.datastructures.hashmap;

import java.util.ArrayList;
import java.util.List;

/**
 * A student-implemented hash table that maps String keys (such as resident
 * codes like {@code "RES-042"}) to values.
 *
 * <h2>How it works</h2>
 * <ul>
 *   <li><b>Array of buckets:</b> {@code buckets[i]} holds the first node of a
 *       linked list (a "chain").</li>
 *   <li><b>Hash function:</b> {@link #hash(String)} turns a key into a number
 *       using a polynomial rolling hash, {@link #mix(int)} scrambles its bits so
 *       sequential codes spread out, then {@link #indexFor(String)} maps the
 *       result to a bucket index with the modulo operator.</li>
 *   <li><b>Separate chaining:</b> when two different keys land in the same
 *       bucket (a <i>collision</i>), both entries are stored in that bucket's
 *       linked list. Searching walks the short list and compares keys.</li>
 *   <li><b>Resizing:</b> when the load factor (size / capacity) goes above
 *       {@value #MAX_LOAD_FACTOR}, the bucket array is doubled and every entry is
 *       re-inserted. This keeps the chains short.</li>
 * </ul>
 *
 * <h2>Complexity</h2>
 * <ul>
 *   <li>put / get / remove: <b>O(1) average</b>, because chains stay short.</li>
 *   <li>Worst case: <b>O(n)</b>, if every key collided into one bucket.</li>
 *   <li>Resize: O(n), but it happens rarely, so the amortized cost of put is still O(1).</li>
 *   <li>Space: O(n + capacity).</li>
 * </ul>
 *
 * <p>In BarangayConnect this table indexes residents by resident code so the
 * Admin can find a resident instantly (see {@code ResidentService}).</p>
 *
 * @param <V> the type of the stored values
 */
public class CustomHashTable<V> {

    private static final int DEFAULT_CAPACITY = 16;
    private static final double MAX_LOAD_FACTOR = 0.75;

    /**
     * One key-value pair in a chain. {@code next} points to the next entry
     * that landed in the same bucket.
     */
    private static final class Node<V> {
        private final String key;
        private V value;
        private Node<V> next;

        Node(String key, V value, Node<V> next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    private Node<V>[] buckets;
    private int size;

    public CustomHashTable() {
        this(DEFAULT_CAPACITY);
    }

    /**
     * @param initialCapacity starting number of buckets (at least 1)
     */
    public CustomHashTable(int initialCapacity) {
        if (initialCapacity < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1");
        }
        buckets = createBucketArray(initialCapacity);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <V> Node<V>[] createBucketArray(int capacity) {
        // Java cannot create generic arrays directly, so an unchecked cast is used.
        return (Node<V>[]) new Node[capacity];
    }

    /**
     * Polynomial rolling hash: h = h * 31 + character, for every character.
     *
     * <p>Multiplying by the prime 31 makes the position of each character
     * matter, so "RES-00012" and "RES-00021" produce different hashes.
     * Integer overflow is allowed; it simply wraps around.</p>
     *
     * @param key the key to hash
     * @return the hash value (may be negative)
     */
    static int hash(String key) {
        int h = 0;
        for (int i = 0; i < key.length(); i++) {
            h = 31 * h + key.charAt(i);
        }
        return h;
    }

    /**
     * Scrambles the bits of a hash value so that similar keys land in
     * different buckets.
     *
     * <p>Why this is needed: resident codes are sequential (RES-001,
     * RES-002, ...), so their polynomial hashes are close together and
     * follow a pattern. Without mixing, 600 codes used only about 240 of
     * 1,024 buckets. XOR-ing the high bits into the low bits and multiplying
     * by a large odd constant spreads them out (the same idea as the
     * finalizer step of the MurmurHash family).</p>
     *
     * @param h the raw polynomial hash
     * @return the mixed hash
     */
    static int mix(int h) {
        h ^= h >>> 16;
        h *= 0x45d9f3b;
        h ^= h >>> 16;
        return h;
    }

    /**
     * Converts a key into a bucket index between 0 and capacity - 1.
     * {@code & 0x7fffffff} clears the sign bit so the index is never negative.
     *
     * @param key the key
     * @return the bucket index for the key
     */
    public int indexFor(String key) {
        return (mix(hash(key)) & 0x7fffffff) % buckets.length;
    }

    /**
     * Inserts a new entry, or updates the value if the key already exists.
     *
     * @param key   the unique key (must not be null)
     * @param value the value to store
     * @return the previous value for the key, or {@code null} if the key was new
     */
    public V put(String key, V value) {
        requireKey(key);
        int index = indexFor(key);

        // Update: if the key is already in this bucket's chain, replace its value.
        for (Node<V> node = buckets[index]; node != null; node = node.next) {
            if (node.key.equals(key)) {
                V oldValue = node.value;
                node.value = value;
                return oldValue;
            }
        }

        // Insert: add the new node at the head of the chain (O(1)).
        buckets[index] = new Node<>(key, value, buckets[index]);
        size++;

        if (getLoadFactor() > MAX_LOAD_FACTOR) {
            resize(buckets.length * 2);
        }
        return null;
    }

    /**
     * Finds the value stored for a key.
     *
     * @param key the key to search for
     * @return the value, or {@code null} if the key is not in the table
     */
    public V get(String key) {
        requireKey(key);
        // Only one bucket needs to be checked, which is why lookup is O(1) on average.
        for (Node<V> node = buckets[indexFor(key)]; node != null; node = node.next) {
            if (node.key.equals(key)) {
                return node.value;
            }
        }
        return null;
    }

    public boolean containsKey(String key) {
        return get(key) != null;
    }

    /**
     * Deletes the entry for a key.
     *
     * @param key the key to delete
     * @return the removed value, or {@code null} if the key was not found
     */
    public V remove(String key) {
        requireKey(key);
        int index = indexFor(key);
        Node<V> previous = null;
        Node<V> current = buckets[index];

        while (current != null) {
            if (current.key.equals(key)) {
                // Unlink the node: the previous node (or the bucket) skips over it.
                if (previous == null) {
                    buckets[index] = current.next;
                } else {
                    previous.next = current.next;
                }
                size--;
                return current.value;
            }
            previous = current;
            current = current.next;
        }
        return null;
    }

    /**
     * Doubles the bucket array and re-inserts every entry.
     * Each key must be re-hashed because its index depends on the capacity.
     */
    private void resize(int newCapacity) {
        Node<V>[] oldBuckets = buckets;
        buckets = createBucketArray(newCapacity);
        for (Node<V> head : oldBuckets) {
            for (Node<V> node = head; node != null; node = node.next) {
                int index = indexFor(node.key);
                buckets[index] = new Node<>(node.key, node.value, buckets[index]);
            }
        }
    }

    /** Removes all entries but keeps the current capacity. */
    public void clear() {
        buckets = createBucketArray(buckets.length);
        size = 0;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int getCapacity() {
        return buckets.length;
    }

    public double getLoadFactor() {
        return (double) size / buckets.length;
    }

    /**
     * Number of entries stored in the given bucket's chain.
     *
     * @param bucketIndex index between 0 and capacity - 1
     * @return the chain length
     */
    public int getChainLength(int bucketIndex) {
        int length = 0;
        for (Node<V> node = buckets[bucketIndex]; node != null; node = node.next) {
            length++;
        }
        return length;
    }

    /**
     * Counts collisions: every entry that had to share a bucket with an
     * earlier entry. A bucket with a chain of 3 contributes 2 collisions.
     *
     * @return total number of collisions in the table
     */
    public int getCollisionCount() {
        int collisions = 0;
        for (int i = 0; i < buckets.length; i++) {
            int length = getChainLength(i);
            if (length > 1) {
                collisions += length - 1;
            }
        }
        return collisions;
    }

    /** @return the length of the longest chain (1 is ideal) */
    public int getLongestChain() {
        int longest = 0;
        for (int i = 0; i < buckets.length; i++) {
            longest = Math.max(longest, getChainLength(i));
        }
        return longest;
    }

    /** @return the number of buckets that hold at least one entry */
    public int getUsedBucketCount() {
        int used = 0;
        for (Node<V> head : buckets) {
            if (head != null) {
                used++;
            }
        }
        return used;
    }

    /**
     * Returns all keys in bucket order (not sorted).
     *
     * @return a new list containing every key
     */
    public List<String> keys() {
        List<String> keys = new ArrayList<>(size);
        for (Node<V> head : buckets) {
            for (Node<V> node = head; node != null; node = node.next) {
                keys.add(node.key);
            }
        }
        return keys;
    }

    /**
     * Returns all values in bucket order (not sorted).
     *
     * @return a new list containing every value
     */
    public List<V> values() {
        List<V> values = new ArrayList<>(size);
        for (Node<V> head : buckets) {
            for (Node<V> node = head; node != null; node = node.next) {
                values.add(node.value);
            }
        }
        return values;
    }

    private static void requireKey(String key) {
        if (key == null) {
            throw new IllegalArgumentException("Key must not be null");
        }
    }
}
