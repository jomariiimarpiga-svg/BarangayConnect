# BarangayConnect – Implementation Report, Version 6
## Dual-theme design system, official palette and Appearance setting (2026-12-05)

This report covers the sixth enhancement of the existing BarangayConnect application (Java 21,
Swing, Maven, MySQL 8, NetBeans). Nothing was rebuilt from scratch: every module, route, workflow,
database table and test of version 5 is kept, and the existing tests still pass.

---

## 1. Audit summary

| Area | Finding |
|---|---|
| Stack | Java 21 Swing desktop application, Maven (`pom.xml` unchanged), MySQL Connector/J 9.1, jBCrypt, JUnit 5. Entry point `com.barangayconnect.Main`. No web front end, so "CSS variables" means the central `Theme` class. |
| Architecture | `ui` (Swing screens and shared components) → `service` (business rules, `AccessGuard` role checks, audit) → `dao` (prepared statements) → MySQL. `AppContext` wires the services. `SchemaMigrator` upgrades the database at startup. |
| Modules found | Login, Create Your Account; **Admin**: Overview, Residents, Resident Accounts, Resident Profile Records, Complaint Management (+ priority queue), Service Request Management (+ FIFO intake queue, service catalogue), Appointment Management (+ schedules), Emergency Reports, Announcements, Events & Activities, Lost and Found, Feedback & Suggestions, Notifications (+ broadcast), Reports and Analytics, Audit Trail, Account Settings; **Resident**: Dashboard, File a Complaint, Request Service, Appointments, Emergency Report, Announcements, Events & Activities, Lost and Found, Feedback & Suggestions, My Activities, Notifications, My Profile, Account Settings. Shared: dialogs, toasts, date picker, attachment picker, record viewer. |
| Database | 20+ InnoDB tables with foreign keys; `schema_version` tracking (version 3 at start). |
| Existing design | A mature, token-based design system (`Theme`), but **only one (light) palette**, colors stored as fixed `static final` RGB values, brand colors that differed from the official palette (`#2879B9` blue, bright greens on the Login Page, light Resident sidebar), and about 80 hard-coded `Color.WHITE` / `new Color(...)` values in screens. No Dark Mode, no System default, no saved preference. |
| Baseline | 140 existing tests: 140 passed before any change. |

---

## 2. What was implemented

### 2.1 Live dual-theme token engine (`ui/components/Theme.java`)
- Every color constant is now a **theme token**: a `Color` whose value comes from the active palette
  each time it is painted. All existing screens keep using the same names (`Theme.SURFACE`,
  `Theme.TEXT`, …), so switching the palette and repainting re-colors **every open window
  instantly** – no screen is rebuilt, no logout, no restart.
- `tint`, `mix`, `alpha` and the new `ink` (readable text on a tinted background) return **live
  derived colors** that follow the theme as well. New `shadow(alpha)` is stronger in Dark Mode.
- `install()` registers the tokens as Swing UI defaults and installs a token-based Metal theme, so
  even standard components (file chooser, message boxes, menus, tooltips, check boxes, spinners)
  follow Dark Mode.
- New tokens: `SIDEBAR`, `SIDEBAR_TEXT`, `SIDEBAR_MUTED`, `SIDEBAR_HIGHLIGHT`, `SIDEBAR_TEAL`,
  `HEADER`, `HEADING`, `ON_PRIMARY`, `TOOLTIP_*`, `DISABLED_*`, `DANGER_FILL`, `SUCCESS_FILL`,
  `TEAL_FILL`, `HERO_START/END`, `ACCENT`.

### 2.2 Official palette

