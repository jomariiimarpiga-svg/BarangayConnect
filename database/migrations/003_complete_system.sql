-- =====================================================================
-- BarangayConnect migration V003: the complete system.
--   * My Profile: nationality, purok (Purok 1-7), profile picture
--   * Complaints: Pending as first status, "Others" category text,
--     confidential handling, assignment to an Admin, evidence files
--   * Service requests: full status workflow, service catalogue
--   * Appointments, emergency reports, announcements, events,
--     lost and found, feedback, notifications, file attachments
--   * Audit trail: previous and new value
--
-- Applied automatically by the application at startup (SchemaMigrator).
-- To apply it by hand instead (after a backup), use --force so statements
-- that were already applied are skipped:
--     mysql -u root -p --force barangayconnect < database/migrations/003_complete_system.sql
-- Every statement is safe to repeat; no rows are deleted.
-- Status values are renamed, never removed:
--   complaints        SUBMITTED -> PENDING
--   service_requests  SUBMITTED -> PENDING, PENDING (accepted) -> UNDER_REVIEW
-- =====================================================================

-- ---------------------------------------------------------------------
-- schema_migration_steps: marks one-time data conversions inside a
-- migration as done, so running a migration again never repeats them.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS schema_migration_steps (
    step            VARCHAR(60)   NOT NULL,
    applied_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (step)
) ENGINE = InnoDB;

ALTER TABLE users ADD COLUMN notify_announcements BOOLEAN NOT NULL DEFAULT TRUE AFTER is_active;

-- ---------------------------------------------------------------------
-- attachments: uploaded files (complaint evidence, request documents,
-- emergency/lost-and-found photos, announcement and event files,
-- profile pictures). Stored in MySQL so every computer that uses the
-- same database sees the same files. Type and size (max 5 MB) are
-- checked in AttachmentService before anything is saved.
-- module + record_id point to the owning record.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS attachments (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    module          VARCHAR(20)   NOT NULL,
    record_id       INT UNSIGNED  NULL,
    file_name       VARCHAR(255)  NOT NULL,
    content_type    VARCHAR(100)  NOT NULL,
    size_bytes      INT UNSIGNED  NOT NULL,
    data            MEDIUMBLOB    NOT NULL,
    uploaded_by     INT UNSIGNED  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_attachments_user FOREIGN KEY (uploaded_by)
        REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_attachments_record (module, record_id)
) ENGINE = InnoDB;

ALTER TABLE residents ADD COLUMN nationality VARCHAR(50) NULL AFTER email;
ALTER TABLE residents ADD COLUMN purok VARCHAR(10) NULL AFTER nationality;
ALTER TABLE residents ADD COLUMN profile_photo_id INT UNSIGNED NULL AFTER purok;
ALTER TABLE residents ADD CONSTRAINT fk_residents_photo FOREIGN KEY (profile_photo_id)
    REFERENCES attachments (id) ON DELETE SET NULL;

-- Fill purok from the address where the address already names it ("..., Purok 3").
UPDATE residents
   SET updated_at = updated_at, -- keep the record's real last-change time
       purok = CONCAT('Purok ', RIGHT(REGEXP_SUBSTR(address, 'purok [1-7]'), 1))
 WHERE purok IS NULL AND address REGEXP 'purok [1-7]';

ALTER TABLE residents ADD CONSTRAINT chk_residents_purok CHECK (purok IS NULL OR purok IN
    ('Purok 1', 'Purok 2', 'Purok 3', 'Purok 4', 'Purok 5', 'Purok 6', 'Purok 7'));

-- Complaints: SUBMITTED becomes PENDING.
ALTER TABLE complaints MODIFY status
    ENUM('SUBMITTED', 'PENDING', 'UNDER_REVIEW', 'IN_PROGRESS', 'RESOLVED', 'REJECTED') NOT NULL DEFAULT 'PENDING';
UPDATE complaints SET updated_at = updated_at, status = 'PENDING' WHERE status = 'SUBMITTED';
ALTER TABLE complaints MODIFY status
    ENUM('PENDING', 'UNDER_REVIEW', 'IN_PROGRESS', 'RESOLVED', 'REJECTED') NOT NULL DEFAULT 'PENDING';
ALTER TABLE complaints ADD COLUMN category_other VARCHAR(60) NULL AFTER category;
ALTER TABLE complaints ADD COLUMN is_confidential BOOLEAN NOT NULL DEFAULT FALSE AFTER status;
ALTER TABLE complaints ADD COLUMN assigned_admin_id INT UNSIGNED NULL AFTER is_confidential;
ALTER TABLE complaints ADD CONSTRAINT fk_complaints_assigned FOREIGN KEY (assigned_admin_id)
    REFERENCES users (id) ON DELETE SET NULL;

