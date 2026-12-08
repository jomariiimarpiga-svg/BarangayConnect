# BarangayConnect Database Setup

BarangayConnect uses **MySQL 8**. The application does **not** install MySQL;
install MySQL Community Server 8.x first (with MySQL Workbench if you like a GUI).

| File | Purpose |
|------|---------|
| `schema.sql` | Creates the `barangayconnect` database with all tables of version 3. **Drops existing tables.** Use only for a new installation. |
| `clean_start.sql` | After `schema.sql`: creates only the `admin` account, for an empty system. |
| `sample_data.sql` | Optional demo data (synthetic): 600 residents, 41 accounts, 800 complaints, 900 service requests. **Replaces existing records.** |
| `migrations/002_registration_and_resident_ids.sql` | Manual upgrade of a version 1 database to version 2 (normally not needed, see *Upgrading*). |
| `migrations/003_complete_system.sql` | Manual upgrade from version 2 to version 3 (normally not needed). |
| `migrations/004_theme_preference.sql` | Manual upgrade from version 3 to version 4: adds `users.theme_preference` (Light / Dark / System default per account). Normally not needed. |

## Which steps do I need?

| Situation | What to do |
|-----------|-----|
| **You already have a BarangayConnect database and want to keep its data** | Make a backup (see *Backup and restore*), then just start the new version of the application. It upgrades the database by itself (see *Upgrading*). |
| New installation, empty system | `schema.sql`, then `clean_start.sql` (sections 1, 2 and 3b) |
| New installation with demo data | `schema.sql`, then `sample_data.sql` (sections 1, 2 and 3) |

## Upgrading an existing database

**Automatic (recommended).** When the application starts, `SchemaMigrator` reads the table
`schema_version` and applies every migration the database does not have yet, before the Login Page
opens. A database from version 1 (no `schema_version` table) is upgraded to version 3 in one start.

- No rows are deleted. Migrations only add tables and columns, fill the new columns and rename status
  values (complaints: Submitted → Pending; service requests: Submitted → Pending, accepted Pending →
  Under Review). The records keep their original *last updated* time.
- Every step is safe to repeat. If the upgrade is interrupted (power cut, MySQL stopped), just start
  the application again.
- The database user needs the right to change tables while upgrading: `CREATE, ALTER, INDEX,
  REFERENCES` (see section 2). If it does not have them, the application shows the real MySQL message
  and the GRANT to run. Nothing is changed in that case.

This is what fixes the message **"Could not load the resident profile"**: it appeared because the
code of version 2 needed the column `residents.profile_completed`, which the database did not have
until migration 002 was run.

**Manual (only if you prefer).** As root, after a backup, run the files in order. `--force` skips
statements that were already applied:

```bat
mysql -u root -p --force barangayconnect < database\migrations\002_registration_and_resident_ids.sql
mysql -u root -p --force barangayconnect < database\migrations\003_complete_system.sql
mysql -u root -p --force barangayconnect < database\migrations\004_theme_preference.sql
```

The manual files record their version in `schema_version` too, so the application will not apply them
again. After this the application can run with a user that only has SELECT, INSERT, UPDATE and DELETE.

Check the version at any time:

```sql
SELECT * FROM barangayconnect.schema_version;   -- version 4 = current
```

Uploaded files (evidence, documents, photos) are stored in the `attachments` table, up to 5 MB each.
MySQL's `max_allowed_packet` must be at least 8 MB; the MySQL 8 default (64 MB) is fine.

## 1. Create the database and tables

Command Prompt (adjust the path to your MySQL `bin` folder if `mysql` is not on the PATH):

```bat
cd path\to\BarangayConnect
mysql -u root -p < database\schema.sql
```

MySQL Workbench: *File > Open SQL Script* > `schema.sql` > Execute (lightning icon).

## 2. Create an application user (recommended)

Do not run the application as `root`. Log in as root and run (choose your own password):

```sql
CREATE USER 'barangay_app'@'localhost' IDENTIFIED BY 'YourStrongPassword1!';
GRANT SELECT, INSERT, UPDATE, DELETE ON barangayconnect.* TO 'barangay_app'@'localhost';

-- Lets the application upgrade the database by itself when a new version starts
-- (leave this out if you prefer to run database/migrations/*.sql yourself as root):
GRANT CREATE, ALTER, INDEX, REFERENCES ON barangayconnect.* TO 'barangay_app'@'localhost';

-- Only needed if you will run the integration tests (mvn test):
GRANT ALL PRIVILEGES ON barangayconnect_test.* TO 'barangay_app'@'localhost';
FLUSH PRIVILEGES;
```

Then copy `barangayconnect.properties.example` (project root) to `barangayconnect.properties`
and put the same password in `db.password`.

## 3. Load the sample data (optional but recommended)

```bat
mysql -u root -p barangayconnect < database\sample_data.sql
```

`scripts\setup-database.bat` runs steps 1 and 3 together.

Demo accounts created by the sample data:

| Role | Username | Password |
|------|----------|----------|
| Admin | `admin` | `Admin@123` |
| Resident | `resident1` ... `resident40` | `Resident@123` |

Change the Admin password after the first login (*Account Settings* in the sidebar).

The sample data is inserted directly by SQL, so these records have no audit history yet.
Every change made through the application afterwards **is** recorded in the audit trail.

## 3b. Clean start (instead of sample data)

```bat
mysql -u root -p barangayconnect < database\clean_start.sql
```

This creates only the Admin account `admin` / `Admin@123` (change the password after the first
login). There are no residents, complaints or requests, so all counters start at zero and the first
resident who uses **Create Your Account** receives Resident ID `RES-001`.

## Resident IDs

Resident IDs run from `RES-001` to `RES-700` and are handed out by the `id_sequences` table.
The counter row is locked while a number is taken, so two people registering at the same moment
never receive the same ID, and it only moves forward, so a number is never reused, even after a
resident record is deleted. When all 700 numbers are used, registration (and *Add resident*) is
refused with a clear message. To raise the capacity later:

```sql
UPDATE id_sequences SET max_value = 999 WHERE name = 'RESIDENT';
```

## Regenerating the sample data

`sample_data.sql` is produced by `com.barangayconnect.database.SampleDataGenerator`
with a fixed random seed, so the same records are generated every time
(only the BCrypt password salts change):

```bat
mvn package -DskipTests
java -cp target\BarangayConnect.jar com.barangayconnect.database.SampleDataGenerator
```

## Backup and restore

Backup (creates one `.sql` file with structure and data):

```bat
mysqldump -u root -p --single-transaction --routines barangayconnect > barangayconnect_backup_2026-12-02.sql
```

Restore into an empty or existing database:

```bat
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS barangayconnect"
mysql -u root -p barangayconnect < barangayconnect_backup_2026-12-02.sql
```

Tips:
- Make a backup before re-running `schema.sql`, `sample_data.sql` or `clean_start.sql` (they delete data),
  and before starting a new version of the application (it upgrades the database).
- Keep backups on a different drive or a USB stick.
- `--single-transaction` produces a consistent backup without locking the tables.

## LAN use (future)

To let several office computers share one database, install MySQL on one computer,
create the user as `'barangay_app'@'192.168.1.%'` (your LAN range), allow port 3306 in
that computer's Windows Firewall **for the local network only**, and set `db.host` in each
computer's `barangayconnect.properties` to the server's LAN IP address.
Never expose MySQL to the public internet.
