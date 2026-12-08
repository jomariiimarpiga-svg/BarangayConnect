# BarangayConnect

**A Java-Based Barangay Service Request and Complaint Management System**

BarangayConnect is a Java Swing desktop application for a barangay office. It keeps
resident records, lets residents submit complaints and service requests, and helps the
barangay Admin prioritize, process, track and report on them. It is an individual
Data Structures and Algorithms project. Five custom DSA components are part of the
real workflows: a hash table, a circular queue, a binary-heap priority queue, Merge Sort and
Binary Search.

![Admin dashboard](docs/user-manual/screenshots/03_admin_dashboard.png)

## Features

**Design (version 6):** the official BarangayConnect palette – Navy Blue `#173B63`, Teal Green
`#287D70`, Royal Blue `#2563EB` on slate neutrals – in **Light Mode, Dark Mode and System default**.
Each account saves its own Appearance setting; the theme changes instantly from the header (moon/sun)
or Account Settings, without logging out. See
[docs/IMPLEMENTATION_REPORT_V6.md](docs/IMPLEMENTATION_REPORT_V6.md).

One design system for both portals – Royal Blue accents for the Admin portal, Teal Green for the
Resident portal, collapsible sidebar, notification dropdown and account menu,
dashboards with charts and timelines, status badges for every workflow, date picker, toasts and
modern dialogs. See [docs/UI_REDESIGN.md](docs/UI_REDESIGN.md).

Every Resident module has a matching Admin module; both sides use the same database, statuses and rules.

**Resident**
- Create Your Account (username and password), then complete **My Profile** (Purok 1–7, nationality,
  profile picture, age calculated) before using services
- Dashboard: Resident ID, counters, latest announcements, upcoming events, recent activity, quick actions
- **File a Complaint**: 15 categories ("Others" asks for the category), evidence files with preview,
  confidential handling, confirmation before submitting; status Pending → Under Review → In Progress → Resolved / Rejected
- **Request Service** from the barangay's service catalogue, with supporting documents
- **Appointments** (no double booking, slot capacity), **Emergency Report** (with hotline warning),
  **Announcements**, **Events & Activities**, **Lost and Found**, **Feedback & Suggestions**
- **My Activities** (formerly My Transactions): every submission in one list with search, filters, details and history
- **Notifications** with unread counter, **Account Settings** (from the account menu in the upper right)

**Admin**
- Overview: 13 statistics, needs-attention bar, recent records, upcoming appointments, quick actions
- Residents, Resident Accounts (activate/deactivate, set password), Resident Profile Records
- Complaint management: priority, **assign handler**, status workflow, confidential details (audited),
  **priority queue view** (binary heap) with "Handle Next"
- Service requests: **FIFO intake queue** (circular queue), 7-status workflow, service catalogue,
  Merge Sort ordering, **Binary Search** by request number
- Appointment schedules, emergency reports, announcements (draft/scheduled/publish/unpublish/archive),
  events, lost and found, feedback (internal notes), notification monitoring and broadcast
- Reports for every module (date range, status filter, print, CSV export)
- Audit trail with previous and new values; DSA demonstration screen

**Security:** BCrypt password hashing, role-based access control checked in the service layer,
residents can only read their own data, prepared statements everywhere, input validation,
no credentials in source code.

## Technology stack

| Component | Technology |
|-----------|-----------|
| Language | Java 21 (LTS) |
| GUI | Java Swing (custom theme, no external look-and-feel library) |
| Database | MySQL 8 via JDBC (MySQL Connector/J) |
| Password hashing | jBCrypt 0.4 |
| Build | Apache Maven |
| Tests | JUnit 5 |
| IDE | Apache NetBeans |
| Packaging | JPackage (JDK 21) |

## Requirements

- Windows 10 or 11
- **JDK 21** (for example Eclipse Temurin 21 or Oracle JDK 21)
- **Apache NetBeans** 21 or newer (includes Maven), or Maven 3.9+ on the PATH
- **MySQL Community Server 8.x**
- Internet access the first time you build (Maven downloads the dependencies)

## Installation and first run

1. **Extract** `BarangayConnect_Complete_Project.zip`.
2. **Set up the database:** follow [`database/README.md`](database/README.md)
   (run `schema.sql`, create the `barangay_app` user, load `sample_data.sql` or `clean_start.sql`).
   **Already have a database?** Back it up and skip this step: the application upgrades it at startup.