| Token | Light | Dark |
|---|---|---|
| Navy Blue (brand) | `#173B63` | `#173B63` |
| Teal Green (accent) | `#287D70` | `#45B5A0` |
| Royal Blue (primary actions) | `#2563EB` | `#3B82F6` |
| Background | `#F4F6F9` | `#0F172A` |
| Sidebar | `#173B63` | `#111C30` |
| Cards / surfaces | `#FFFFFF` | `#1E293B` |
| Main text | `#1E293B` | `#F1F5F9` |
| Secondary text | `#64748B` | `#94A3B8` |
| Borders | `#E2E8F0` | `#334155` |
| Success / Pending / Rejected / Info | `#16A36A` `#D99028` `#DC4C4C` `#3B82F6` | `#34C38F` `#EDA845` `#F26B6B` `#60A5FA` |

The neutral (slate) scale is re-mapped by role in Dark Mode (subtle fills stay subtle, strong text
stays strong), so it is not a simple inversion. Solid danger, success and teal buttons use slightly
deeper fills (`DANGER_FILL #C93C3C`, `SUCCESS_FILL #13875A`, `TEAL_FILL`) so white button text
reaches 4.5:1 contrast; the status colors themselves are used for dots, icons and badge text.

### 2.3 Appearance setting (Light, Dark, System default)
- **Model / database**: `ThemePreference` enum; column `users.theme_preference`
  (`SYSTEM` default) added by migration **V004**; `UserDAO.updateThemePreference`;
  `AuthenticationService.setThemePreference` (logged-in user only, own account only).
- **ThemeManager** resolves the setting and applies it to all windows; **SystemThemeDetector** reads
  the OS setting (Windows registry `AppsUseLightTheme`, macOS `AppleInterfaceStyle`, GNOME
  `color-scheme`, each with a 2-second limit, Light if unknown). While System default is active the
  OS setting is re-checked every 5 seconds, so the app follows a change without restart.
- **Per account**: the account's setting is applied when its dashboard opens; logging out returns
  the Login Page to the device setting. Admin and Resident accounts never share a value.
- **UI**: an *Appearance* card in Account Settings (both portals) with three accessible tiles (icon,
  name, description, radio indicator, keyboard focus ring), and a moon/sun **toggle in the header**
  for one-click switching. Both save in the background; the tiles stay in sync with the toggle.

### 2.4 Screen-wide coverage
- All 80 hard-coded colors in screens were replaced by tokens (white surfaces → `SURFACE`, shadows
  → `shadow()`, darkened text → `ink()`, HTML label colors computed from tokens).
- **Sidebars**: both portals now use the official Navy Blue sidebar (deep navy in Dark Mode);
  the portal is identified by its accent – Royal Blue (Admin) or Teal Green (Resident).
- **Login / Create Your Account**: waves and accent bars recolored to Royal Blue + Teal Green; the
  brand panel deepens in Dark Mode; the form side follows the theme.
- **Resident welcome banner**: Navy-to-Teal brand gradient.
- Combo boxes, check boxes, radio buttons, tables, table headers, pagination, badges, cards,
  dialogs, confirmation dialogs, toasts, notification dropdown, account menu, flyouts, tooltips,
  date picker, attachment tiles, empty states and the file chooser were verified in both themes.

### 2.5 Other UI/UX fixes found during the audit
- **Status badges** (5.22): badge text now reaches ≥ 4.5:1 contrast on its tint in both themes
  (`UiFactory.badgeText`, verified for every complaint, request and priority value); previously
  amber "Pending" text was about 3:1.
- **Tables** (5.19): Complaint Management columns re-balanced so "Under Review", "In Progress" and
  "Urgent" badges and the "Confidential" header are no longer cut off.
- **Labels** (5.4, 5.8): crude "complaint(s)" wording replaced by correct singular/plural
  everywhere on screen (`UiFactory.plural`: "1 complaint", "3 complaints"); status labels use proper
  title case ("Ready for Release" instead of "Ready For Release").

---

## 3. Review of the 24 UI/UX categories

Versions 4 and 5 had already implemented most of the design system (layout grid, typography,
icons, buttons, cards, tables, pagination, forms, validation, toasts, empty/loading/error states,
charts, accordion navigation). Each category was reviewed again against the running application in
both themes; the table states what was **changed in this version** and what was confirmed as
already in place.

