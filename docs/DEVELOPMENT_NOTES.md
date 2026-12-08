# Development Notes

Notes for the developer who maintains, explains or extends BarangayConnect.

## 1. Key design decisions

| Decision | Reason |
|----------|--------|
| **Plain Swing with a custom theme** (`Theme`, `UiFactory`) instead of FlatLaf | Fewer dependencies; the app looks the same on every computer; all styling lives in one class. The spec lists FlatLaf as optional. |
| **Manual wiring in `AppContext`** instead of a framework | The spec rules out Spring and similar frameworks. One class shows how every object is connected. |
| **No controller package** | Panels call services directly; controllers would only forward calls. |
| **Services receive the logged-in `User` on every call** | Makes authorization explicit and testable; there is no hidden global "current user". |
| **Unchecked custom exceptions** (`ValidationException`, `AuthorizationException`, `DataAccessException`) | Keeps method signatures readable. `UiFactory.showError` decides how each type is shown. |
| **New connection per operation** (no pool) | Simple and enough for a single-office desktop app. The spec asks for no permanent connections. |
| **Public codes (RES-00001) separate from internal IDs** | Users see friendly IDs; foreign keys use integer IDs. Codes are assigned inside the insert transaction. |
| **Status rules inside the status enums** (`canChangeTo`) | The rule is defined once and used by the services (enforcement) and the UI (which choices to offer). |
| **History from the audit trail** instead of a history table | Every change is audited anyway, and `entity_type` + `entity_ref` identify the record, so a second table would duplicate data. |
| **Sorting in Java with Merge Sort, not SQL ORDER BY**, for screens that offer sort options | The DSA requirement. The DAO returns rows in ID order and the service sorts them. |
| **Integration tests skip when MySQL is missing** | DSA unit tests still run on any computer; database tests run wherever MySQL is set up. |

## 2. How the important classes relate

```
LoginFrame ─► AuthenticationService ─► UserDAO
                     │                     
                     └─► ResidentService ─► ResidentDAO, UserDAO, CustomHashTable
ComplaintService ─► ComplaintDAO, ResidentService, BinaryHeapPriorityQueue, MergeSort
ServiceRequestService ─► ServiceRequestDAO, ResidentService, CircularQueue, MergeSort, BinarySearch
ReportService ─► ResidentDAO, ComplaintDAO, ServiceRequestDAO, MergeSort, BinaryHeapPriorityQueue
DashboardService ─► the DAOs + AuditService
every service ─► AccessGuard, InputValidator, AuditService
every DAO ─► BaseDAO ─► ConnectionProvider ─► AppConfig
```

`ResidentService` is used by the complaint and request services for two things:
`getOwnResidentId(user)` (data isolation) and `requireResident(id)` (walk-in submissions).

## 3. How to modify the code (common tasks)

**Add a new complaint category or request type**
Edit `ComplaintService.CATEGORIES` or `ServiceRequestService.REQUEST_TYPES`. The forms,
validation and reports use these lists automatically. No database change is needed
(the columns are VARCHAR).

**Add a new status**
1. Add the value to the enum (`ComplaintStatus` or `RequestStatus`) and review `canChangeTo`.
2. Add it to the `ENUM(...)` list in `database/schema.sql` and run an `ALTER TABLE` on existing databases.
3. Optionally give it a badge color in `UiFactory.BADGE_COLORS`.

**Add a field to residents**
1. Column in `schema.sql`. 2. Field + getter/setter in `Resident`.
3. `ResidentDAO` (`insert`, `update`, `map`). 4. Validation in `ResidentService.validate`.
5. Input in `ResidentFieldsPanel` (`toResident` and `fill`).

**Add a new Admin page**
Create a `JPanel` in `ui.admin` (implement `DashboardShell.Refreshable` to reload data on open)
and register it in `AdminDashboardFrame` with `addPage(title, icon, () -> new MyPanel(...))`.

**Add a new report**
Add a value to `Report.Type`, a `case` in `ReportService.generate`, and a private builder method.
The Reports page lists it automatically.

**Change colors or fonts**
Edit `Theme` only.

**Change the database server**
Edit `barangayconnect.properties` (or `BC_DB_*` environment variables). No code changes.

### Sidebar navigation (version 5)
- **Add a page to a portal:** in `AdminDashboardFrame` / `ResidentDashboardFrame`, call `addPage(title,
  icon, factory)` after the `addGroup(...)` it belongs to. Before the first `addGroup`, `addSection`
  creates top-level entries (Overview, Dashboard).
- **Add a group:** `addGroup(title, Icons.Type)`; its pages follow. Choose the accordion behavior once
  per portal with `setAccordionMode(AccordionMode.INDEPENDENT | SINGLE_EXPAND)`; start a group open with
  `setGroupExpanded(title, true)`.
- **Page only in the account menu:** `addAccountMenuPage(...)`. The account menu shows *My Profile*,
  *Account Settings* and the notifications page when they are registered.
- Navigate only through `showPage(title)`: it creates the page once, refreshes it later, marks the
  active item and opens its group. Tests can use `getGroupTitles`, `getGroupPages`, `getGroupOf`,
  `isGroupExpanded`, `toggleGroup` and `isInSidebar`.
- Dashboard card rows: `new JPanel(new ResponsiveGridLayout(maxColumns, minCellWidth, gap, gap))`.

## 4. Coding and comment conventions

- Java naming conventions; descriptive names (`acceptNextRequest`, not `process2`).
- **JavaDoc** on every class and on public/important methods: purpose, parameters, return value,
  exceptions where relevant.
- **Inline comments explain why**, not what: business rules, security checks, transaction
  reasons, DSA steps, edge cases.
- DSA classes have extra comments: how the structure works, why it fits, complexity of each
  operation. They are written to help explain the code in the project defense.
- Enums for fixed values (roles, statuses, priorities, report types, sort options).
- Constants instead of magic values (`MAX_LOAD_FACTOR`, `MIN_QUEUE_CAPACITY`, audit action names).
- No empty `catch` blocks; unexpected errors are logged with `java.util.logging`.
- No TODO/FIXME comments remain in the code.
- Swing rule: never touch components outside the Event Dispatch Thread. Database work goes
  through `UiFactory.runAsync`, whose success callback runs on the EDT.

## 5. Security checklist (where each rule lives)

| Rule | Location |
|------|----------|
| BCrypt hashing, never plaintext | `PasswordHasher`, used by `ResidentService.buildAccount`, `AuthenticationService` |
| Role checks in the service layer | `AccessGuard` calls at the top of each service method |
| Residents see only their own data | `ResidentService.getOwnResidentId` + `residentId` filters in `ComplaintDAO.find` / `ServiceRequestDAO.find`; ownership checks in `getById` / `getHistory` |
| Prepared statements only | `BaseDAO` and the DAO `insert` methods. User input is never concatenated into SQL. |
| No hard-coded credentials | `AppConfig` reads external files / env vars; `.gitignore` excludes them |
| Same error message for unknown user and wrong password | `AuthenticationService.INVALID_LOGIN` |

## 6. Building and testing in NetBeans
- *Clean and Build* runs `mvn clean install` including the tests.
- To run one test class: right-click it > *Test File*.
- Integration tests use `barangayconnect_test`, never your real data.
- Run without tests: right-click project > *Run Maven > Goals...* > `package -DskipTests`.

## 7. Developer tools inside the project
- `SampleDataGenerator`: regenerates `database/sample_data.sql` (fixed seed, repeatable).
- `TestDatabase` (test sources): builds a fresh test schema from `database/schema.sql` for each
  integration test.
