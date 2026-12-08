# System Architecture

## 1. Three-layer architecture

```
 ┌──────────────────────────────────────────────────────────────┐
 │ PRESENTATION LAYER  (com.barangayconnect.ui.*)               │
 │ Swing frames, panels, dialogs, reusable components, theme    │
 │ - no SQL, no business rules; long work runs in SwingWorker   │
 └───────────────▲───────────────────────────┬──────────────────┘
                 │ results / exceptions      │ calls with the logged-in User
 ┌───────────────┴───────────────────────────▼──────────────────┐
 │ BUSINESS LOGIC LAYER  (service, security, validation, audit, │
 │ reporting, datastructures, algorithms)                       │
 │ - authorization (AccessGuard) on every operation             │
 │ - validation, status rules, transactions boundaries          │
 │ - DSA integrated here: hash table, queue, heap, sort, search  │
 └───────────────▲───────────────────────────┬──────────────────┘
                 │ model objects             │ method calls
 ┌───────────────┴───────────────────────────▼──────────────────┐
 │ DATA ACCESS LAYER  (dao, database)                           │
 │ JDBC + PreparedStatement, try-with-resources, transactions   │
 └───────────────────────────┬──────────────────────────────────┘
                             ▼
                     MySQL 8 (barangayconnect)
```

Flow: **Swing UI → Service → DAO → MySQL**. The arrows only point downward: a DAO never
calls a service, and a service never creates a Swing component.

Rules that the code follows:

| Rule | How it is enforced |
|------|--------------------|
| UI classes contain no SQL | All SQL is in `dao/*`. UI only calls services. |
| DAO classes contain no Swing | DAOs import only `java.sql` and model classes. |
| Services do not create screens | Services return data or throw exceptions; the UI decides how to show them. |
| One place for the database connection | `database/ConnectionProvider` is the only class that calls `DriverManager`. |
| Security is not UI-only | Every service method calls `AccessGuard` before doing any work. |
| UI stays responsive | Database calls run through `UiFactory.runAsync` (a `SwingWorker`). The triggering button is disabled until the work finishes, which also prevents duplicate submissions. |

## 2. Packages and responsibilities

| Package | Layer | Responsibility |
|---------|-------|----------------|
| `com.barangayconnect` | Startup | `Main`: loads config, installs theme, opens the login window |
| `config` | Startup | `AppConfig` (settings from file/env), `AppContext` (creates and wires all DAOs and services) |
| `database` | Data | `ConnectionProvider` (connections, transactions, error translation), `SampleDataGenerator` (dev tool) |
| `dao` | Data | One DAO per table plus `BaseDAO` with the shared prepared-statement helpers |
| `model` | Shared | Plain data classes and enums used by all layers |
| `service` | Business | Authentication, residents, complaints, requests, dashboard, reports |
| `audit` | Business | `AuditService`: writes and reads the audit trail |
| `security` | Business | `PasswordHasher` (BCrypt), `AccessGuard` (role and ownership checks) |
| `validation` | Business | `InputValidator`: shared input rules |
| `reporting` | Business | `Report`: report data and CSV export |
| `exception` | Shared | `ValidationException`, `AuthorizationException`, `DataAccessException` |
| `datastructures.hashmap` | Business (DSA) | `CustomHashTable` |
| `datastructures.queue` | Business (DSA) | `CircularQueue` |
| `datastructures.priorityqueue` | Business (DSA) | `BinaryHeapPriorityQueue` |
| `algorithms.sorting` | Business (DSA) | `MergeSort` |
| `algorithms.searching` | Business (DSA) | `BinarySearch` |
| `ui.auth` | Presentation | Login and registration windows |
| `ui.admin` | Presentation | Admin window and its seven pages |
| `ui.resident` | Presentation | Resident window and its four pages |
| `ui.dialogs` | Presentation | Forms and detail/status dialogs |
| `ui.components` | Presentation | Theme, icons, reusable widgets, dashboard layout |

The suggested `controller` package was **not created**. Swing event handlers in each panel call
the services directly, so a separate controller layer would only forward calls and add classes
without adding behavior. The spec says not to create empty packages.

## 3. Class responsibility map

### Startup and configuration
| Class | Responsibility |
|-------|----------------|
| `Main` | Entry point; sets the uncaught-error handler, creates `AppContext`, shows `LoginFrame` on the EDT |
| `AppConfig` | Merges settings from `application.properties`, `barangayconnect.properties` and `BC_DB_*` env vars; builds JDBC URLs |
| `AppContext` | Creates every DAO and service once and connects them (manual dependency injection) |

### Data access
| Class | Responsibility |
|-------|----------------|
| `ConnectionProvider` | Opens connections; `inTransaction()` commits or rolls back multi-step work; converts `SQLException` into friendly `DataAccessException` |
| `BaseDAO` | Shared `query` / `queryForInt` / `update` helpers using prepared statements |
| `UserDAO` | Accounts: find by username/ID, insert, password/name/active updates |
| `ResidentDAO` | Residents: find, search, insert (+ code assignment), update, activate, delete, duplicate check |
| `ComplaintDAO` | Complaints: filtered search, open complaints, insert (+ code), status/priority updates, counts |
| `ServiceRequestDAO` | Requests: filtered search, insert (+ code), status updates, safe accept (`PENDING → UNDER_REVIEW`, version 1: `SUBMITTED → PENDING`), counts |
| `AuditLogDAO` | Audit entries: insert, recent, search, history of one record |
| `SampleDataGenerator` | Writes the repeatable synthetic `sample_data.sql` |