-- Service requests: SUBMITTED (waiting in the intake queue) becomes PENDING, and the old
-- PENDING (accepted from the queue) becomes UNDER_REVIEW. Done once, in one transaction.
ALTER TABLE service_requests MODIFY status
    ENUM('SUBMITTED', 'PENDING', 'UNDER_REVIEW', 'APPROVED', 'PROCESSING', 'READY_FOR_RELEASE',
         'COMPLETED', 'REJECTED') NOT NULL DEFAULT 'PENDING';
START TRANSACTION;
UPDATE service_requests
   SET updated_at = updated_at,
       status = CASE status WHEN 'PENDING' THEN 'UNDER_REVIEW' WHEN 'SUBMITTED' THEN 'PENDING' ELSE status END
 WHERE NOT EXISTS (SELECT 1 FROM schema_migration_steps WHERE step = 'V003_REQUEST_STATUS');
INSERT IGNORE INTO schema_migration_steps (step) VALUES ('V003_REQUEST_STATUS');
COMMIT;
ALTER TABLE service_requests MODIFY status
    ENUM('PENDING', 'UNDER_REVIEW', 'APPROVED', 'PROCESSING', 'READY_FOR_RELEASE',
         'COMPLETED', 'REJECTED') NOT NULL DEFAULT 'PENDING';

ALTER TABLE audit_logs ADD COLUMN old_value VARCHAR(255) NULL AFTER details;
ALTER TABLE audit_logs ADD COLUMN new_value VARCHAR(255) NULL AFTER old_value;

