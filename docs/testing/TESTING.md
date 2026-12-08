# Testing

## How to run

```bat
mvn clean test
```

- **Unit tests** (DSA, security, validation): no database needed.
- **Integration tests** (DAO and service): need a reachable MySQL 8 server. They create and reset
  a separate database, `barangayconnect_test`, using the same connection settings as the app
  (`barangayconnect.properties` or `BC_DB_*` environment variables). The database user needs
  privileges on `barangayconnect_test`. **If MySQL is not reachable, these tests are reported as
  skipped, not failed.**
- Every integration test starts from empty tables (`TestDatabase.freshContext()` re-runs
  `database/schema.sql`), so tests do not depend on each other or on the sample data.

## Executed results

### Version 6 – Dual-theme design system (Light, Dark, System default)

Run on Linux (OpenJDK 21, MariaDB 10.11 as the MySQL-compatible test server, Xvfb virtual display):
**155 tests, 155 passed, 0 skipped, 0 failed** (140 existing + 15 new). Maven Central was not
reachable in that environment, so the suite was compiled with `javac` against the exact dependency
JARs from the project's original shaded build and run with the JUnit 5 console launcher instead of
`mvn test`; `pom.xml` is unchanged.

| New test class | What it checks |
|---|---|
| `ui.ThemeSystemTest` (9) | Official Light and Dark palette values; the same token objects and derived tints/inks/alpha colors switch live; Swing UI defaults follow the theme; WCAG contrast of text, sidebar text, tooltips, solid buttons and **every status badge** in both themes; safe reading of stored values; Light/Dark/System default resolution with a simulated light and dark device; listeners; correct plural wording and "Ready for Release". |
| `service.ThemePreferencePersistenceTest` (4) | New accounts start at System default; Admin and Resident settings are saved independently and survive new logins; validation; **migration V004 on a version 3 database** adds the column, keeps rows, is repeatable. |
| `ui.ThemeSwitchingUiTest` (2) | On the real windows: the Appearance tiles switch the theme in the open window and save it; System default follows the device; the header moon/sun toggle switches, updates its tooltip and saves; a Resident's change never alters the Admin's; the Admin's saved Dark Mode applies after the Admin logs in on the same computer. |

### Version 5 – Dashboard and navigation redesign
Run on **2026-12-04** (Linux, OpenJDK 21.0.13, MySQL 8.0.46, Xvfb virtual display):
**140 tests, 0 failures, 0 errors, 0 skipped** = the 133 tests of version 4 + 7 new:

| New test | What it checks |
|----------|----------------|
| `ui.DashboardNavigationTest` (2) | On the real windows: Admin has the 4 groups with the right pages, independent accordion (two groups open together, second click closes), parent group opens for the active page; Resident has the 3 groups, single-expand (opening one closes the other), My Activities present and My Transactions absent, Dashboard directly accessible; Account Settings not in the sidebar but opened from the account menu (real click on the header chip and menu item); DSA Demonstration absent; every page of both portals opens; navigation works in icon-only mode and the active page survives collapse/expand. Skipped without a display. |
| `ui.ResponsiveGridLayoutTest` (3) | Column count follows the width, cards fill the row without overlap, preferred height counts every row |
| `ui.admin.AdminOverviewTextTest` (2) | Readable labels and colors of audit actions on the Overview timeline |

Build commands: `mvn clean test` and `mvn clean package` both ended in **BUILD SUCCESS** (140 tests) and
the packaged jar started. Maven Central was not reachable from the build environment, so Maven ran
offline with Ubuntu's packaged plugin versions (compiler 3.10.1, surefire 2.22.3, jar 3.3.0, shade
3.4.1, JUnit 5.10.1) on a copy of the project; the delivered `pom.xml` is unchanged. The same sources
were also compiled with `javac --release 21` and run with the JUnit console launcher, with the same result.

Visual checks (screenshots inspected, sample database of `database/sample_data.sql`): Admin Overview at
1180 × 700, 1320 × 820, 1600 × 1000 and full page; groups open, active page, icon-only mode and flyout,
account menu, Account Settings; Resident Dashboard at 1180 × 700 and 1320 × 820, single-expand states,
My Activities, Emergency Report, icon-only mode and flyout, account menu, Account Settings.
Not checked here: rendering on Windows, and the password change / notification preference screens
by hand (the page is unchanged; the password change is covered by `AuthenticationServiceTest`,
the notification preference by `ModuleWorkflowTest`).