| # | Category | Version 6 |
|---|---|---|
| 5.1 | Alignment | Confirmed (screenshots of every page in both themes). |
| 5.2 | Color palette and hierarchy | **Changed**: official palette, 60-30-10 (slate surfaces / navy navigation / blue-teal accents), Dark palette. |
| 5.3 | Typography | Confirmed: one family (Segoe UI on Windows), fixed type scale in `Theme`. |
| 5.4 | Labels and content | **Changed**: plural wording, status title case. |
| 5.5 | Iconography | **Changed**: sun, moon, monitor icons added to the shared line-icon set; icons are drawn with tokens so they stay visible in both themes. |
| 5.6 | Dividers and borders | **Changed**: border tokens per theme (`#E2E8F0` / `#334155`). |
| 5.7 | Spacing | Confirmed (4-point scale). |
| 5.8 | Capitalization | **Changed**: "Ready for Release"; overlines and table headers keep upper case by design. |
| 5.9 | Scrolling | Confirmed: one scroll area per page, sidebar scrolls separately. |
| 5.10 | Smart defaults | **Changed**: new accounts default to System default; existing defaults kept; no approval decision is preselected. |
| 5.11 | Element placement | **Changed**: theme toggle placed with the other header actions. |
| 5.12 | Grids and layouts | Confirmed at 1180×700 (minimum) to 1440×900 in both themes. |
| 5.13 | Analytics | Reviewed: charts and counters use real data only and are themed; no new analytics added. |
| 5.14 | Navigation | Reviewed: unchanged structure (verified by `DashboardNavigationTest`). |
| 5.15 | Component consistency | **Changed**: all components read the same tokens; solid button fills standardized. |
| 5.16 | Responsive | Desktop application: verified window sizes from the 1180×700 minimum upward. Phone/tablet layouts are **not applicable** to a Swing desktop program. |
| 5.17 | Microinteractions | **Changed**: hover/focus states on the new toggle and tiles; theme change is instant. |
| 5.18 | Forms | Confirmed: validation and duplicate-submit protection (`runAsync` disables the button) unchanged. |
| 5.19 | Tables | **Changed**: complaint table column widths; badge contrast. |
| 5.20 | Notifications | **Changed**: count wording; themed dropdown and toasts. |
| 5.21 | Empty/loading/error states | Confirmed in both themes. |
| 5.22 | Accessibility | **Changed**: contrast verified by automated tests; accessible names on the toggle and tiles; keyboard focus ring on tiles. |
| 5.23 | Security | Reviewed: BCrypt, `AccessGuard` on every service, prepared statements unchanged; the new setter only changes the caller's own account. |
| 5.24 | Performance | Tokens are cheap lookups; derived colors cache their value per palette change; no new dependencies, no extra queries (the preference is read with the existing user query). |

---

## 4. Modified files

**New**
| File | Purpose |
|---|---|
| `model/ThemePreference.java` | SYSTEM / LIGHT / DARK with labels and safe reading of stored values. |
| `ui/components/ThemeManager.java` | Applies a setting to all windows, follows the OS while on System default, notifies listeners. |
| `ui/components/SystemThemeDetector.java` | Reads the OS light/dark setting (Windows, macOS, GNOME). |
| `ui/components/AppearanceSelector.java` | The Appearance tiles of Account Settings. |
| `resources/db/migration/V004__theme_preference.sql`, `database/migrations/004_theme_preference.sql` | Adds `users.theme_preference` (automatic and manual versions). |
| `test/.../ui/ThemeSystemTest.java`, `test/.../ui/ThemeSwitchingUiTest.java`, `test/.../service/ThemePreferencePersistenceTest.java` | 15 new tests. |
| `docs/IMPLEMENTATION_REPORT_V6.md` | This report. |

