# Data Structures and Algorithms Analysis

BarangayConnect implements **three data structures** and **two algorithms** from scratch.
None of them is replaced by a Java built-in (`HashMap`, `PriorityQueue`, `ArrayDeque`,
`Collections.sort`, `Arrays.sort` or `Collections.binarySearch`). Standard collections like
`ArrayList` are used only to hold and pass lists around.

| # | Component | Class | Used for |
|---|-----------|-------|----------|
| DS1 | Hash Table (separate chaining) | `datastructures.hashmap.CustomHashTable` | Resident lookup by Resident ID |
| DS2 | Circular-array Queue | `datastructures.queue.CircularQueue` | FIFO intake of new service requests |
| DS3 | Binary Heap Priority Queue | `datastructures.priorityqueue.BinaryHeapPriorityQueue` | Ordering open complaints by urgency |
| A1 | Merge Sort | `algorithms.sorting.MergeSort` | Sorting requests (by submission date and more), complaints, residents; preparing data for Binary Search |
| A2 | Binary Search (iterative) | `algorithms.searching.BinarySearch` | Finding a service request by its exact request number |

Every component is used by the normal module screens on the real data (Complaint Management >
*Priority Queue (Binary Heap)*, Service Request Management > *intake queue* and *Find (Binary Search)*,
Resident ID look-ups, sortable lists). The separate *DSA Demonstration* screen was removed from the
application navigation in the dashboard redesign; the classes, their integrations and their unit
tests are unchanged.

---

## DS1. Custom Hash Table

### How it works
- An array of **buckets**; each bucket holds the head of a singly linked list (a chain).
- **Hash function:** a polynomial rolling hash, `h = 31·h + character` for each character of
  the key, then a **bit-mixing** step (`mix`) and `index = (mixed & 0x7fffffff) % capacity`.
- **Collision handling (separate chaining):** keys that map to the same bucket are stored in
  the same chain. `get` walks only that one chain and compares keys with `equals`.
- **Insert / update:** if the key is already in the chain its value is replaced (update);
  otherwise a new node is added at the head of the chain (O(1)).
- **Delete:** the node is unlinked from its chain (the previous node skips over it).
- **Resize:** when `size / capacity > 0.75`, the bucket array doubles and every entry is
  re-inserted, because each key's index depends on the capacity.

### Why the mixing step was added
Resident codes are sequential (`RES-00001`, `RES-00002`, ...), so their polynomial hashes form
a regular pattern. Without mixing, the 600 sample residents used only **241 of 1,024 buckets**
(longest chain 5). With mixing they use **475 of 1,024**. That is close to the ≈454 expected if
keys were placed perfectly at random. A unit test (`sequentialCodesSpreadAcrossBuckets`) keeps
this from regressing.

### Complexity
| Operation | Average | Worst | Why |
|-----------|---------|-------|-----|
| `put` (insert/update) | O(1) amortized | O(n) | Short chains; resize is O(n) but rare |
| `get` (search) | **O(1)** | O(n) | Worst case = every key in one bucket |
| `remove` (delete) | O(1) | O(n) | |
| Space | O(n + capacity) | | |

### Where it is used
- `ResidentService` builds the index from all residents (`rebuildIndex`) and keeps it updated
  on add, edit, activate/deactivate and delete.
- **Resident Management search:** typing an exact ID such as `RES-00042` calls
  `ResidentService.findByCode`, a hash lookup. Other text runs a SQL `LIKE` search.
- **Recording a walk-in complaint or request:** the Admin's *Find* button in
  `ResidentLookupPanel` uses the same hash lookup.
- If a code is missing from the table (for example a resident added from another computer), the
  database is checked once and the result is cached in the table.

---

## DS2. Circular Queue

### How it works
- A fixed array plus `front`, `rear` and `size`.
- `enqueue`: `rear = (rear + 1) % capacity`, store the item.
- `dequeue`: take `items[front]`, clear the slot, `front = (front + 1) % capacity`.
- The **modulo** makes the indexes wrap around to 0, so slots freed at the start are reused
  without shifting elements. A simple array queue that shifts after each dequeue would cost O(n).