### Version 4 – UI/UX redesign
Run on **2026-12-03**: **133 tests, 0 failures, 0 errors, 0 skipped** (127 from version 3 + 6 in the
new `ui.DesignSystemTest`: every status of every module has a badge color, initials, profile
completion, chart data, relative times, dialog icons). Same environment as below.

GUI checks on the real application (Linux, Xvfb, Inter font):
- **Sweep at 1320 × 820 and at the minimum size 1180 × 700**, both roles, through `Main`: all 13
  Resident and 17 Admin pages open, no error dialog, and an automatic check found no button, field or
  combo box cut off at the edge of the window.
- **End-to-end flow** (Create Account → profile → confidential complaint → Admin status change →
  notifications → My Transactions → restart): passed with the new dialogs and toasts.
- **Screenshots checked by eye**: both dashboards, every module page, collapsed sidebar, notification
  dropdown, account menu, toast, form / details / status / confirmation dialogs, date picker, Login and
  Create Your Account.
- **Time zone**: in the application's database session MySQL `NOW()` equals Java's local time.

Your Windows 11 build (reports in the `target` folder of the uploaded ZIP, NetBeans JDK 25):
version 3 compiled, 41 unit tests passed, 86 database tests were **skipped** because `barangay_app`
had no rights on `barangayconnect_test` (fix: `docs/SETUP_WINDOWS.md`, step 3).

### Version 3 – complete system
Run on **2026-12-03**: **127 tests, 0 failures, 0 errors, 0 skipped** (93 original + 16 Phase 1–2 +
18 new). Environment: OpenJDK 21, MySQL Server 8.0, MariaDB Connector/J 2.7.6, JUnit 5 console launcher
(see the honest note below: no Maven Central access in this environment).

| Test class (tests) | Checks |
|--------------------|--------|
| `AdminResidentIntegrationTest` (7) | Complete complaint flow from registration to restart; residents isolated from each other in every module; profile rules and picture; file validation (type by content, size, count); 15 categories and *Others*; resident account management; empty database shows zero counters |
| `ModuleWorkflowTest` (11) | Service catalogue and 7-status request workflow (invalid jumps refused); appointment capacity and double booking; **8 simultaneous bookings never exceed capacity**; emergency workflow; announcement publishing, scheduling and visibility; events publish/update/cancel; lost and found; feedback internal notes never reach residents; notification inbox and broadcast; every report generates from real records; My Transactions combines every module without duplicates |
| Updated: `ComplaintServiceTest`, `ServiceRequestServiceTest`, `ReportAndDashboardServiceTest`, `ResidentServiceTest`, `TestDatabase` | New statuses, categories, required nationality and purok |

**Database upgrade (scripted, on a copy of the original version 1 database with sample data):**
- First start: v1 → v3 applied; 600 residents, 800 complaints, 900 requests kept; statuses converted
  (complaints Submitted → Pending; requests Submitted → Pending, Pending → Under Review); `updated_at`
  of every record unchanged.
- Second start: nothing applied. Schema afterwards equivalent to a fresh `schema.sql` (only index order differs).
- Manual path: `002` and `003` run as root with `--force`, then the application started with a
  SELECT/INSERT/UPDATE/DELETE-only user: nothing left to apply, application starts.
- User without CREATE/ALTER rights and an old database: the startup dialog shows the MySQL message and
  the GRANT to run; nothing is changed.
- Fresh installs: `schema.sql` + `sample_data.sql` (41 users, 600 residents) and `schema.sql` +
  `clean_start.sql` (1 user, 0 records, next Resident ID RES-001).

**GUI (real application under Xvfb, 1320 × 820, Linux fonts):**
- Sweep through `Main` (startup upgrade, Login Page, both roles): all 13 Resident and 17 Admin pages open
  with no error dialog; an automatic check found no button, field or list cut off at the window edge.
- End-to-end flow on the real screens: Create Account → RES-601 → complete profile → confidential
  *Others* complaint with confirmation → CMP-000801 Pending → Admin sees it masked → Admin sets Under
  Review → database shows Under Review → resident has 2 unread notifications → My Transactions shows
  Under Review → same after restarting the application.

**Not verified in this environment:** Windows 10/11 and NetBeans, `mvn clean test` with MySQL
Connector/J 9.1.0, Windows fonts (Segoe UI). Please run *Clean and Build* and `mvn clean test` on your computer.

### Phase 1 + 2 enhancements (login redesign, Create Your Account, Resident IDs)
Run on **2026-12-03**: **109 tests, 0 failures, 0 errors, 0 skipped** (the 93 tests below plus
16 new tests in `service.RegistrationAndResidentIdTest`). Environment: OpenJDK 21.0.13, MySQL Server
8.0.46, MariaDB Connector/J 2.7.6, JUnit 5.10 (same sandbox setup as described in the note below).