**Changed**
| File | Change |
|---|---|
| `ui/components/Theme.java` | Rewritten as a live two-palette token system; same public names kept. |
| `ui/components/DashboardShell.java` | Navy sidebar for both portals with portal accents, themed header, theme toggle, `saveThemePreference`, apply on login / reset on logout. |
| `ui/shared/AccountSettingsPanel.java` | Appearance section. |
| `Main.java` | System default before login. |
| `model/User.java`, `dao/UserDAO.java`, `service/AuthenticationService.java`, `database/SchemaMigrator.java` | Preference field, column, setter, migration V004 (`CURRENT_VERSION = 4`). |
| `model/WorkflowStatus.java` | Title case with lower-case joining words. |
| `ui/components/UiFactory.java` | Tokens for buttons/tables/dialogs, `badgeText`, `plural`. |
| `ui/components/Icons.java` | SUN, MOON, MONITOR. |
| `ui/components/{Card, Toast, Dialogs, Avatar, DateField, RecordList, AccentOutlineButton, AttachmentPicker, AttachmentListPanel, PagedTablePanel, ListPage}.java`, `laf/{ModernComboBoxUI, ToggleIcon}.java` | Hard-coded colors → tokens; plural wording. |
| `ui/auth/{LoginFrame, RegistrationFrame, BrandPanel}.java` | Official palette, themed form side, accessible button fills. |
| `ui/admin/*` (AdminHome, AdminNotifications, AppointmentManagement, ComplaintManagement, EmergencyManagement, LostFoundManagement, Reports, ResidentManagement, ResidentProfileRecords, ServiceRequest) | Tokens, plural wording, complaint table widths. |
| `ui/resident/*` (Announcements, Events, ResidentHome, ResidentProfile, Transactions), `ui/shared/NotificationsPanel.java`, `ui/dialogs/RecordDetailsDialog.java` | Tokens, brand gradient, plural wording, status label. |
| `database/schema.sql` | New installs get the column and version 4. |
| `README.md`, `database/README.md`, `docs/database/DATABASE_DESIGN.md`, `docs/testing/TESTING.md`, `docs/user-manual/USER_MANUAL.md`, `docs/ENHANCEMENTS.md` | Documentation. |
| `docs/user-manual/screenshots/*` | 45 screenshots retaken with the new palette; 6 new Dark Mode screenshots (60–65). |

**Removed**: none. `pom.xml` is unchanged (no new dependency).

---

## 5. Database and migration

- **Change**: one column, `users.theme_preference VARCHAR(10) NOT NULL DEFAULT 'SYSTEM'`.
  Needed because the setting must belong to the account (independent for Admin and Resident, kept
  across computers and sessions), which a per-computer file could not provide.
- **Automatic**: start the new version; `SchemaMigrator` applies V004 before the Login Page. Existing
  rows get `SYSTEM`; nothing is deleted. Safe to repeat (tested).
- **Manual (optional)**: back up, then
  `mysql -u root -p --force barangayconnect < database\migrations\004_theme_preference.sql`.
- **Backup**: `mysqldump -u root -p barangayconnect > barangayconnect_backup.sql` before upgrading.
- **Rollback** (loses only saved theme choices): `ALTER TABLE users DROP COLUMN theme_preference;
  DELETE FROM schema_version WHERE version = 4;` and run the previous version of the application.
- **Privileges**: like earlier migrations, the app user needs `ALTER` once (see `database/README.md`).

---

## 6. Setup and execution

1. Extract the ZIP; open the `BarangayConnect` folder in NetBeans (*File > Open Project*), JDK 21.
2. Database: existing installation → just start the app (it upgrades to version 4).
   New installation → `database/schema.sql`, then `sample_data.sql` or `clean_start.sql`
   (see `database/README.md`).
3. Copy `barangayconnect.properties.example` to `barangayconnect.properties` (or `.env.example` to
   `.env`) and enter your MySQL password. **The ZIP contains no real password**; the local
   `barangayconnect.properties` from the uploaded project was deliberately left out, and the
   password that was also written in `barangayconnect.properties.example` was replaced with
   `change-me`. Because that password was in a file meant to be shared, consider changing the
   MySQL password of `barangay_app`.