- `isFull()` is `size == capacity`; `isEmpty()` is `size == 0`.

### Complexity
| Operation | Time |
|-----------|------|
| `enqueue`, `dequeue`, `peek`, `isEmpty`, `isFull` | **O(1)** |
| Space | O(capacity) |

### Where it is used
- `ServiceRequestService.rebuildIntakeQueue` loads every request with status **Submitted**,
  sorts them oldest-first with Merge Sort, and enqueues them.
- New submissions are **enqueued** at the rear (`submit` → `enqueueForIntake`).
- The Admin's **Accept Next Request** (*Service Requests > Intake Queue*) **dequeues** the
  front (oldest) request and moves it to **Pending**. This guarantees first-come, first-served.
- If the array is full, the service builds a larger queue and moves the items over in FIFO order.
  The `CircularQueue` class itself has a fixed capacity, as the specification requires.
- If a queued request was already handled elsewhere, the database update
  `... WHERE status = 'PENDING'` (version 1: `'SUBMITTED'`) changes 0 rows and the next request is taken instead.

---

## DS3. Binary Heap Priority Queue

### How it works
- A **complete binary tree stored in an array**: for index `i`, parent = `(i-1)/2`,
  children = `2i+1` and `2i+2`.
- **Heap property:** every parent has a priority higher than or equal to its children, so the
  highest-priority item is always at index 0.
- `insert`: place the item at the end, then **sift up** (swap with the parent while it has a
  higher priority).
- `extractTop`: remove the root, move the last item to the root, then **sift down** (swap with
  the higher-priority child until both children are lower).
- Ordering comes from a `Comparator`. Complaints use `ComplaintService.TRIAGE_ORDER`:
  **priority rank** (Urgent 0, High 1, Normal 2, Low 3), then **older submission first**, then ID.

### Complexity
| Operation | Time | Why |
|-----------|------|-----|
| `insert` | **O(log n)** | At most one swap per level; height = log₂ n |
| `extractTop` | **O(log n)** | Same |
| `peek` | **O(1)** | Root is at index 0 |
| Build from n items | O(n log n) | n inserts |
| Space | O(n) | |

### Where it is used
- **Complaints > Priority Queue (Binary Heap)** tab: open complaints shown in extraction order.
- **Handle Next (top of heap)** opens the status dialog for `peek()`, the complaint to handle now.
- **Admin dashboard:** "Next complaint to handle" and "Open complaints by priority".
- **Priority Complaint Summary report:** rows are produced by repeated `extractTop()`.

---

## A1. Merge Sort

### How it works (divide and conquer)
1. **Divide** the range into two halves.
2. **Conquer:** sort each half recursively; a range of 0 or 1 items is already sorted.
3. **Merge:** combine the two sorted halves by repeatedly taking the smaller front item.

Details in the implementation:
- One temporary buffer is allocated once for the whole sort, not once per merge.
- The merge takes from the left half on ties (`<= 0`), which makes the sort **stable**.
- If the last item of the left half is ≤ the first item of the right half, the merge is skipped
  (fast for already-sorted input; worst case is unchanged).
- `middle = left + (right - left) / 2` avoids integer overflow.

### Complexity
| Case | Time | Auxiliary space |
|------|------|-----------------|
| Best / Average / Worst | **O(n log n)** | **O(n)** buffer + O(log n) recursion stack |

### Where it is used
- **Service requests:** sort by submission date (newest/oldest), request number, type or status
  (`ServiceRequestService.sort`). This is the main use required by the proposal.
- **Intake queue:** waiting requests are sorted oldest-first before being enqueued.
- **Binary Search preparation:** requests are sorted by request number before searching.
- **Complaints and residents:** every sort option on those screens.
- **Pending Requests report:** oldest first.

Table column-header sorting is turned off (`setAutoCreateRowSorter(false)`), so all ordering on
screen comes from Merge Sort.

---