| New test | Checks |
|----------|--------|
| `accountOnlyRegistrationCreatesResidentWithFirstId` | Username + password only; RES-001; profile marked incomplete; can log in |
| `registrationAlwaysCreatesResidentRoleNeverAdmin` | Public registration can never create an Admin |
| `passwordIsStoredAsBcryptHashNotPlainText` | BCrypt hash stored |
| `requiredFieldsAreValidated`, `mismatchedConfirmationIsRejected`, `weakPasswordIsRejected` | Validation |
| `duplicateUsernameIsRejectedEvenWithDifferentCase` | Duplicate usernames refused; refused attempts use no ID |
| `registrationIsRecordedInAuditTrail` | REGISTER entry with the Resident ID |
| `idsAreSequentialAndSharedWithAdminAddedResidents` | One ID series for self-registered and Admin-added residents |
| `deletedResidentIdIsNeverReused` | A deleted resident's ID is not handed out again |
| `registrationStopsWhenCapacityIsReached` | RES-699, RES-700, then refused; Admin *Add resident* also refused |
| `simultaneousRegistrationsNeverGetTheSameId` | 12 registrations on 6 threads: 12 different IDs |
| `roleCheckedLoginAcceptsMatchingRole`, `roleCheckedLoginRefusesTheOtherRole` | Admin / Resident choice on the Login Page |
| `incompleteProfileCannotSubmitUntilCompleted` | Complaints refused until the profile is complete |
| `incompleteResidentsAreListedSafelyForAdmin` | Admin lists, sorting and search work with incomplete profiles |

Also executed for this phase (outside `mvn test`):
- **Migration on an existing database:** the original 1.0 `schema.sql` + original `sample_data.sql`
  (600 residents, 800 complaints, 900 requests) were loaded, then
  `migrations/002_registration_and_resident_ids.sql` was run **twice**. Result: no rows lost
  (800 complaints still present), codes `RES-00001`..`RES-00600` became `RES-001`..`RES-600`,
  audit references updated, next Resident ID `RES-601`, second run changed nothing.
- **Fresh install:** new `schema.sql` + `sample_data.sql` load without errors (counter at 601);
  new `schema.sql` + `clean_start.sql` give one Admin account, zero complaints, first registration `RES-001`.
- **Click-through of the real screens** (buttons clicked programmatically on a virtual display):
  Admin login opens the Admin dashboard; an Admin account on the Resident form is refused with
  "This is not a Resident account..."; wrong password shows the generic message; an existing
  resident logs in; Create Your Account refuses mismatched passwords and a taken username,
  then succeeds with `RES-601`; the Resident Login reopens with the username filled in; the new
  resident's dashboard shows zero counters and "Your profile is not complete yet"; **Submit Complaint**
  shows "Please complete your profile..." before any form opens.

### Version 1.0

Run on **2026-12-02**: **93 tests, 0 failures, 0 errors, 0 skipped.**

| Test class | Type | Tests | Result |
|------------|------|------:|--------|
| `datastructures.CustomHashTableTest` | Unit | 9 | Pass |
| `datastructures.CircularQueueTest` | Unit | 7 | Pass |
| `datastructures.BinaryHeapPriorityQueueTest` | Unit | 5 | Pass |
| `algorithms.MergeSortTest` | Unit | 5 | Pass |
| `algorithms.BinarySearchTest` | Unit | 5 | Pass |
| `security.SecurityAndValidationTest` | Unit | 10 | Pass |
| `dao.DaoIntegrationTest` | Integration (MySQL) | 5 | Pass |
| `service.AuthenticationServiceTest` | Integration (MySQL) | 11 | Pass |
| `service.ResidentServiceTest` | Integration (MySQL) | 13 | Pass |
| `service.ComplaintServiceTest` | Integration (MySQL) | 9 | Pass |
| `service.ServiceRequestServiceTest` | Integration (MySQL) | 8 | Pass |
| `service.ReportAndDashboardServiceTest` | Integration (MySQL) | 6 | Pass |
| **Total** | | **93** | **All pass** |

Also checked: with MySQL unreachable (wrong port and password), the build still succeeds.
41 unit tests pass and the 52 integration tests are reported as skipped.

