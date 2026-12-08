# BarangayConnect Enhancements – Change Log

This file records what changed in each enhancement phase, which files were touched,
how the database changed, and how the change was tested. Version 1.0 features are
unchanged unless listed here.

---

## Version 6 – Dual-theme design system (2026-12-05)

- **Official palette**: Navy Blue `#173B63`, Teal Green `#287D70`, Royal Blue `#2563EB`, slate
  neutrals; both portals use the Navy sidebar (Admin accent Royal Blue, Resident accent Teal).
- **Light Mode, Dark Mode, System default**: live color tokens in `Theme`, applied instantly to every
  window; header moon/sun toggle; *Appearance* in Account Settings; System default follows the OS.
- **Saved per account**: `users.theme_preference` (migration V004, automatic, no data changed).
- Accessibility and wording: status badge contrast ≥ 4.5:1 in both themes, deeper solid button
  fills, correct singular/plural, "Ready for Release", complaint table widths.
- Tests: 155 passed (15 new). Details: [IMPLEMENTATION_REPORT_V6.md](IMPLEMENTATION_REPORT_V6.md).

---

## Version 5 – Dashboard and navigation redesign (2026-12-04)

- **Admin sidebar**: Overview, then four independently collapsible groups (Resident, Service, Community,
  System Management). **Resident sidebar**: Dashboard, then three single-expand groups (Resident
  Services, Community, My Account). Chevrons, active highlight, automatic opening of the active page's
  group, icon-only mode with group flyout menus, unread indicators on group headings.
- **Account Settings** moved from the sidebar to the account menu (upper right) in both portals; the
  existing page and its functions are unchanged.
- **DSA Demonstration** removed from the Admin navigation (UI class `DsaDemoPanel` deleted; DSA
  classes, integrations and tests kept).
- **My Transactions** renamed **My Activities** (same page, service and records).
- **Admin Overview** reorganized into Needs attention, Summary, Analytics, Recent Records, Activity and
  Actions, with a responsive card grid (`ResponsiveGridLayout`).
- **Resident Dashboard**: permanent emergency shortcut that opens the emergency report form directly.
- Database impact: **none** (no schema, migration or data change). Dependencies: none added.
- Files: `ui/components/DashboardShell.java`, `Icons.java`, `RecordList.java`, new
  `ResponsiveGridLayout.java`; `ui/admin/AdminDashboardFrame.java`, `AdminHomePanel.java`, deleted
  `DsaDemoPanel.java`; `ui/resident/ResidentDashboardFrame.java`, `ResidentHomePanel.java`,
  `EmergencyReportPanel.java`, `TransactionsPanel.java`; `ui/dialogs/ServiceRequestFormDialog.java`
  (help text); javadoc in `model/Transaction.java`, `service/TransactionService.java`; new tests
  `ui/DashboardNavigationTest.java`, `ui/ResponsiveGridLayoutTest.java`,
  `ui/admin/AdminOverviewTextTest.java`.
- Tests: 140 run, 0 failures, 0 skipped. Details: [UI_REDESIGN.md §11](UI_REDESIGN.md),
  [testing/TESTING.md](testing/TESTING.md).

---

## Version 4 – System-wide UI/UX redesign (2026-12-03)

