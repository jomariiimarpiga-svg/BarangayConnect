# Database Design

Database: **MySQL 8**, schema `barangayconnect`, engine InnoDB (foreign keys and transactions),
character set `utf8mb4` (supports names with ñ and other accents).

Setup, backup and restore: [`database/README.md`](../../database/README.md).
Full DDL: [`database/schema.sql`](../../database/schema.sql).

## Entity-relationship diagram

```mermaid
erDiagram
    users ||--o| residents : "has profile (0..1)"
    residents ||--o{ complaints : files
    residents ||--o{ service_requests : submits
    users ||--o{ audit_logs : performs

    users {
        INT id PK
        VARCHAR username UK
        CHAR password_hash "BCrypt, 60 chars"
        ENUM role "ADMIN | RESIDENT"
        VARCHAR full_name
        BOOLEAN is_active
        DATETIME last_login_at
        DATETIME created_at
        DATETIME updated_at
    }
    residents {
        INT id PK
        VARCHAR resident_code UK "RES-001"
        INT user_id FK,UK "NULL = walk-in, no account"
        VARCHAR first_name
        VARCHAR middle_name
        VARCHAR last_name
        DATE birth_date
        ENUM gender
        VARCHAR civil_status
        VARCHAR address
        VARCHAR contact_number
        VARCHAR email
        BOOLEAN is_active
        DATETIME created_at
        DATETIME updated_at
    }
    complaints {
        INT id PK
        VARCHAR complaint_code UK "CMP-000001"
        INT resident_id FK
        VARCHAR category
        VARCHAR subject
        TEXT description
        VARCHAR location
        DATE incident_date
        ENUM priority "URGENT HIGH NORMAL LOW"
        ENUM status
        VARCHAR admin_remarks
        DATETIME submitted_at
        DATETIME resolved_at
        DATETIME updated_at
    }
    service_requests {
        INT id PK
        VARCHAR request_code UK "SR-000001"
        INT resident_id FK
        VARCHAR request_type
        VARCHAR purpose
        VARCHAR details
        ENUM status
        VARCHAR admin_remarks
        DATETIME submitted_at
        DATETIME completed_at
        DATETIME updated_at
    }
    audit_logs {
        BIGINT id PK
        INT user_id FK
        VARCHAR username
        VARCHAR action
        VARCHAR entity_type
        VARCHAR entity_ref
        VARCHAR details
        DATETIME created_at
    }
```

## Tables

### users
Login accounts for both roles.

| Column | Type | Notes |
|--------|------|-------|
| `id` | INT UNSIGNED, PK, auto-increment | |
| `username` | VARCHAR(30), **UNIQUE** | Prevents duplicate accounts. Default collation is case-insensitive, so `Admin` = `admin`. |
| `password_hash` | CHAR(60) | BCrypt hash; the salt is stored inside it. **No plaintext passwords.** |
| `role` | ENUM('ADMIN','RESIDENT') | Only the two allowed roles can be stored. |
| `full_name` | VARCHAR(120) | Shown in the header; kept in sync with the linked resident's name. |
| `is_active` | BOOLEAN | Deactivated accounts cannot log in. |
| `notify_announcements` | BOOLEAN, default TRUE | Account Settings: notify about announcements and events. |
| `theme_preference` | VARCHAR(10), default `'SYSTEM'` | Appearance setting of the account: `SYSTEM`, `LIGHT` or `DARK` (added by migration V004). One value per account, so Admin and Resident accounts keep independent themes. |
| `last_login_at`, `created_at`, `updated_at` | DATETIME | `updated_at` changes automatically on every update. |

### residents
| Column | Type | Notes |
|--------|------|-------|
| `id` | INT UNSIGNED, PK | Internal key used by foreign keys. |
| `resident_code` | VARCHAR(12), **UNIQUE** | Public ID shown to users (`RES-001` .. `RES-700`). Reserved from `id_sequences` in the same transaction as the insert. |
| `user_id` | INT UNSIGNED, **UNIQUE**, FK → users.id ON DELETE SET NULL | One account has at most one resident record (1:0..1). |
| `first_name`, `middle_name`, `last_name` | VARCHAR(50), NULL | NULL until a self-registered resident completes the profile. |
| `birth_date` | DATE, NULL | |
| `gender` | ENUM('MALE','FEMALE','OTHER'), NULL | |
| `civil_status` | VARCHAR(20) | Single, Married, Widowed, Separated |
| `address` | VARCHAR(200) | |
| `contact_number` | VARCHAR(11) | PH mobile format `09XXXXXXXXX` (validated in Java) |
| `email` | VARCHAR(100) | Optional |
| `nationality` | VARCHAR(50), NULL | Required when the resident completes the profile. |
| `purok` | VARCHAR(10), NULL | `Purok 1` .. `Purok 7` (CHECK constraint `chk_residents_purok`). |
| `profile_photo_id` | INT UNSIGNED, NULL, FK → attachments.id ON DELETE SET NULL | Profile picture. |
| `profile_completed` | BOOLEAN | FALSE after "Create Your Account" (username + password only). Complaints and requests are refused until it is TRUE. |
| `is_active` | BOOLEAN | Deactivation keeps history instead of deleting. |