### Test environment (honest note)
The tests were executed in a Linux build sandbox with OpenJDK 21.0.13 and **MySQL Server 8.0.46**.
That sandbox could not reach Maven Central, so the build was run offline with Ubuntu's packaged
Maven 3.8.7 plugins. The JDBC driver there was **MariaDB Connector/J 2.7.6**, which accepts the
same `jdbc:mysql://` URL. The project's `pom.xml` uses the official **MySQL Connector/J 9.1.0**
and current plugin versions, which Maven downloads automatically on a normal internet connection.
The Java source, SQL and tests are the same in both setups. Run `mvn clean test` once on your own
computer to confirm the result with the official driver.

## Test scenarios covered

### Data structures and algorithms
| Scenario | Test |
|----------|------|
| Hash table insert, search, update, delete | `putAndGetReturnStoredValue`, `putExistingKeyUpdatesValueWithoutGrowing`, `removeDeletesOnlyTheGivenKey` |
| Collision handling by separate chaining | `collisionsAreHandledBySeparateChaining` ("Aa" and "BB" have identical hashes) |
| Resize keeps all 1,000 entries reachable | `resizeKeepsAllEntriesReachable` |
| Sequential IDs spread across buckets | `sequentialCodesSpreadAcrossBuckets` |
| Queue FIFO order and wrap-around | `itemsLeaveInFifoOrder`, `indexesWrapAroundAndReuseFreedSlots`, `manyCyclesKeepFifoOrder` |
| Queue full/empty errors | `enqueueOnFullQueueThrows`, `dequeueAndPeekOnEmptyQueueThrow` |
| Heap property after every operation | `heapPropertyHoldsAfterEveryOperation` (1,000 random values) |
| Complaint priority ordering (priority, then age) | `complaintsAreOrderedByPriorityThenAge` |
| Merge Sort correctness, edge cases, stability | `sortsRandomNumbers`, `handlesEmptySingleAndAlreadySortedLists`, `isStableForEqualKeys` |
| Binary Search found / missing / edge cases | `findsEveryExistingKey`, `returnsNotFoundForMissingKeys`, `handlesEmptyAndSingleItemLists` |
| Binary Search uses ≤ log₂n + 1 steps | `needsAtMostLogNComparisons` |

### Authentication and security
| Scenario | Test |
|----------|------|
| Valid login (Admin and Resident) | `validAdminLoginSucceeds`, `registrationCreatesLinkedAccountAndResidentRecord` |
| Invalid login; same message for wrong password and unknown user | `wrongPasswordAndUnknownUserGiveTheSameMessage`, `blankCredentialsAreRejected` |
| Passwords stored as BCrypt, salted | `passwordIsStoredAsBcryptHashNotPlainText`, `hashIsSaltedAndVerifiable` |
| Damaged hash never matches | `invalidStoredHashNeverMatches` |
| Duplicate account / duplicate person prevention | `duplicateUsernameIsRejected`, `duplicatePersonIsRejected` |
| Failed registration leaves no orphan account (transaction) | `failedRegistrationLeavesNoOrphanAccount` |
| Password rules and confirmation | `weakOrMismatchedPasswordsAreRejected`, `passwordRules` |
| Change password requires the current password | `changePasswordRequiresCurrentPassword` |
| Logins and failed logins audited | `loginAndFailedLoginAreAudited` |
| Role checks | `adminChecks`, `inactiveUserIsTreatedAsLoggedOut`, `ownerOrAdminCheck` |
| Input validation rules | `usernameRules`, `contactAndEmailRules`, `nameAndDateRules`, `textLengthLimits` |
| SQL injection text treated as data | `searchTextIsNotExecutedAsSql` |

### Role restrictions and resident data isolation
| Scenario | Test |
|----------|------|
| Resident cannot use Admin resident operations | `residentCannotUseAdminOperations` |
| Resident cannot read another resident's record | `residentCannotReadAnotherResidentsRecord` |
| Residents see only their own complaints; cannot open others' details/history | `residentsOnlySeeTheirOwnComplaints` |
| Residents see only their own requests; cannot use Admin request actions | `residentsOnlySeeTheirOwnRequests` |
| Resident cannot change complaint status/priority or see the triage queue | `residentCannotChangeStatusOrPriority` |
| Resident cannot generate reports or see the Admin dashboard | `residentsCannotGenerateReports`, `residentDashboardShowsOnlyOwnCounts` |

### Resident management
Add with/without account, hash lookup by code, search by code or name, Merge Sort orderings,
update keeps the account name in sync, invalid input rejected, own-profile update limited to
contact fields, deactivation blocks login and activation restores it, residents with submissions
cannot be deleted, deletion removes the linked account (`ResidentServiceTest`, 13 tests).