3. **Configure the connection:** copy `barangayconnect.properties.example` to
   `barangayconnect.properties` (same folder as `pom.xml`) and set `db.password`.
4. **Open in NetBeans:** *File > Open Project* > select the `BarangayConnect` folder
   (NetBeans recognizes it as a Maven project by its `pom.xml`).
5. **Build:** right-click the project > *Clean and Build*.
6. **Run:** click *Run Project* (F6). The main class is `com.barangayconnect.Main`.

The login screen shows a green "Connected to database" line when the settings are correct.

### Demo accounts (from the sample data)

| Role | Username | Password |
|------|----------|----------|
| Admin | `admin` | `Admin@123` |
| Resident | `resident1` to `resident40` | `Resident@123` |

You can also click **Create Your Account** on the Login Page to register a new resident account
with only a username and password. The new resident receives the next Resident ID (`RES-001` to
`RES-700`) and completes the personal profile after logging in.

To test with an **empty** system instead of the demo data, see `database/README.md`
("Clean start"). An **existing database** is upgraded automatically, without losing data, the first
time the new version starts (see "Upgrading" in `database/README.md`).
Changes made in each enhancement phase are listed in [`docs/ENHANCEMENTS.md`](docs/ENHANCEMENTS.md).

### Command line alternative

```bat
mvn clean package
java -jar target\BarangayConnect.jar
```

or use `scripts\build.bat` and `scripts\run.bat`.

## Configuration

Settings are read in this order (later ones win):

1. `src/main/resources/application.properties`: safe defaults only, no password
2. `barangayconnect.properties` in your user home folder
3. `barangayconnect.properties` in the folder the app is started from
4. Environment variables `BC_DB_HOST`, `BC_DB_PORT`, `BC_DB_NAME`, `BC_DB_USER`, `BC_DB_PASSWORD`
   (see `.env.example`; `scripts\run.bat` loads a `.env` file automatically)

`barangayconnect.properties` and `.env` are listed in `.gitignore`, so real passwords are never committed.

## Running the tests

```bat
mvn clean test
```

- **Unit tests** (DSA, security, validation) need no database.
- **Integration tests** (DAO and service tests) use a separate database named
  `barangayconnect_test`, which they create and reset automatically. They use the same
  connection settings as the app, so the database user needs privileges on
  `barangayconnect_test` (see `database/README.md`). **If MySQL is not reachable, these tests
  are skipped instead of failing.**

Results and details: [`docs/testing/TESTING.md`](docs/testing/TESTING.md).

## Packaging a Windows installer (JPackage)

```bat
scripts\package.bat              REM .exe installer (needs WiX Toolset 3.x)
scripts\package.bat app-image    REM ready-to-run folder, no WiX needed
```