Unique constraint `uq_residents_person (first_name, last_name, birth_date)` stops the same
person from being registered twice. The service layer checks it first, so the user gets a friendly
message.

### id_sequences
| Column | Type | Notes |
|--------|------|-------|
| `name` | VARCHAR(30), PK | `RESIDENT` |
| `next_value` | INT UNSIGNED | Next number to hand out. Only ever increases, so IDs are never reused. |
| `max_value` | INT UNSIGNED | Capacity (700). Registration is refused when `next_value > max_value`. |

`ResidentDAO.reserveResidentNumber` reads the row with `SELECT ... FOR UPDATE` inside the
registration transaction. A second registration running at the same time waits until the first
commits, then reads the new value, so two residents can never receive the same ID. If the
registration fails, the transaction rolls back and the number is not used up.

### complaints
| Column | Notes |
|--------|-------|
| `complaint_code` UNIQUE | `CMP-000001` |
| `resident_id` FK → residents.id **ON DELETE RESTRICT** | A resident with complaints cannot be hard-deleted. |
| `priority` ENUM | Urgent / High / Normal / Low; used by the priority queue. |
| `category`, `category_other` | One of 15 categories; `category_other` holds the resident's text when the category is *Others*. |
| `status` ENUM | Pending, Under Review, In Progress, Resolved, Rejected (version 1 *Submitted* became *Pending*). |
| `is_confidential` | Details are masked for listing; opening them is audited (`CONFIDENTIAL_VIEW`). |
| `assigned_admin_id` FK → users.id ON DELETE SET NULL | Admin responsible for the complaint. |
| `admin_remarks` | Explanation from the barangay; required when rejecting. |
| `submitted_at`, `resolved_at` | `resolved_at` is set when the complaint becomes Resolved or Rejected. |

### service_requests
| Column | Notes |
|--------|-------|
| `request_code` UNIQUE | `SR-000001`; zero-padded so text order equals number order (needed for Binary Search). |
| `resident_id` FK → residents.id ON DELETE RESTRICT | |
| `request_type` | Barangay Clearance, Certificate of Residency, Certificate of Indigency, Barangay ID, Business Clearance, Certificate of Good Moral Character, Other Service |
| `status` ENUM | Pending, Under Review, Approved, Processing, Ready for Release, Completed, Rejected. Version 1 *Submitted* became *Pending*, version 1 *Pending* (accepted) became *Under Review*. |
| `submitted_at`, `completed_at` | `submitted_at` decides the FIFO order of the intake queue (requests with status Pending). |

`request_type` stores the service name as text, so an old request keeps its name even if the service is
renamed or deactivated in `service_types`.

### audit_logs
| Column | Notes |
|--------|-------|
| `user_id` FK → users.id ON DELETE SET NULL | NULL for failed logins of unknown users. |
| `username` | Copied so the log stays readable even if the account is deleted. |
| `action` | LOGIN, LOGIN_FAILED, LOGOUT, REGISTER, RESIDENT_CREATE, RESIDENT_UPDATE, RESIDENT_DEACTIVATE, RESIDENT_ACTIVATE, RESIDENT_DELETE, COMPLAINT_CREATE, COMPLAINT_STATUS, COMPLAINT_PRIORITY, REQUEST_CREATE, REQUEST_ACCEPT, REQUEST_STATUS, PASSWORD_CHANGE, ACCOUNT_UPDATE, REPORT_GENERATE |
| `old_value`, `new_value` | Previous and new value of a change (for example a status), shown in the Audit Trail. |
| `entity_type` + `entity_ref` | Which record was affected, e.g. `COMPLAINT` + `CMP-000012`. This is also how complaint and request **history** is retrieved. A separate history table is therefore not needed. |

## Tables added in version 3

