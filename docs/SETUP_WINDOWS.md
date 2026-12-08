# Setup and Execution Guide (Windows 10/11, Apache NetBeans, MySQL 8)

This guide takes you from the ZIP file to the running application. Commands are typed in
**Command Prompt** (`cmd`). Replace `YOUR_PASSWORD` with your own passwords.

## What you need first

| Software | Notes |
|----------|-------|
| JDK 21 or newer | NetBeans' bundled JDK works (your build used `C:\Program Files\Apache NetBeans\jdk`, Java 25) |
| Apache NetBeans 21 or newer | Includes Maven; no separate Maven install needed |
| MySQL Server 8.0 or newer | With MySQL Workbench or the `mysql` command-line client |
| Internet connection (first build only) | Maven downloads the dependencies listed in `pom.xml` (MySQL Connector/J 9.1.0, jBCrypt, JUnit) |

## 1. Extract the project

1. Right-click `BarangayConnect_v4_UI_Redesign.zip` > **Extract All...** to a short path, for example
   `C:\Projects\`. Result: `C:\Projects\BarangayConnect\pom.xml`.
2. **Already using BarangayConnect?** Back up your database first (step 5, "Backup").
   Your old project folder can stay; the new folder does not touch it.

## 2. Open it in NetBeans

1. NetBeans > **File > Open Project** > select `C:\Projects\BarangayConnect` > **Open Project**.
   NetBeans recognizes the Maven project by its `pom.xml`.
2. If NetBeans asks to **resolve problems** or **download dependencies**, accept. The first build
   downloads them automatically.
3. If you see `invalid target release: 21`: **Tools > Java Platforms** (add JDK 21 or newer), then
   project **Properties > Build > Compile > Java Platform**.

## 3. Configure MySQL (first time only)

Open MySQL Workbench (or `mysql -u root -p`) as **root** and run:

```sql
CREATE USER IF NOT EXISTS 'barangay_app'@'localhost' IDENTIFIED BY 'YOUR_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON barangayconnect.* TO 'barangay_app'@'localhost';
-- lets the application upgrade its own database when a new version starts:
GRANT CREATE, ALTER, INDEX, REFERENCES ON barangayconnect.* TO 'barangay_app'@'localhost';
-- lets "Test" / "Clean and Build" run the 86 database tests (otherwise they are skipped):
GRANT ALL PRIVILEGES ON barangayconnect_test.* TO 'barangay_app'@'localhost';
FLUSH PRIVILEGES;
```

The last GRANT is the one your Windows build was missing: its report says
`Access denied for user 'barangay_app'@'localhost' to database 'barangayconnect_test'`, so the
database tests were skipped (not failed).

## 4. Database credentials

1. In the project folder, copy `barangayconnect.properties.example` to **`barangayconnect.properties`**
   (same folder as `pom.xml`). If you already have this file from version 3, copy it over instead.
2. Edit it: `db.user=barangay_app` and `db.password=YOUR_PASSWORD` (host, port and name normally stay
   `localhost`, `3306`, `barangayconnect`).
3. Never put a real password in the `.example` file and never share the ZIP that contains your
   `barangayconnect.properties`.

Alternative: environment variables `BC_DB_HOST`, `BC_DB_PORT`, `BC_DB_NAME`, `BC_DB_USER`,
`BC_DB_PASSWORD` (they override the file).

## 5. Create, update or back up the database

| Your situation | What to do |
|----------------|------------|
| **You already have the BarangayConnect database** (version 1, 2 or 3) | Nothing. Version 4 needs no database change. If the database is older than version 3, the application upgrades it at startup, keeping all records. |
| New installation with demo data | `mysql -u root -p < database\schema.sql` then `mysql -u root -p barangayconnect < database\sample_data.sql` |
| New, empty installation | `mysql -u root -p < database\schema.sql` then `mysql -u root -p barangayconnect < database\clean_start.sql` (creates only `admin` / `Admin@123`) |

`schema.sql`, `sample_data.sql` and `clean_start.sql` **replace existing data**; use them only for a
new installation.

**Backup** (do this before any update):

```bat
"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump" -u root -p --routines barangayconnect > C:\Backups\barangayconnect.sql
```

## 6. Build

NetBeans: right-click the project > **Clean and Build** (or Shift+F11).

- Expected: `BUILD SUCCESS` and `Tests run: 133, Failures: 0, Errors: 0`.
  With the test GRANT from step 3 nothing is skipped; without it, 86 tests show as skipped.
- Command line instead: `mvn clean package` in the project folder.

## 7. Run

NetBeans: **Run > Run Project** (F6). The main class is `com.barangayconnect.Main`.

1. The application checks the database version, upgrades it if needed, then opens the Login Page.
   The bottom of the Login Page shows "Connected to database ..." in green.
2. Log in as **Admin** (`admin` / `Admin@123` – change it in Account Settings) or as a **Resident**
   (sample data: `resident1` / `Resident@123`, or create an account with *Create Your Account*).

Run the built JAR instead: `java -jar target\BarangayConnect.jar` (keep `barangayconnect.properties`
in the folder you start it from).

## 8. Quick check after installing

- [ ] Login Page shows "Connected to database".
- [ ] Admin Overview shows numbers and two charts; the bell shows a count when there are notifications.
- [ ] The menu button (three lines) next to the page title collapses and expands the sidebar.
- [ ] Sidebar groups open and close (Admin: several at once; Resident: one at a time).
- [ ] Account Settings opens from the account menu (your name in the upper right).
- [ ] A Resident can open My Profile without an error and see the profile completion bar.
- [ ] A date field opens a calendar when its calendar icon is clicked.

## Troubleshooting

| Problem | Solution |
|---------|----------|
| "Could not connect to the database" | MySQL service not running (Windows Services > MySQL80 > Start), or wrong password in `barangayconnect.properties` |
| "The database could not be upgraded ... command denied" | Run the `GRANT CREATE, ALTER ...` line of step 3 as root, then start again |
| Tests "skipped" during the build | Run the `barangayconnect_test` GRANT of step 3 |
| Fonts look different from the screenshots | The screenshots were made on Linux with the Inter font; Windows uses Segoe UI. Layout is the same |
| Window too small | The minimum size is 1180 × 700; maximize the window on small screens, or collapse the sidebar |
| Times in "Last update" differ from the clock | Fixed in version 4 (the session time zone follows the computer) |