### Business logic
| Class | Responsibility | DSA used |
|-------|----------------|----------|
| `AuthenticationService` | Login (BCrypt check, inactive accounts blocked), logout, resident self-registration, password change, admin name change | |
| `ResidentService` | Resident CRUD, search, sorting, own-profile updates, transactional account + resident creation | **Hash table**, Merge Sort |
| `ComplaintService` | Submission (residents forced to own record), status rules, priority assignment, triage order, history | **Priority queue**, Merge Sort |
| `ServiceRequestService` | Submission, FIFO intake queue, accept-next, status rules, sorting, find by request number, history | **Circular queue**, **Merge Sort**, **Binary Search** |
| `DashboardService` | Summary numbers for both dashboards | |
| `ReportService` | Builds the six reports with date filters | Merge Sort, priority queue |
| `AuditService` | Writes audit entries (never breaks the main action), lists and searches them | |
| `AccessGuard` | `requireLoggedIn`, `requireAdmin`, `requireResident`, `requireOwnerOrAdmin` | |
| `PasswordHasher` | BCrypt hash and verify | |
| `InputValidator` | Required text, lengths, names, username, password strength, PH mobile, email, dates | |
| `Report` | Report title, period, columns, rows, summary lines; CSV export | |

### Data structures and algorithms
| Class | Responsibility |
|-------|----------------|
| `CustomHashTable<V>` | Separate-chaining hash table with String keys, polynomial hash + bit mixing, resizing |
| `CircularQueue<T>` | Fixed-capacity FIFO queue on a circular array |
| `BinaryHeapPriorityQueue<T>` | Array-based binary heap ordered by a `Comparator` |
| `MergeSort` | Stable, reusable top-down Merge Sort for any `List` + `Comparator` |
| `BinarySearch` | Iterative Binary Search by an extracted key, with optional step trace |

### Model
`User`, `Resident`, `Complaint`, `ServiceRequest`, `AuditLog` (data classes);
`UserRole`, `PriorityLevel`, `ComplaintStatus`, `RequestStatus` (enums; the status enums also
contain the allowed status-change rules).

### Presentation
| Class | Responsibility |
|-------|----------------|
| `LoginFrame` | Login form, show/hide password, database connection indicator, opens the dashboard for the role |
| `RegistrationFrame` | Resident self-registration |
| `DashboardShell` | Shared window layout for both roles: sidebar with top-level entries and collapsible groups (independent accordion for Admin, single-expand for Resident), icon-only mode with group flyouts, header, account menu pages (Account Settings), page switching, logout |
| `ResponsiveGridLayout` | Dashboard card grid that reflows to fewer columns on narrow windows |
| `AdminDashboardFrame` / `ResidentDashboardFrame` | Register each role's pages |
| `AdminHomePanel` | Admin dashboard cards, breakdowns, next complaint, recent activity |
| `ResidentManagementPanel` | Resident search/sort/add/edit/activate/delete |
| `ComplaintManagementPanel` | All complaints + priority queue view, priority and status actions |
| `ServiceRequestPanel` | All requests + intake queue view, Binary Search by number, status actions |
| `ReportsPanel` | Generate, print and export reports |
| `AuditTrailPanel` | Search the audit trail |
| `ResidentHomePanel`, `MyComplaintsPanel`, `MyRequestsPanel`, `ResidentProfilePanel` | Resident pages |
| `ResidentFormDialog`, `ComplaintFormDialog`, `ServiceRequestFormDialog` | Data entry forms |
| `StatusUpdateDialog`, `RecordDetailsDialog`, `ChangePasswordDialog` | Status changes, details + history, account settings |
| `Theme` | All colors, fonts and spacing; applies the look and feel |
| `UiFactory` | Styled buttons, inputs, cards, tables, badges, messages, `runAsync` |
| `PagedTablePanel<T>` | Reusable paginated table with empty state |
| `Icons` | Java2D-drawn line icons |
| `ResidentFieldsPanel` | Shared personal-information form (Admin add/edit resident) |
| `AccentOutlineButton` | White, thin-outlined choice button (Admin / Resident on the Login Page) |
| `BrandPanel` (ui.auth) | Branding panel of the Login and Create Your Account screens: logo, text, wave |
| `ResidentLookupPanel` | Admin lookup of a resident by ID (uses the hash table) |

## 4. Main application flow