4. Build and run: NetBeans *Clean and Build* then *Run*, or `mvn clean package` then
   `java -jar target\BarangayConnect.jar` (or `scripts\build.bat`, `scripts\run.bat`).
5. Test the themes: log in as `admin` / `Admin@123` → click the moon in the header (Dark Mode) →
   account menu > Account Settings > Appearance → choose *System default* and change Windows
   *Settings > Personalization > Colors > Choose your app mode*; the app follows within 5 seconds.
   Log out and log in as `resident1` / `Resident@123`: the resident has its own setting.
6. Tests: `mvn clean test` (integration tests need the `barangayconnect_test` privileges from
   `database/README.md`; window tests need a display).

---

## 7. Testing report

Environment: Linux, OpenJDK 21.0.13, MariaDB 10.11 (MySQL-compatible) with the project's schema
and sample data, Xvfb virtual display.

**Passed – 155 of 155 automated tests** (140 existing + 15 new), 0 skipped, 0 failed. See
`docs/testing/TESTING.md` for what the new tests cover.

**Visual verification (screenshots inspected)**: Login, login form, Create Your Account, all 16 Admin
pages and all 13 Resident pages in Light and Dark Mode at 1440×900; all pages in Dark Mode at the
1180×700 minimum window size; account menu, notification dropdown, toast, confirmation dialog,
New Resident dialog, walk-in complaint dialog, complaint details, status update dialog, file chooser
and message box; switching from Dark to Light in an open window.

**Failed and fixed during testing**
| Problem found | Fix |
|---|---|
| Combo boxes stayed white in Dark Mode (unreadable "All") | `ModernComboBoxUI` uses `SURFACE`. |
| Check boxes and radio buttons white in Dark Mode | `ToggleIcon` uses `SURFACE` / `ON_PRIMARY`. |
| White text on bright Dark Mode red/teal buttons was hard to read | `DANGER_FILL`, `TEAL_FILL` (Resident login, Create Account, danger buttons, count badges). |
| White text on light-mode `#DC4C4C` / `#16A36A` buttons below 4.5:1 | Deeper solid fills `#C93C3C`, `#13875A` (status colors unchanged elsewhere). |
| Amber/teal badge text below 4.5:1 | `UiFactory.badgeText` with stronger ink, tested for every status. |
| Complaint table cut off badges and the Confidential header | Column widths re-balanced. |

**Not tested**
- Windows 10/11 and NetBeans were not available here: the Windows registry detection of System
  default and the look on Windows fonts were **not verified** (detection was verified on Linux with
  the test override; on failure the code falls back to Light).
- Real MySQL 8 server: tests ran on MariaDB 10.11; version 5 tests ran on MySQL 8.0 with the same
  SQL. V004 uses only standard `ALTER TABLE ... ADD COLUMN`.
- `mvn test` itself: Maven Central was blocked in this environment, so the code was compiled with
  `javac --release 21` against the exact dependency JARs of the project's original build and the
  tests were run with the JUnit 5 console launcher. `pom.xml` is unchanged, so `mvn clean test`
  should behave the same on a connected computer, but that exact command was not run here.

**Not applicable**
- Phone and tablet layouts (Swing desktop application).

---

## 8. Known limitations

1. Four older user-manual screenshots still show the earlier palette: `23_resident_file_complaint`,
   `49_admin_collapsed_flyout`, `51_resident_collapsed_flyout`, `52_admin_overview_full` (the
   screens themselves are themed and were checked; only the pictures are older).
2. The Login Page follows the device setting, not the last user's setting, because no account is
   known before login (by design).
3. Dark Mode primary buttons use the specified `#3B82F6`, which gives white text 3.7:1 – enough for
   the bold button labels (3:1) but below 4.5:1 for small text. Change `PRIMARY` in `Theme.java` if a
   stricter rule is required.
4. If the database user may not `ALTER` tables, run `004_theme_preference.sql` once as root (the app
   shows the exact message, as for earlier migrations).