The output goes to `dist\`. The installer includes its own Java runtime, so end users do not
need to install Java. **MySQL is not included:** each computer still needs access to a MySQL
server and a `barangayconnect.properties` file. For an installed app, the easiest place for it is
the user's home folder, for example `C:\Users\<name>\barangayconnect.properties`.

## Version control (Git and GitHub)

The project is ready to be put under Git. `.gitignore` already excludes build output and
local credential files.

```bat
cd BarangayConnect
git init
git add .
git commit -m "Initial commit: BarangayConnect 1.0.0"
git branch -M main
git remote add origin https://github.com/<your-username>/BarangayConnect.git
git push -u origin main
```

Before every push, check that `barangayconnect.properties` and `.env` do **not** appear in
`git status` (they must stay private).

## Troubleshooting

| Problem | Solution |
|---------|----------|
| Login screen shows "Cannot reach database" | Start the MySQL service (*Services* > MySQL80). Check `db.host`, `db.port`, user and password in `barangayconnect.properties`. |
| `Access denied for user` | The password in `barangayconnect.properties` does not match the MySQL user, or the user was not granted privileges (see `database/README.md`). |
| `Unknown database 'barangayconnect'` | Run `database/schema.sql`. |
| "Could not load the resident profile" (version 2) | The database had not been upgraded. Version 3 upgrades it at startup; if a dialog says the upgrade failed, follow the GRANT shown or run the files in `database/migrations` as root (see `database/README.md`). |
| "The database could not be upgraded ... command denied" | The MySQL user may not change tables. Run the GRANT shown in the dialog as root, or run the migrations manually. |
| Login always says "Invalid username or password" with the demo accounts | Load `database/sample_data.sql`. |
| Integration tests are "skipped" | MySQL was not reachable with your settings, or the user lacks privileges on `barangayconnect_test`. |
| NetBeans asks for a main class | Choose `com.barangayconnect.Main` (`nbactions.xml` normally sets this). |
| `jpackage` fails with a WiX error | Install WiX Toolset 3.x, or use `scripts\package.bat app-image`. |
| `invalid target release: 21` | NetBeans/Maven is using an older JDK. Set the project's JDK to 21 (*Tools > Java Platforms*, then project *Properties > Build > Compile*). |

## Project structure

```
BarangayConnect/
├── pom.xml                      Maven build (Java 21, dependencies, runnable JAR)
├── nbactions.xml                NetBeans Run/Debug settings
├── barangayconnect.properties.example / .env.example
├── database/                    schema.sql, sample_data.sql, setup and backup guide
├── docs/                        architecture, database, DSA analysis, testing, user manual, notes
├── scripts/                     build.bat, run.bat, package.bat, setup-database.bat
└── src/
    ├── main/java/com/barangayconnect/
    │   ├── Main.java            entry point
    │   ├── config/              settings loading and object wiring
    │   ├── database/            JDBC connection provider, automatic schema upgrade, sample data generator
    │   ├── model/               User, Resident, Complaint, ServiceRequest, AuditLog, enums
    │   ├── dao/                 JDBC data access (SQL lives only here)
    │   ├── service/             business rules, authorization, DSA integration
    │   ├── datastructures/      hashmap, queue, priorityqueue (custom DSA)
    │   ├── algorithms/          sorting (Merge Sort), searching (Binary Search)
    │   ├── security/            BCrypt hashing, role checks
    │   ├── validation/          input validation rules
    │   ├── audit/               audit trail service
    │   ├── reporting/           report data model and CSV export
    │   ├── exception/           Validation, Authorization, DataAccess exceptions
    │   └── ui/                  Swing screens: auth, admin, resident, shared, dialogs; design system in components/ (+ laf/)
    └── test/java/com/barangayconnect/
        ├── datastructures/  algorithms/  security/  dao/  service/  support/
```

## Documentation

| Document | Contents |
|----------|----------|
| [SYSTEM_ARCHITECTURE.md](docs/architecture/SYSTEM_ARCHITECTURE.md) | Layers, packages, class responsibility map, application flow |
| [DATABASE_DESIGN.md](docs/database/DATABASE_DESIGN.md) | Tables, keys, indexes, relationships, ERD |
| [DSA_ANALYSIS.md](docs/dsa-analysis/DSA_ANALYSIS.md) | The 3 data structures and 2 algorithms: design, complexity, real usage, measurements |
| [TESTING.md](docs/testing/TESTING.md) | Test scenarios, executed results, known limitations |
| [USER_MANUAL.md](docs/user-manual/USER_MANUAL.md) | Step-by-step guide for Admins and Residents, with screenshots |
| [SETUP_WINDOWS.md](docs/SETUP_WINDOWS.md) | Step-by-step setup on Windows with NetBeans and MySQL |
| [IMPLEMENTATION_REPORT_V6.md](docs/IMPLEMENTATION_REPORT_V6.md) | Version 6: dual-theme design system, official palette, Appearance setting, migration V004, test report |
| [UI_REDESIGN.md](docs/UI_REDESIGN.md) | Version 4 redesign: design system, components, tests, completion checklist |
| [ENHANCEMENTS.md](docs/ENHANCEMENTS.md) | What changed in each enhancement phase (latest first) |
| [DEVELOPMENT_NOTES.md](docs/DEVELOPMENT_NOTES.md) | Design decisions, conventions, how to modify the code |
| [diagrams/](docs/diagrams/) | Architecture and ER diagrams (Mermaid) |

## Scope note

This is an academic prototype using **synthetic data only**. It has two roles only (Admin and
Resident) and no web portal, online payments, SMS/email notifications or mapping, as stated in
the project proposal. Notifications are shown inside the application.