```
Main
 └─ LoginFrame: "Welcome Back!" → choose Admin or Resident
      │   └─ login form ──(AuthenticationService.login(username, password, chosenRole))
      │         ├─ Admin    → AdminDashboardFrame
      │         └─ Resident → ResidentDashboardFrame
      └─ "Create Your Account" → RegistrationFrame
            (AuthenticationService.registerAccount: username + password only,
             Resident role, Resident ID from id_sequences)
            → LoginFrame opened on Resident Login with the username filled in

Example: Resident files a complaint
 ComplaintFormDialog → UiFactory.runAsync → ComplaintService.submit(user, input)
   → AccessGuard.requireLoggedIn → resident ID taken from the user's own record
   → InputValidator checks → ConnectionProvider.inTransaction(ComplaintDAO.insert)
   → AuditService.record(COMPLAINT_CREATE) → result shown on the EDT

Example: Admin handles the most urgent complaint
 ComplaintManagementPanel "Handle Next" → ComplaintService.peekMostUrgent(admin)
   → AccessGuard.requireAdmin → open complaints inserted into BinaryHeapPriorityQueue
   → peek() returns the root → StatusUpdateDialog → ComplaintService.updateStatus
   → status rule check (ComplaintStatus.canChangeTo) → ComplaintDAO.updateStatus → audit
```

## 5. Error handling

| Exception | Thrown when | Shown to the user as |
|-----------|-------------|----------------------|
| `ValidationException` | Bad input or a broken business rule | Its own message ("Please check your input") |
| `AuthorizationException` | Wrong role or someone else's record | Its own message |
| `DataAccessException` | Database unreachable or SQL failure (original `SQLException` is logged) | Friendly message ("Cannot connect to the database...") |
| Anything else | Programming error | "An unexpected error occurred" + details logged with `java.util.logging` |

No `catch` block in the project is empty. Failed transactions are rolled back in
`ConnectionProvider.inTransaction`.

## 6. Class and package count

The final project has **67 main classes in 21 packages** (plus 13 test classes).
The package count is inside the 18–22 target. The class count is above the 35–45 estimate
for these reasons:

- The spec's own suggested list (8 models, 5 DAOs, 7 services, 12 UI screens and 5 DSA classes)
  already adds up to 37 classes before configuration, security, validation, exceptions, dialogs
  and reusable components.
- One class per screen and per dialog keeps UI classes focused: most are under 300 lines.
  The largest are `UiFactory` (about 580 lines of small, independent factory methods) and
  `DashboardShell` (shared sidebar, header and navigation for both portals).
- Shared UI pieces (`PagedTablePanel`, `ResidentFieldsPanel`, `ResidentLookupPanel`,
  `DashboardShell`) remove code that would otherwise be duplicated across 4–6 screens.

No class exists only to raise the count. The table above gives each class's single job.

## Version 3 additions

The same layers are used for every new module: **Swing panel → service (rules and `AccessGuard`
role checks) → DAO (prepared statements) → MySQL**. `AppContext` creates and wires all of them.

| Area | Classes |
|------|---------|
| Startup upgrade | `database.SchemaMigrator` (called by `Main` before the Login Page; reads `schema_version`, runs `db/migration/V00n__*.sql`) |
| Shared services | `AttachmentService` (type by file content, 5 MB, 3 files, per-module owner checks), `NotificationService` (resident/admin/broadcast, unread counts, scheduled visibility), `TransactionService` (one list over all resident modules) |
| Modules | `AppointmentService`/`AppointmentDAO`, `EmergencyReportService`/`EmergencyReportDAO`, `AnnouncementService`/`AnnouncementDAO`, `EventService`/`EventDAO`, `LostFoundService`/`LostFoundDAO`, `FeedbackService`/`FeedbackDAO`, service catalogue in `ServiceRequestService`/`ServiceTypeDAO` |
| Status rules | Each status enum implements `model.WorkflowStatus` (`canChangeTo`, `isFinal`); services refuse any other transition |
| UI building blocks | `components.ListPage` (search/filter/table/actions page), `AttachmentPicker`, `AttachmentListPanel`, `dialogs.FormDialog`, `RecordViewer`, `RecordDetailsDialog`, `shared.NotificationsPanel`, `shared.AccountSettingsPanel` |
| Dashboards | `DashboardShell` (sectioned, scrollable sidebar; bell with unread count), `ResidentDashboardFrame` (13 pages: Dashboard + 3 groups + Account Settings in the account menu), `AdminDashboardFrame` (16 pages: Overview + 4 groups + Account Settings in the account menu) |

Every status change, assignment, publication and opened confidential complaint is written to the audit
trail with the previous and new value, and the resident concerned receives a notification in the same
action. Times are taken from the application clock (`BaseDAO.now()`), not from MySQL's `NOW()`, so the
times shown are correct even when the MySQL server uses a different time zone than the computer.

## Version 4: design system

The user interface layer gained a design system in `ui/components` (tokens in `Theme`, building
blocks in `UiFactory`, `Card`, `Dialogs`, `Toast`, `DateField`, `Charts`, `RecordList`, `Avatar`,
`Alert`, `WrapLayout`) and look-and-feel delegates in `ui/components/laf` (scroll bars, combo boxes,
tabs, check boxes). Pages only combine these components; services, DAOs and the database are
unchanged. `ConnectionProvider` now sets each session's time zone to the application's, so MySQL's
automatic timestamps match the times the application writes. Details: `docs/UI_REDESIGN.md`.