The complete interface of both portals was modernized through a shared design system (tokens,
look-and-feel delegates, cards, buttons, badges, tables, date picker, dialogs, toasts, charts),
with a collapsible sidebar, notification dropdown and account menu, redesigned dashboards, card
feeds for announcements, events and notifications, and fixes for the bugs found on the way (time
zone of MySQL's automatic times, empty Account Information card, hidden toolbar buttons). No
business logic, database structure or dependency changed. Full report, file list, test results and
completion checklist: [UI_REDESIGN.md](UI_REDESIGN.md). Windows setup: [SETUP_WINDOWS.md](SETUP_WINDOWS.md).

---

## Version 3 – Complete system (2026-12-03)

### Root cause of "Could not load the resident profile..."
After the Phase 1+2 build, the application code read the column `residents.profile_completed`,
but the database on the Windows computer had never received migration 002 (it was a manual SQL
file). Every resident query therefore failed with *Unknown column 'profile_completed'*, which the
dashboard reported as "Could not load the resident profile".

**Fix (not just a hidden message):** the application now upgrades its own database at startup.
`database/SchemaMigrator` reads the `schema_version` table and applies every missing migration
(`src/main/resources/db/migration/V002__...sql`, `V003__...sql`) before the Login Page opens.
- It never deletes rows; it only adds tables and columns, fills new columns and renames status values.
- Every statement is safe to repeat ("already exists" errors are skipped), so an interrupted upgrade
  can simply be run again. One-time data conversions are guarded by `schema_migration_steps`.
- Records keep their real last-change time (`updated_at` is not touched by the conversions).
- If the upgrade cannot run, a dialog shows the real MySQL reason. For a database user without
  CREATE/ALTER rights it shows the exact GRANT (or tells you to run the migration once as root).
- Tested on the original v1 schema and sample data: v1 → v3 in one start, all 600 residents, 800
  complaints and 900 service requests kept, second start changes nothing, resulting schema identical
  to a fresh `schema.sql` install.

### Modules (Resident side and matching Admin side)
| Module | Resident | Admin |
|--------|----------|-------|
| My Profile | Personal Information, Account Information, Security Settings, Profile Management tabs; nationality; Purok 1–7 dropdown; profile picture (JPG/PNG/GIF, 5 MB); age calculated | Resident Profile Records (complete/incomplete, view), Residents (edit) |
| Complaints | 15 categories, "Others" requires a category; evidence (max 3 files, 5 MB each, type checked by file content) with preview; confidential flag; confirmation before submit; starts **Pending** | Search/filter, priority, **assign handler**, status Pending → Under Review → In Progress → Resolved / Rejected, history, confidential details masked until "Open confidential details" (audited) |
| Service Requests | Choose from the service catalogue, supporting documents, track 7 statuses | Catalogue (add/edit/activate services, fee, requirements, processing time), FIFO intake queue, Pending → Under Review → Approved → Processing → Ready for Release → Completed / Rejected; invalid jumps refused |
| Appointments | Book a slot, cancel, see upcoming/past | Schedules (date, time, capacity), approve/reject, reschedule, cancel, Completed / No Show; no double booking, capacity enforced under concurrent bookings |
| Emergency Report | Report with location and photo; warning that the form does not replace hotlines (911) | New → Acknowledged → Responding → Resolved → Closed, responder notes |
| Announcements | Published announcements with attachments | Draft, publish (now or scheduled), unpublish, archive, delete, category, attachments |
| Events & Activities | Upcoming and past events | Create, publish, update, cancel (residents are notified) |
| Lost and Found | Report lost/found items with photo; contact details visible only to the reporter and Admin | Review, mark Claimed / Returned with notes |
| Feedback & Suggestions | Submit feedback, a suggestion or a service rating (1–5); follow its handling status | Categories, internal notes (never shown to residents), handling status (residents are notified) |
| My Transactions | One list of complaints, requests, appointments, emergency, lost-and-found and feedback records; search, type/status filters, sort, details with history and related notifications | – |
| Notifications | Bell with unread counter, mark read, mark all read | Monitoring of all notifications, broadcast to all residents |
| Account Settings | Display name, password, announcement/event notifications | Same for the Admin |
| Overview / Dashboard | Greeting, Resident ID, 5 counters, latest announcements, upcoming events, recent activities, quick actions | 13 statistics, needs-attention bar, recent complaints/requests/emergencies/activities, upcoming appointments, quick actions |
| Reports | – | Resident List, complaints, requests, pending, resolved, priority, **appointments, emergency reports, events, lost and found, feedback**; date range, status filter, print, CSV |
| Audit trail | – | Every important action with **previous and new value** |
| Resident Accounts | – | List accounts, activate/deactivate, set a new password |

Every new feature is checked in the service layer (`AccessGuard`): a resident can only read and
change their own records, even if a button were somehow reached. All SQL uses prepared statements.
Empty tables show an empty-state message and counters show 0; no demo records are inserted.

### Decisions taken
1. **No Staff role.** Two roles stay (Admin, Resident); "assign handler" picks an Admin account.
2. Service fees, requirements and processing times are **left empty** for the barangay to fill in
   (no invented values). The existing service names are kept.
3. A complaint may go straight from Pending to Resolved or Rejected (for simple cases).
4. The password change moved from the header to **Account Settings** (both roles).
5. Files are stored in MySQL (`attachments`, MEDIUMBLOB), so every computer that uses the database
   sees the same files. MySQL's `max_allowed_packet` must be at least 8 MB (the MySQL 8 default is 64 MB).

### Database changes (migration V003)
| Object | Change |
|--------|--------|
| `schema_version`, `schema_migration_steps` | **New**: applied migrations and one-time conversion markers |
| `attachments` | **New**: uploaded files for every module |
| `service_types`, `appointment_slots`, `appointments`, `emergency_reports`, `announcements`, `events`, `lost_found_reports`, `feedback`, `notifications` | **New tables** |
| `residents` | + `nationality`, `purok` (CHECK Purok 1–7, filled from the address where it names a purok), `profile_photo_id` |
| `complaints` | status SUBMITTED → **PENDING**; + `category_other`, `is_confidential`, `assigned_admin_id` |
| `service_requests` | statuses now Pending, Under Review, Approved, Processing, Ready for Release, Completed, Rejected (old SUBMITTED → Pending, old accepted PENDING → Under Review) |
| `audit_logs` | + `old_value`, `new_value` |
| `users` | + `notify_announcements` |

No table, column or row was removed. No class or package was removed or renamed. `pom.xml` is unchanged
(no new dependencies).

### Files
**New (main code):** `database/SchemaMigrator`; models `WorkflowStatus`, `AppointmentStatus`,
`EmergencyStatus`, `EventStatus`, `FeedbackStatus`, `LostFoundStatus`, `PublicationStatus`, records
`Attachment`, `PendingFile`, `Notification`, `ServiceType`, `AppointmentSlot`, `Appointment`,
`EmergencyReport`, `Announcement`, `CommunityEvent`, `LostFoundReport`, `Feedback`, `Transaction`;
DAOs `AttachmentDAO`, `NotificationDAO`, `ServiceTypeDAO`, `AppointmentDAO`, `EmergencyReportDAO`,
`AnnouncementDAO`, `EventDAO`, `LostFoundDAO`, `FeedbackDAO`; services `AttachmentService`,
`NotificationService`, `AppointmentService`, `EmergencyReportService`, `AnnouncementService`,
`EventService`, `LostFoundService`, `FeedbackService`, `TransactionService`; UI
`components/ListPage`, `AttachmentPicker`, `AttachmentListPanel`, `dialogs/FormDialog`,
`RecordViewer`, `shared/NotificationsPanel`, `AccountSettingsPanel`, resident panels
`ResidentAppointmentsPanel`, `EmergencyReportPanel`, `AnnouncementsPanel`, `EventsPanel`,
`LostFoundPanel`, `FeedbackPanel`, `TransactionsPanel`, admin panels `AdminActions`,
`ServiceCatalogPanel`, `AppointmentManagementPanel`, `EmergencyManagementPanel`,
`AnnouncementManagementPanel`, `EventManagementPanel`, `LostFoundManagementPanel`,
`FeedbackManagementPanel`, `AdminNotificationsPanel`, `ResidentAccountsPanel`,
`ResidentProfileRecordsPanel`. Resources `db/migration/V002__...sql`, `V003__complete_system.sql`.
Manual script `database/migrations/003_complete_system.sql`.

**New tests:** `AdminResidentIntegrationTest` (7), `ModuleWorkflowTest` (11).

**Modified:** `Main`, `AppContext`, `AuditService`, `BaseDAO`, `UserDAO`, `ResidentDAO`,
`ComplaintDAO`, `ServiceRequestDAO`, `AuditLogDAO`, models `Complaint`, `ComplaintStatus`,
`RequestStatus`, `Resident`, `User`, `AuditLog`, `ServiceRequest`, `Report`, services
`AuthenticationService`, `ResidentService`, `ComplaintService`, `ServiceRequestService`,
`DashboardService`, `ReportService`, UI `DashboardShell`, `PagedTablePanel`, `Icons`, `Theme`,
`ResidentFieldsPanel`, `ComplaintFormDialog`, `ServiceRequestFormDialog`, `RecordDetailsDialog`,
`AdminDashboardFrame`, `AdminHomePanel`, `ComplaintManagementPanel`, `ServiceRequestPanel`,
`ReportsPanel`, `AuditTrailPanel`, `ResidentDashboardFrame`, `ResidentHomePanel`,
`MyComplaintsPanel`, `MyRequestsPanel`, `ResidentProfilePanel`; `database/schema.sql`,
`sample_data.sql`, `migrations/002_...sql`; tests `TestDatabase`, `ComplaintServiceTest`,
`ServiceRequestServiceTest`, `ReportAndDashboardServiceTest`, `ResidentServiceTest`; documentation
and screenshots.

### Test results
- **127 automated tests, 0 failures** (93 original + 16 Phase 1–2 + 18 new), MySQL 8.0.
- **Startup upgrade** from the original v1 database: passed (see above); manual upgrade path
  (002 + 003 as root, then the app with a SELECT/INSERT/UPDATE/DELETE-only user): passed.
- **GUI sweep** through the real `Main` startup: all 13 Resident and 17 Admin pages open with no
  error dialog and no control cut off at 1320 × 820.
- **GUI end-to-end flow** on the real screens: Create Account (RES-601) → complete profile →
  confidential "Others" complaint with confirmation (CMP-000801, Pending) → Admin sees it masked →
  Admin sets Under Review → database updated → resident has 2 unread notifications → My Transactions
  shows Under Review → still correct after restarting the application.

### Not verified here (please check on your computer)
- Running on Windows / NetBeans and the Maven build (`mvn clean test`) with MySQL Connector/J 9.1.0.
  This environment had no access to Maven Central; the same sources and tests were compiled with
  the JDK and run with the MariaDB JDBC driver on Linux.
- Fonts: screenshots were taken on Linux; Windows uses Segoe UI, so widths differ slightly.

---

## Phase 1 + 2 – Login Page redesign, Create Your Account, Resident IDs (2026-12-03)

### What changed

**Login Page (Phase 1)**
- New left branding panel (`BrandPanel`): BarangayConnect logo (now a real image, about 195 px tall at
  the default window size instead of the old 54 px icon, and scaled to the window height), clear space between logo and title, all text
  centre-aligned, the three service lines without icons, a fading divider and the blue-green wave.
- Right panel: accent bar, **Welcome Back!**, **Login your account**, and two white buttons with
  thin borders: **Admin** (blue) and **Resident** (green), with simple hover and click feedback.
- Choosing a button shows the matching login form (**‹ Back** or Esc returns). The form uses the
  existing `AuthenticationService`; it now also checks that the account has the chosen role, so an
  Admin account cannot log in through "Resident" and the other way round. Wrong-password messages
  are unchanged ("Invalid username or password." for both unknown user and wrong password).
- **Create Your Account** link under the two buttons (and on the Resident form).
- The database-connection line at the bottom is kept.

**Create Your Account (Phase 1 + 2)**
- `RegistrationFrame` now asks only for **Username, Password, Confirm Password** and uses the same
  branding panel. Required-field, confirmation and password-strength checks; duplicate usernames
  are refused (also when two people pick the same name at the same moment).
- The account always gets the **Resident** role. There is no way to register an Admin publicly.
- After success the Resident ID is shown, and the **Resident Login** opens with the username filled
  in: Create Account → Resident Login → Resident Dashboard → Complete Profile.
- Until the profile is complete, the dashboard says so, and **Submit Complaint / Request a Service**
  show "Please complete your profile..." instead of opening the form (the services also refuse it).
  The full **My Profile** module (where residents complete the profile themselves) is Phase 3.
  Until then, an Admin can complete it under *Residents > Edit*.

**Resident IDs (Phase 2)**
- Format `RES-001` … `RES-700`, stored in `residents.resident_code` (unique).
- Handed out by the new `id_sequences` table, locked with `SELECT ... FOR UPDATE` inside the
  registration transaction: never duplicated (tested with 12 parallel registrations), never reused
  (the counter only moves forward, even after a delete), and refused after 700.
- Self-registered and Admin-added (walk-in) residents share the one ID series and the 700 capacity.
- Old five-digit IDs typed into search (for example `RES-00042`) still find the resident (`RES-042`).

### Decisions taken (defaults from the Phase 0 assessment)
1. Existing IDs converted from `RES-00042` to `RES-042` (same number); audit references updated.
2. The 700 capacity counts all resident records (one ID series).
3. Sample data kept as an optional demo; new `clean_start.sql` for an empty system. Nothing in your
   database is deleted by the migration.
4. Logo taken from the approved reference image (background removed). Replace
   `src/main/resources/images/logo.png` with the original PNG for the sharpest result
   (any size; transparent background; it is scaled automatically).

### Files

**New**
| File | Purpose |
|------|---------|
| `src/main/java/com/barangayconnect/ui/auth/BrandPanel.java` | Shared branding panel with logo and wave |
| `src/main/java/com/barangayconnect/ui/components/AccentOutlineButton.java` | Admin / Resident choice button |
| `src/main/java/com/barangayconnect/ui/resident/ResidentProfileGuard.java` | "Complete your profile first" check before forms open |
| `src/main/resources/images/logo.png` | Logo image |
| `database/migrations/002_registration_and_resident_ids.sql` | Upgrade for an existing database (keeps data) |
| `database/clean_start.sql` | Empty system with only the Admin account |
| `src/test/java/com/barangayconnect/service/RegistrationAndResidentIdTest.java` | 16 integration tests |
| `docs/ENHANCEMENTS.md` | This file |

**Modified**
| File | Change |
|------|--------|
| `ui/auth/LoginFrame.java` | Redesigned; Admin/Resident choice; role-checked login; opens on Resident Login after registration |
| `ui/auth/RegistrationFrame.java` | Username + password only; branding panel; returns to Resident Login |
| `ui/components/Theme.java` | Brand colours and `font(style, size)` helper |
| `service/AuthenticationService.java` | `login(username, password, role)`, `registerAccount(...)` (old methods kept) |
| `service/ResidentService.java` | `createAccountOnly`, profile-completion checks, null-safe name sorting, 3-digit code search |
| `dao/ResidentDAO.java` | Resident ID from `id_sequences`, `profile_completed` column, capacity exception |
| `model/Resident.java` | `profileCompleted`, "(Profile incomplete)" name for residents without a name yet |
| `service/ComplaintService.java`, `service/ServiceRequestService.java` | Refuse submissions for incomplete profiles |
| `dao/ComplaintDAO.java`, `dao/ServiceRequestDAO.java` | Null-safe resident name in lists |
| `service/ReportService.java`, `ui/admin/ResidentManagementPanel.java` | Blank age when no birth date; new ID format in search |
| `ui/resident/ResidentHomePanel.java`, `ResidentProfilePanel.java`, `MyComplaintsPanel.java`, `MyRequestsPanel.java` | Work with incomplete profiles |
| `ui/components/ResidentLookupPanel.java`, `ui/admin/DsaDemoPanel.java`, `datastructures/hashmap/CustomHashTable.java` | `RES-042` examples |
| `database/SampleDataGenerator.java`, `database/sample_data.sql` | 3-digit IDs; sets the ID counter to 601 |
| `database/schema.sql` | `id_sequences` table; optional personal fields; `profile_completed` |
| Tests: `DaoIntegrationTest`, `AuthenticationServiceTest`, `ResidentServiceTest` | Expect the 3-digit format |
| Docs: `README.md`, `database/README.md`, `DATABASE_DESIGN.md`, `SYSTEM_ARCHITECTURE.md`, `USER_MANUAL.md`, `TESTING.md`, screenshots `01_login.png`, `01b_login_form.png`, `02_registration.png` | Updated |

No class, package, table or dependency was removed or renamed. `pom.xml` is unchanged.

### Database changes
| Object | Change |
|--------|--------|
| `id_sequences` | **New table** (name, next_value, max_value); row `RESIDENT` with capacity 700 |
| `residents.first_name, last_name, birth_date, gender, address` | Now `NULL`-able (filled in when the profile is completed) |
| `residents.profile_completed` | **New column**, BOOLEAN, default TRUE (existing residents count as complete) |
| `residents.resident_code` | Values shortened `RES-00042` → `RES-042` (migration only) |
| `audit_logs.entity_ref` | Resident references shortened the same way (migration only) |

**How to apply:** existing database → back up, then run
`database/migrations/002_registration_and_resident_ids.sql` (see `database/README.md`).
New installation → `schema.sql` then `clean_start.sql` (empty) or `sample_data.sql` (demo).

### Test results
109 automated tests, 0 failures (93 existing + 16 new), against MySQL 8.0.46. Migration tested
on the original schema and data (run twice), fresh installs tested, and the real screens
clicked through end to end. Details: `docs/testing/TESTING.md`.

### Known issues / still open
- Residents cannot complete their own profile until Phase 3 (My Profile). Until then the Admin can
  complete it under *Residents > Edit*.
- The Maven build itself (`mvn clean test` with the official MySQL Connector/J 9.1.0) must be run on
  your computer: the development sandbox could not reach Maven Central, so the same sources and tests
  were compiled and run with the JDK and Ubuntu-packaged libraries instead.
- Fonts: screenshots were rendered on Linux with a different font; on Windows the app uses Segoe UI, so text
  widths differ slightly.