-- ---------------------------------------------------------------------
-- service_types: the barangay services residents can request, managed
-- by the Admin (name, requirements, fee, processing time, active).
-- service_requests.request_type stores the service name.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS service_types (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    name            VARCHAR(50)   NOT NULL,
    description     VARCHAR(300)  NULL,
    requirements    VARCHAR(500)  NULL,
    fee             DECIMAL(8, 2) NULL,
    processing_days TINYINT UNSIGNED NULL,
    is_active       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_service_types_name UNIQUE (name)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- appointment_slots: dates and times the Admin opens for appointments,
-- each with a capacity (how many residents can book it).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS appointment_slots (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    slot_date       DATE          NOT NULL,
    start_time      TIME          NOT NULL,
    end_time        TIME          NOT NULL,
    capacity        SMALLINT UNSIGNED NOT NULL,
    notes           VARCHAR(200)  NULL,
    is_active       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_by      INT UNSIGNED  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_slots_time UNIQUE (slot_date, start_time),
    CONSTRAINT fk_slots_user FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_slots_time CHECK (end_time > start_time),
    CONSTRAINT chk_slots_capacity CHECK (capacity BETWEEN 1 AND 500)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- appointments: a resident's booking of a slot. Capacity and double
-- booking are checked while the slot row is locked (SELECT ... FOR UPDATE).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS appointments (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    appointment_code VARCHAR(12)  NULL,
    resident_id     INT UNSIGNED  NOT NULL,
    slot_id         INT UNSIGNED  NOT NULL,
    purpose         VARCHAR(60)   NOT NULL,
    notes           VARCHAR(300)  NULL,
    status          ENUM('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED', 'COMPLETED', 'NO_SHOW')
                    NOT NULL DEFAULT 'PENDING',
    admin_remarks   VARCHAR(500)  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_appointments_code UNIQUE (appointment_code),
    CONSTRAINT fk_appointments_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_slot FOREIGN KEY (slot_id) REFERENCES appointment_slots (id) ON DELETE RESTRICT,
    INDEX idx_appointments_status (status)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- emergency_reports: urgent incidents reported by residents.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS emergency_reports (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    report_code     VARCHAR(12)   NULL,
    resident_id     INT UNSIGNED  NOT NULL,
    category        VARCHAR(40)   NOT NULL,
    description     TEXT          NOT NULL,
    location        VARCHAR(150)  NOT NULL,
    incident_at     DATETIME      NOT NULL,
    contact_number  VARCHAR(20)   NOT NULL,
    status          ENUM('NEW', 'ACKNOWLEDGED', 'RESPONDING', 'RESOLVED', 'CLOSED') NOT NULL DEFAULT 'NEW',
    response_notes  TEXT          NULL,
    resolution_details TEXT       NULL,
    submitted_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at       DATETIME      NULL,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_emergency_code UNIQUE (report_code),
    CONSTRAINT fk_emergency_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    INDEX idx_emergency_status (status)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- announcements: official notices. Residents only see PUBLISHED ones
-- whose publish_at has arrived.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS announcements (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    title           VARCHAR(150)  NOT NULL,
    category        VARCHAR(40)   NOT NULL,
    body            TEXT          NOT NULL,
    is_important    BOOLEAN       NOT NULL DEFAULT FALSE,
    status          ENUM('DRAFT', 'PUBLISHED', 'UNPUBLISHED', 'ARCHIVED') NOT NULL DEFAULT 'DRAFT',
    publish_at      DATETIME      NULL,
    created_by      INT UNSIGNED  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_announcements_user FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_announcements_published (status, publish_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- events: community events, meetings and programs.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS events (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    title           VARCHAR(150)  NOT NULL,
    description     TEXT          NOT NULL,
    event_date      DATE          NOT NULL,
    start_time      TIME          NOT NULL,
    end_time        TIME          NULL,
    location        VARCHAR(150)  NOT NULL,
    status          ENUM('DRAFT', 'PUBLISHED', 'CANCELLED') NOT NULL DEFAULT 'DRAFT',
    created_by      INT UNSIGNED  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_events_user FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_events_date (event_date)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- lost_found_reports: lost or found items reported by residents.
-- contact_info is shown only to the reporting resident and the Admin.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lost_found_reports (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    report_code     VARCHAR(12)   NULL,
    resident_id     INT UNSIGNED  NOT NULL,
    report_type     ENUM('LOST', 'FOUND') NOT NULL,
    item_name       VARCHAR(100)  NOT NULL,
    item_category   VARCHAR(40)   NOT NULL,
    description     TEXT          NOT NULL,
    event_date      DATE          NOT NULL,
    location        VARCHAR(150)  NOT NULL,
    contact_info    VARCHAR(100)  NOT NULL,
    status          ENUM('OPEN', 'UNDER_REVIEW', 'CLAIMED', 'RETURNED', 'CLOSED', 'ARCHIVED') NOT NULL DEFAULT 'OPEN',
    admin_notes     TEXT          NULL,
    submitted_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_lost_found_code UNIQUE (report_code),
    CONSTRAINT fk_lost_found_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    INDEX idx_lost_found_status (status)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- feedback: feedback, suggestions, service experience and concerns.
-- internal_notes are for the Admin only and are never shown to residents.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS feedback (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    feedback_code   VARCHAR(12)   NULL,
    resident_id     INT UNSIGNED  NOT NULL,
    feedback_type   ENUM('FEEDBACK', 'SUGGESTION', 'SERVICE_EXPERIENCE', 'GENERAL_CONCERN') NOT NULL,
    category        VARCHAR(40)   NULL,
    subject         VARCHAR(120)  NOT NULL,
    message         TEXT          NOT NULL,
    rating          TINYINT UNSIGNED NULL,
    status          ENUM('NEW', 'IN_REVIEW', 'RESOLVED', 'CLOSED') NOT NULL DEFAULT 'NEW',
    internal_notes  TEXT          NULL,
    submitted_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_feedback_code UNIQUE (feedback_code),
    CONSTRAINT fk_feedback_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT chk_feedback_rating CHECK (rating IS NULL OR rating BETWEEN 1 AND 5),
    INDEX idx_feedback_status (status)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- notifications: messages for one user account (resident or admin).
-- A notification whose created_at is in the future (for an announcement
-- scheduled for later) is shown from that time on.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id         INT UNSIGNED  NOT NULL,
    title           VARCHAR(150)  NOT NULL,
    message         VARCHAR(500)  NOT NULL,
    module          VARCHAR(20)   NULL,
    record_ref      VARCHAR(20)   NULL,
    is_read         BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at         DATETIME      NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_notifications_user (user_id, is_read, created_at),
    INDEX idx_notifications_record (module, record_ref)
) ENGINE = InnoDB;

-- The services the application already offered before version 3. Fees,
-- requirements and processing times are left empty for the barangay
-- office to fill in (Admin > Service Request Management > Services).
INSERT IGNORE INTO service_types (name) VALUES
    ('Barangay Clearance'), ('Certificate of Residency'), ('Certificate of Indigency'),
    ('Barangay ID'), ('Business Clearance'), ('Certificate of Good Moral Character'), ('Other Service');

-- Record the version, so the application does not apply it again. Only
-- recorded when migration 002 is already in place (run 002 first).
CREATE TABLE IF NOT EXISTS schema_version (
    version         INT UNSIGNED  NOT NULL,
    description     VARCHAR(200)  NOT NULL,
    applied_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (version)
) ENGINE = InnoDB;
INSERT IGNORE INTO schema_version (version, description)
SELECT 3, 'Complete system: profile, complaints, services, appointments, emergencies, community, notifications'
  FROM schema_version WHERE version = 2;