| Table | Purpose and key rules |
|-------|----------------------|
| `schema_version` | Applied migrations (1, 2, 3, 4). Read at startup by `SchemaMigrator`. |
| `schema_migration_steps` | Marks one-time data conversions as done, so a migration can be re-run safely. |
| `attachments` | Uploaded files for every module: `module` + `record_id` point to the owner; `file_name`, `content_type`, `size_bytes`, `data` (MEDIUMBLOB, max 5 MB checked in Java), `uploaded_by` FK → users ON DELETE SET NULL. |
| `service_types` | Service catalogue: unique `name`, `description`, `requirements`, `fee`, `processing_days`, `is_active`. Fees and requirements stay NULL until the barangay enters them. |
| `appointment_slots` | Schedules: `slot_date`, `start_time`, `end_time`, `capacity`, `is_active`. |
| `appointments` | `appointment_code` UNIQUE, FK resident and slot (RESTRICT); status Pending, Approved, Rejected, Cancelled, Completed, No Show. Booking locks the slot row (`SELECT ... FOR UPDATE`) and counts active bookings, so capacity is never exceeded and a resident cannot book the same slot twice. |
| `emergency_reports` | `report_code` UNIQUE, FK resident (RESTRICT); status New, Acknowledged, Responding, Resolved, Closed; `response_notes`, `resolution_details`. |
| `announcements` | Status Draft, Published, Unpublished, Archived; `category`, `is_important`, `publish_at` (scheduled publication). |
| `events` | Status Draft, Published, Cancelled; date, time and place. |
| `lost_found_reports` | `report_type` Lost/Found; status Open, Under Review, Claimed, Returned, Closed, Archived; `contact_info` (shown only to the reporter and Admins); `admin_notes`. |
| `feedback` | Type Feedback, Suggestion, Service Experience, General Concern; `rating` 1–5; status New, In Review, Resolved, Closed; `internal_notes` (Admin only). |
| `notifications` | One row per recipient: `user_id` FK → users ON DELETE CASCADE, `title`, `message`, `module` + `record_ref`, `is_read`, `created_at` (a future time = scheduled; hidden until then), `read_at`. |

Records of residents are linked with **ON DELETE RESTRICT**, as for complaints and requests: a resident with
records cannot be hard-deleted (deactivate instead). No migration deletes rows.

## Indexes

| Index | Why |
|-------|-----|
| Unique: `users.username` | Login lookup and duplicate prevention |
| Unique: `residents.resident_code`, `complaints.complaint_code`, `service_requests.request_code` | Lookups by public ID; uniqueness |
| Unique: `residents.user_id` | Find a resident's own profile; enforce 1:1 |
| `residents.last_name` | Name searches and sorted reports |
| `complaints.status`, `complaints.priority`, `complaints.submitted_at` | Dashboard counts, open-complaint queries, date filters |
| `service_requests.status`, `service_requests.submitted_at` | Intake queue load (status = PENDING), date filters |
| `audit_logs.created_at` | Recent activity, date filters |
| `audit_logs (entity_type, entity_ref)` | Record history lookups |

Foreign key columns are indexed automatically by InnoDB.

## Normalization

- Each table describes one thing; there are no repeating groups (1NF).
- Every non-key column depends on the whole primary key (2NF; all PKs are single columns).
- Resident names and codes are **not** stored in `complaints` or `service_requests`. They are
  joined from `residents` when needed (3NF). The one deliberate exception is
  `audit_logs.username`: it is a historical snapshot, so the log stays correct after accounts change.
- Fixed value sets (role, gender, priority, statuses) are ENUMs in MySQL and Java enums in code.

## Transactions

`ConnectionProvider.inTransaction` is used whenever one action changes several rows:

| Action | Statements kept together |
|--------|--------------------------|
| Resident registration / Admin add with account | INSERT users → INSERT residents → UPDATE residents (code) |
| Add complaint / request | INSERT → UPDATE (assign code) |
| Update resident | UPDATE residents → UPDATE users (full name) |
| Activate / deactivate resident | UPDATE residents → UPDATE users (is_active) |
| Delete resident | DELETE residents → DELETE users |

If any statement fails, all of them are rolled back (covered by `DaoIntegrationTest.failedTransactionIsRolledBack`).

## Data isolation for residents

Every query a Resident can trigger is filtered by **their own** `residents.id`. The service
looks that ID up from the logged-in account; it never comes from the screen. Single-record
reads (`getById`, `getHistory`) compare the record owner's `user_id` with the logged-in user.
This is tested in `ComplaintServiceTest.residentsOnlySeeTheirOwnComplaints` and
`ServiceRequestServiceTest.residentsOnlySeeTheirOwnRequests`.
