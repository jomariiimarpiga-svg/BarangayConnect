# Version 4 – System-wide UI/UX Redesign (implementation report)

Date: 2026-12-03. Starting point: the version 3 project as uploaded (identical to the delivered v3
except `barangayconnect.properties.example`, which contained a real password; the delivered example
is back to `change-me`).

**What changed:** the whole interface of both portals was modernized through a shared design system.
**What did not change:** business logic, services, DAOs, database structure, statuses, workflows,
role checks (`AccessGuard`), validation and every existing feature. No dependency was added
(`pom.xml` is unchanged). No database migration is needed.

---

## 1. Project audit (summary)

| Item | Found |
|------|-------|
| Language / build | Java 21 (also built by you with NetBeans' JDK 25), Maven, single module |
| UI framework | Swing on the Metal look and feel, custom-painted components |
| Database | MySQL 8 through JDBC (`ConnectionProvider`), prepared statements in DAOs, automatic schema upgrade (`SchemaMigrator`) |
| Architecture | UI panels → services (business rules, `AccessGuard` role checks) → DAOs → MySQL; wired in `AppContext` |
| Authentication | BCrypt passwords, `AuthenticationService`, Admin / Resident roles |
| Entry points | `Main` → schema upgrade → `LoginFrame` → `AdminDashboardFrame` or `ResidentDashboardFrame` |
| Shared UI | `Theme`, `UiFactory`, `Icons`, `DashboardShell`, `ListPage`, `PagedTablePanel`, `FormDialog`, `RecordDetailsDialog`, `RecordViewer` |
| Screens | 17 Admin pages, 13 Resident pages, Login, Create Your Account, about 12 dialogs |

**Problems found before the redesign** (all fixed, see section 6): status labels without colors for
most version 3 statuses; `JOptionPane` used directly in 7 places; dates typed only; no loading
indicator or toast; default Metal combo boxes, tabs, scroll bars and check boxes; toolbars that hid
buttons at the window edge when wrapped; an empty "Account Information" card; a database call on
the UI thread; record IDs shown as "2" or "3" in notifications; MySQL automatic times 8 hours off.

---

## 2. Design system

All tokens are in `ui/components/Theme.java`; screens never hard-code a color or size.

| Token group | Values |
|-------------|--------|
| Brand | Navy `#193B63`, Blue `#2879B9`, Background `#F4F6FA`, Surface `#FFFFFF` |
| Semantic | Success `#269568`, Warning `#D99A27`, Danger `#CE4E52`, Info = Blue, Teal `#0F8B8D` (ready), Violet `#6A55C2` (in progress) |
| Neutral | Gray 25–900 scale (text `#1D2939`, secondary `#667085`, border `#E4E7EC`) |
| Portal accents | Admin = blue (dark navy sidebar), Resident = green (light sidebar) – the two colors of the Login Page |
| Typography | Segoe UI on Windows (Inter / Noto / DejaVu elsewhere): display 24, title 20, heading 15, subheading 14, body 13, small 12, caption 11 bold spaced; buttons 13 bold; statistics 26 bold |
| Spacing | 4-point scale: 4, 8, 12, 16, 24, 32; card padding 18; page margin 24 |
| Shape | Radius 6 (inputs), 10 (tables, buttons), 14 (cards); soft 3-px card shadow |
| Sizes | Control height 36 (small 30), table row 38, header 64, sidebar 288 / collapsed 72, icons 16 / 20 / 24 |
| Icons | One outline icon set drawn with Java2D (1.8-px round stroke, 24-px grid): 52 icons, no emoji, no image files |

`Theme.install()` also restyles Swing's own components through look-and-feel delegates in
`ui/components/laf/`: thin rounded scroll bars, rounded combo boxes with a chevron, underline tabs
with hover, check boxes and radio buttons, dark tooltips, menus, progress bars and a focus ring on
every input.

## 3. Reusable components (new or rebuilt)

| Component | Purpose |
|-----------|---------|
| `Card` | Rounded white surface with shadow, optional accent line, hover state |
| `UiFactory.button` | Primary, Secondary, Outline, Ghost, Success, Danger; hover, pressed, focus ring, disabled; automatic icons ("+ New" → plus icon, Search, Print, Export, Edit, Delete, View ...) |
| `UiFactory.iconButton`, `linkButton` | Icon-only buttons with tooltips; hyperlink buttons with hover underline |
| `HintTextField`, `searchField`, `passwordField`, `textArea`, `comboBox` | Inputs with hint text, leading icon, rounded border, focus ring and error state (`RoundedFieldBorder.setError`) |
| `DateField` | Date picker: type YYYY-MM-DD or pick from a month calendar (Alt+Down or the calendar icon) |
| `UiFactory.badge`, table badges | Status and priority pills with a dot, one semantic color for every status of every module |
| `PagedTablePanel` | Data table: header band, row hover, badges, tooltips for long text, empty state with icon, delayed loading spinner, "Showing 1-50 of 800" pagination |
| `ListPage` | Standard module page: search and filters (wrap on narrow windows), page commands top-right, row actions below, banner or highlighted header, **card view** (`cards(...)`) |
| `RecordList` | Compact dashboard list with icon or timeline dots, badge, click to open, empty state |
| `Charts.Donut`, `Charts.Bars` | Status charts drawn from real counts (empty data shows an empty ring, never invented values) |
| `Alert`, `WrappingLabel` | Tinted information / warning banners; text that wraps to the available width |
| `Avatar` | Round profile photo or initials |
| `Dialogs` | Information, success, warning, error, confirmation (danger style for destructive actions), input and choice dialogs; Enter = main button, Esc = cancel. Replaces every `JOptionPane` |
| `Toast` | Fading success / information messages at the bottom right |
| `WrapLayout` | Toolbars wrap instead of hiding buttons; a caption stays with its field |
| `UiFactory.dialogHeader`, `iconFor` | Icon, title and subtitle at the top of form and detail dialogs |

## 4. Admin portal

| Area | Redesign |
|------|----------|
| Sidebar | Dark navy, logo and "Admin Portal · San Isidro", five groups, hover and active states with accent bar, unread badge on Notifications, scrolls, **collapses to icons** (menu button, animated), user card, Logout, version |
| Header | Collapse button, breadcrumb (portal / group), page title, today's date, bell with count and **notification dropdown** (latest 6, mark all read, view all), account chip with avatar and **account menu** (Account Settings, Notifications, Log out) |
| Overview | Attention chips (each opens its page), 5 headline cards, complaints donut and service-request bars (real counts by status), "At a glance" with the other 8 figures, recent complaints / requests / appointments / emergencies, activity timeline, quick actions. All 13 version-3 figures are still shown |
| Residents, Resident Accounts, Profile Records, Complaints, Service Requests (with catalogue, intake queue), Appointments, Emergencies, Announcements, Events, Lost and Found, Feedback, Notifications (inbox cards + sent), Reports, Audit Trail, Account Settings, DSA Demonstration | New tables, badges, filters with date pickers, wrapped toolbars, commands top-right, modern dialogs, success toasts, confirmation dialogs (danger style for delete / reject / deactivate) |
| Reports and Analytics | Report options card (type, status, date range with pickers), Generate / Print / Export CSV, empty state before the first report. Existing report types, printing and CSV are unchanged |

## 5. Resident portal

| Area | Redesign |
|------|----------|
| Sidebar | Light sidebar with green accent, three groups, unread badge, collapsible, user card with photo |
| Header | Same as Admin, account menu with My Profile |
| Dashboard | Welcome banner: photo, greeting, name, Resident ID, purok and contact chips, **profile completion bar** (counted from the 9 required fields, e-mail and photo); 4 quick-action tiles (each opens its real page); 5 counters; latest announcements, upcoming events, **activity timeline** |
| File a Complaint, Request Service, Appointments, Lost and Found, Feedback, My Transactions | Modern tables with badges, filters, forms with icon header, required markers, date picker, file picker, confirmation and success dialogs with reference numbers |
| Emergency Report | Red action card "Need urgent help?" with the hotline notice and one large button that opens the report form directly (no extra step) |
| Announcements | **Card feed**: category and "Important" chips, date, title, first lines, "Read more" |
| Events & Activities | **Card feed**: calendar date tile, time and place, status badge (Upcoming, Today, Past, Cancelled) |
| Notifications | **Card feed**: module icon, unread highlight and badge, readable record reference, relative time; click marks read and opens the record |
| My Profile | Profile header (photo, name, chips, completion, change picture), underline section tabs, alert when incomplete, two-column form, account information grid, management tiles |
| Account Settings | Account information grid, password form (labels above fields), notification preference |

Login and Create Your Account keep the Phase 1 design; they now use the shared inputs, check boxes
and the success dialog.

## 6. Bugs found and fixed

| Bug | Fix |
|-----|-----|
| MySQL's automatic times (`updated_at`, `created_at` defaults) were in the MySQL server's zone (UTC in the test environment) while the application writes Philippine time, so "Last update" could be 8 hours earlier than the publication time | `ConnectionProvider` sets each session's `time_zone` to the application's zone. No data is converted; any MySQL user may do this |
| Account Settings: the "Account Information" card was empty (its height was fixed while it was still empty) | Height follows the content |
| Account Settings read the Resident ID from the database on the UI thread | Loaded in the background |
| Notifications showed internal ids ("2", "3") for announcements and events | Only readable codes (CMP-000801) are shown |
| Most version 3 statuses (Approved, Acknowledged, Published, Ready for Release ...) had no color | Every status of every module has a semantic color; a test checks all enums |
| Toolbars could push buttons (Print, Export CSV) off the window | Wrapping toolbars; automatic check in the GUI sweep |
| Assign handler, set priority, cancel event, publish/unpublish gave no feedback | Success toasts |

## 7. Files

**New (16):** `ui/components/Alert, Avatar, Card, Charts, DateField, Dialogs, RecordList,
RoundedFieldBorder, Toast, WrapLayout, WrappingLabel`, `ui/components/laf/ModernComboBoxUI,
ModernScrollBarUI, ModernTabbedPaneUI, ToggleIcon`, test `ui/DesignSystemTest`.

**Modified (40):** `database/ConnectionProvider`; `ui/components/Theme, UiFactory, Icons, DashboardShell,
ListPage, PagedTablePanel, AttachmentListPanel`; `ui/admin/AdminHomePanel, AdminActions,
AdminNotificationsPanel, AnnouncementManagementPanel, AppointmentManagementPanel,
ComplaintManagementPanel, EmergencyManagementPanel, EventManagementPanel, ReportsPanel,
ResidentAccountsPanel, ResidentManagementPanel, ServiceRequestPanel`; `ui/resident/ResidentHomePanel,
AnnouncementsPanel, EventsPanel, EmergencyReportPanel, ResidentProfilePanel, ResidentAppointmentsPanel,
FeedbackPanel, LostFoundPanel`; `ui/shared/NotificationsPanel, AccountSettingsPanel`;
`ui/dialogs/FormDialog, RecordDetailsDialog, ResidentFormDialog, StatusUpdateDialog,
ComplaintFormDialog, ServiceRequestFormDialog, ChangePasswordDialog`; `ui/auth/LoginFrame,
RegistrationFrame`; `barangayconnect.properties.example` (password placeholder restored); documentation.

**Removed:** nothing. `ChangePasswordDialog` has had no caller since version 3 (password changes are in
Account Settings); it is kept and restyled.

**Database:** no change, no migration. **Dependencies:** none added or changed.

## 8. Test results

| Test | Result |
|------|--------|
| Automated tests (JUnit 5, MySQL 8.0, Linux) | **133 / 133 passed** (127 existing + 6 new design-system tests) |
| Your Windows 11 build (from the `target` folder you sent, NetBeans JDK 25) | Version 3 compiled; 41 unit tests passed; 86 database tests were **skipped** because `barangay_app` had no rights on `barangayconnect_test` (see SETUP_WINDOWS.md, step 3) |
| Startup upgrade of the original version 1 database | Passed (v1 → v3, data kept) |
| GUI sweep through the real `Main` startup, both roles, **1320 × 820 and 1180 × 700 (minimum)** | All 13 Resident and 17 Admin pages open, no error dialog, no button or field cut off at the window edge (automatic check) |
| GUI end-to-end flow on the real screens | Create Account → RES-601 → profile → confidential "Others" complaint with confirmation → CMP-000801 → Admin sees it masked → Under Review (toast) → database updated → resident notification cards (2 unread) → My Transactions → same after restart: **passed** |
| Interactive parts (screenshots checked) | Collapsed sidebar, notification dropdown, account menu, toast, details dialog, danger confirmation, date picker, announcement / event / notification cards |
| Time zone fix | MySQL `NOW()` in the application's session equals Java's local time |

**Not tested here:** Windows 10/11 rendering with Segoe UI and the official MySQL Connector/J 9.1.0
(this environment used Inter and the MariaDB driver), screen readers, high-DPI scaling above 100 %.

## 9. Remaining limitations

- Swing has no true responsive layout: the minimum window size is 1180 × 700; below that, Windows
  keeps the window from shrinking. Long names in narrow columns end with "..." and show in full as a
  tooltip.
- Time fields are typed (HH:mm); only dates have a picker.
- Charts show status distributions that exist in the data; trends over time are not charted (the
  database has no history table of daily counts, and inventing one was out of scope).
- Animations are limited to the sidebar collapse, toasts and the loading spinner.
- Tables are sorted by the services (Merge Sort); clicking a column header does not sort.

## 10. Completion checklist

Status legend: **Done** = redesigned and its functions verified; checked by the automated tests
(services) and on the real screens on Linux. Windows rendering is "Not verified" for every item.

| Screen / module | Redesign | Functions kept | GUI check (Linux) | Windows |
|-----------------|----------|----------------|-------------------|---------|
| Login, Create Your Account | Done | Done | Done (flow) | Not verified |
| Sidebar (both), collapse, header, notification dropdown, account menu | Done | Done | Done | Not verified |
| Admin Overview | Done | Done | Done | Not verified |
| Residents, Resident Accounts, Profile Records | Done | Done | Done | Not verified |
| Complaint Management (+ priority queue, assign, confidential) | Done | Done | Done (flow) | Not verified |
| Service Request Management (+ catalogue, intake queue) | Done | Done | Done | Not verified |
| Appointment Management, Emergency Reports | Done | Done | Done | Not verified |
| Announcements, Events, Lost and Found, Feedback (Admin) | Done | Done | Done | Not verified |
| Notifications (Admin inbox + sent, broadcast) | Done | Done | Done | Not verified |
| Reports and Analytics, Audit Trail | Done | Done | Done | Not verified |
| Account Settings (both) | Done | Done | Done | Not verified |
| Resident Dashboard | Done | Done | Done (flow) | Not verified |
| File a Complaint, Request Service, Appointments, Emergency Report | Done | Done | Done (flow) | Not verified |
| Announcements, Events (card feeds) | Done | Done | Done | Not verified |
| Lost and Found, Feedback, My Activities (formerly My Transactions) | Done | Done | Done (flow) | Not verified |
| Notifications (card feed), My Profile | Done | Done | Done (flow) | Not verified |
| All form, detail, status and message dialogs | Done | Done | Done (flow) | Not verified |


---

## 11. Version 5 – Dashboard and navigation redesign (2026-12-04)

Scope: Admin and Resident dashboards, sidebar navigation, account menu, My Activities. No change to
services, DAOs, models, database structure, migrations, `pom.xml` or dependencies.

### 11.1 Shared sidebar (`DashboardShell`)
- Pages are either **top-level entries** under a plain heading (`addSection` + `addPage`) or
  **submenu items of a collapsible group** (`addGroup` + `addPage`). Group headings have an icon, the
  title and a chevron that turns from right to down while the group opens (180 ms eased height
  animation; the items keep their full layout and are clipped, so nothing is squeezed).
- `setAccordionMode(AccordionMode.INDEPENDENT)` (Admin): every group keeps its own state, several
  can be open. `AccordionMode.SINGLE_EXPAND` (Resident): opening a group closes the open one; a second
  click closes the group. The modes live in one shared implementation, so each portal only
  configures its own groups.
- Active page handling stays central in `showPage`: the active item gets a subtle background and a
  thin 3 px accent bar, its group heading takes the active color, and the **parent group opens
  automatically** (in single-expand mode this closes the other group).
- `addAccountMenuPage` registers a page without a sidebar button (same lazy creation, refresh and
  navigation); the account menu in the header lists it. Used for **Account Settings** in both portals –
  the existing `AccountSettingsPanel`, handler and database operations are reused, not duplicated.
- **Icon-only mode** (menu button): headings and labels hide, top-level entries and group icons stay.
  Clicking a group icon opens a **flyout menu** with the group's pages (active page in bold), so every
  page stays reachable; the group of the active page is highlighted. Tooltips name every icon.
- **Unread indicator**: the Notifications item keeps its red count; when its group is closed the count
  moves to the group heading, and in icon-only mode a red dot marks the group icon. Counts come from
  `NotificationService.countUnread` and refresh after reading notifications, every minute and on every
  page change.
- New Lucide-style icons in `Icons` (Java2D, same 24 × 24 grid and stroke): `FOLDER_OPEN`, `ACTIVITY`,
  `CALENDAR_CHECK`, `USER_ROUND`, `BRIEFCASE`, `SLIDERS`, `ID_CARD`, `MESSAGE_SQUARE`.
- Animation timers are stopped when the window closes.

### 11.2 Admin portal
| Sidebar | Pages |
|---------|-------|
| MAIN DASHBOARD | Overview |
| Resident Management | Residents, Resident Accounts, Resident Profile Records |
| Service Management | Complaint Management, Service Request Management, Appointment Management, Emergency Reports |
| Community Management | Announcements, Events & Activities, Lost and Found, Feedback & Suggestions |
| System Management | Notifications, Reports and Analytics, Audit Trail |

Account Settings → account menu. **DSA Demonstration removed**: the sidebar entry and route are gone and
the UI-only class `DsaDemoPanel` was deleted after checking that nothing else referenced it. The data
structures and algorithms (`CustomHashTable`, `CircularQueue`, `BinaryHeapPriorityQueue`, `MergeSort`,
`BinarySearch`), their uses in the services and screens, and their unit tests are unchanged.

**Overview (`AdminHomePanel`)**, all figures from `DashboardService` and the module services:
- *Needs attention* banner: tone icon (green / amber / red), item count, and wrapping chips with module
  icons (active emergencies, urgent complaints, complaints waiting for review, intake queue, appointments
  to approve, feedback to review, incomplete profiles); each opens its module.
- Sections with overline titles: **Summary** (5 KPI cards: caption, icon chip, 30 pt figure, note),
  **Analytics** (complaints donut, request status bars, each with a total line; At a Glance list with
  separators), **Recent Records** (four lists with module icons, reference numbers, status badges,
  *View all*), **Activity and Actions** (audit timeline with readable labels such as "Signed in",
  "Emergency report created" and colored dots; six equal-size Quick Action buttons).
- New `ResponsiveGridLayout`: equal columns with a minimum width; cards move to the next row instead
  of being squeezed; no horizontal scrolling. Five KPI cards stay on one row at the minimum window size.

### 11.3 Resident portal
| Sidebar | Pages |
|---------|-------|
| MAIN MENU | Dashboard |
| Resident Services | File a Complaint, Request Service, Appointments, Emergency Report |
| Community | Announcements, Events & Activities, Lost and Found, Feedback & Suggestions |
| My Account | My Activities, Notifications, My Profile |

- Single-expand accordion; Account Settings → account menu.
- **My Transactions → My Activities**: sidebar label, page title, empty message, breadcrumb and help
  text. `TransactionsPanel`, `TransactionService` and the `Transaction` model are reused unchanged
  (they already cover complaints, service requests, appointments, emergency reports, lost and found
  and feedback, each listed once, own records only); an info banner explains the page. The constant
  `ResidentDashboardFrame.TRANSACTIONS` is kept as a deprecated alias of `ACTIVITIES`.
- **Emergency shortcut** on the Dashboard (red bar with the hotline notice): *Report an Emergency*
  opens the existing emergency form directly (`ResidentDashboardFrame.openEmergencyReport` →
  `EmergencyReportPanel.startReport`, same profile check, validation, confirmation and submission).
- Dashboard rows use `ResponsiveGridLayout` as well.

### 11.4 Verification (version 5)
See [testing/TESTING.md](testing/TESTING.md#version-5--dashboard-and-navigation-redesign). Summary:
140 tests, 0 failures, 0 skipped (MySQL 8.0 + Xvfb display), including the new GUI test
`ui.DashboardNavigationTest`; screenshots at 1180 × 700, 1320 × 820, 1600 × 1000. Windows rendering was
not checked in this environment.