### Complaints and service requests
| Scenario | Test |
|----------|------|
| Resident submission forced to own record and Normal priority | `residentSubmissionIsForcedToOwnRecordAndNormalPriority` |
| Admin walk-in complaint with priority | `adminCanFileForResidentWithPriority` |
| Status rules (no going back, rejection needs remarks, closed is final) | `statusRulesAreEnforced`, `statusMovesForwardOnly` |
| Priority queue excludes closed complaints and orders correctly | `triageOrderFollowsPriorityThenAge` |
| History recorded for every change | `historyRecordsEveryChange` |
| Filters (status, priority, text, date range) and sorting | `filtersAndSortingWork`, `sortingByDateUsesMergeSort` |
| FIFO intake queue, including live enqueue after rebuild | `intakeQueueAcceptsRequestsInFifoOrder` |
| Queue skips requests already handled | `queueSkipsRequestsAlreadyHandledManually` |
| Binary Search by request number (case-insensitive, ≤ 6 steps for 40 items) | `binarySearchFindsRequestByCode` |
| Invalid complaint/request input rejected | `invalidComplaintsAreRejected`, `invalidRequestTypeIsRejected` |

### Reports and dashboard
All six report types generate and export to CSV; report contents match the data; the Priority
Complaint Summary lists Urgent first; date filters exclude out-of-range records; dashboard counts
are correct (`ReportAndDashboardServiceTest`, 6 tests).

### Database (DAO)
Sequential code generation, rollback of a failed transaction, the database-level unique person
constraint, partial-text search (`DaoIntegrationTest`, 5 tests).

## User interface checks (performed, not automated in `mvn test`)

The Swing screens were run on a virtual display (Xvfb) against the 2,300-record sample database
and checked as follows. These checks used small developer scripts that are not part of the
project, because GUI tests need a display and would fail on a build machine without one.

1. **Screenshot review of all 23 screens and dialogs**: login, registration, every Admin page
   and tab, the five DSA demonstration tabs, the add-resident / record-complaint / details
   dialogs, and every Resident page. Layout problems found this way were fixed: registration form
   overflowing sideways, truncated table columns, misaligned DSA explanation text, and empty
   space on the dashboard. Updated screenshots are in `docs/user-manual/screenshots/`.
2. **End-to-end UI workflows** driven through the real Swing components (filling fields,
   clicking buttons), then checked in the database. All passed:
   - Register a new resident through `RegistrationFrame` → success message shown
   - Registration window closes and the login window reopens
   - Log in through `LoginFrame` → Resident dashboard opens
   - File a complaint through `ComplaintFormDialog` → saved with the resident as owner
   - Admin selects Resolved + remarks in `StatusUpdateDialog` → status and remarks saved
   - The resident can see the complaint's two history entries
   - Wrong password through `LoginFrame` → "Invalid username or password." shown
3. **Packaging**: `mvn package` produced `target/BarangayConnect.jar` (339 classes, `Main-Class`
   set). `jpackage --type app-image` created a self-contained app, and its launcher opened the
   login screen and connected to MySQL. A Windows `.exe` installer could not be built in the
   Linux sandbox (see below).

## Performance with the sample dataset

With 600 residents, 800 complaints and 900 service requests:
- Loading and Merge-Sorting all 600 residents for the Residents page: about 110 ms (mostly the
  database query).
- Building the complaint heap from 183 open complaints, including the database read: about 6 ms.
- Detailed DSA timings for 1,000 to 100,000 items are in
  [`DSA_ANALYSIS.md`](../dsa-analysis/DSA_ANALYSIS.md#measured-performance).

## Known limitations

- **Windows installer not built here:** `scripts\package.bat` must be run on Windows. The `.exe`
  and `.msi` types also need the WiX Toolset; `package.bat app-image` works without it.
- **No automated GUI tests in the Maven build** (see above for the manual and scripted checks).
- **Seeded records have no history:** `sample_data.sql` inserts records directly, so their
  "History" tables are empty until someone changes them in the app.
- **In-memory DSA caches are per running app:** the resident hash table and the intake queue are
  rebuilt from the database when their screens are opened or refreshed. If two Admins use
  different computers at the same moment, each sees the other's new records after a refresh.
  The database stays correct: accepting a request uses a conditional `UPDATE ... WHERE status = ...`,
  so two Admins can never accept the same request twice.
- **Printing** prints the report table with its title and page numbers. The summary lines appear
  on screen and in the CSV export, but not on the printout.
- **Dates are typed as YYYY-MM-DD.** There is no calendar picker, to avoid an extra library.
- The project contains **no TODO or FIXME comments**.