## A2. Binary Search (iterative)

### How it works
1. `low = 0`, `high = n - 1`.
2. `mid = low + (high - low) / 2`; compare the target with the key at `mid`.
3. Equal → found. Target smaller → `high = mid - 1`. Target larger → `low = mid + 1`.
4. Stop when `low > high` → not found (`-1`).

### Why the input must be sorted by the same key
Each comparison throws away the half that "cannot" contain the target. That is only true if the
list is in ascending order **by the key being searched**. A list sorted by submission date cannot
be searched by request number. `ServiceRequestService.findByCode` therefore always runs
`MergeSort.sort(requests, BY_CODE)` first. Request numbers are zero-padded (`SR-000123`), so
text order matches number order.

### Complexity
| Case | Time | Auxiliary space |
|------|------|-----------------|
| Best | O(1) (first middle matches) | **O(1)** (no recursion) |
| Average / Worst | **O(log n)** | O(1) |

### Where it is used
- **Service Requests > All Requests > "Find (Binary Search)"**: finds one request by number and
  reports how many comparisons were needed.

---

## Measured performance

The service layer uses these exact classes. The benchmark ran on OpenJDK 21.0.13 on a 2-core
Linux VM, after a JIT warm-up. It used sequential resident codes, random heap values and
shuffled codes for sorting. Times vary by computer; the **growth pattern** is what matters.

| n | Hash build (ms) | Hash avg lookup (ns) | Longest chain | Used buckets | Queue: n enqueue + n dequeue (ms) | Heap: n insert + n extract (ms) | Merge Sort (ms) | Merge Sort comparisons | n·log₂n | Binary Search max steps | Linear search avg comparisons |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1,000 | 0.17 | 45 | 4 | 787 of 2,048 | 0.02 | 0.23 | 0.99 | 9,363 | 9,966 | 10 | 500 |
| 10,000 | 3.17 | 91 | 6 | 7,512 of 16,384 | 0.26 | 2.86 | 3.11 | 126,416 | 132,877 | 14 | 5,000 |
| 100,000 | 62.64 | 365 | 5 | 83,395 of 262,144 | 2.04 | 42.12 | 81.62 | 1,595,021 | 1,660,964 | 17 | 50,000 |

Observations:
- **Hash table:** the longest chain stays at 4–6 while n grows 100×. That is why lookup is
  constant on average. The rise in nanoseconds at 100,000 comes from CPU cache misses on a
  larger table, not from more comparisons.
- **Circular queue:** time grows linearly for n operations, so each operation is O(1).
- **Heap:** n inserts + n extracts grow slightly faster than linear, consistent with O(n log n) total.
- **Merge Sort:** the comparison count stays just under n·log₂n at every size, which matches the
  theory.
- **Binary Search:** at most ⌈log₂ n⌉ steps (10, 14, 17), compared with an average of n/2 for
  linear search.

With the real sample data (600 residents, 800 complaints, 900 requests), every operation
on these screens finishes in a few milliseconds, including the database read.

## Tests for every component

| Test class | Tests | What is checked |
|------------|-------|-----------------|
| `CustomHashTableTest` | 9 | insert, search, update, delete, missing keys, forced collisions (`"Aa"`/`"BB"` share a hash), chain unlinking, resize with 1,000 keys, bucket spread, null keys, clear |
| `CircularQueueTest` | 7 | empty/full state, FIFO order, peek, index wrap-around, errors on full/empty, 200 fill/drain cycles |
| `BinaryHeapPriorityQueueTest` | 5 | order, heap property after each of 1,000 random inserts and extracts, complaint triage order, non-destructive listing, empty errors |
| `MergeSortTest` | 5 | 1,000 random values, empty/single/sorted/reversed, descending comparator, input not modified, **stability** |
| `BinarySearchTest` | 5 | every key in 1,000 items, missing keys (before/between/after), empty/single, after Merge Sort, ≤ log₂n+1 steps |

See [`docs/testing/TESTING.md`](../testing/TESTING.md) for the executed results.
