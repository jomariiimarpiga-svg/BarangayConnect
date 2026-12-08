-- =====================================================================
-- BarangayConnect database schema (MySQL 8)
--
-- Run this file once to create the database and all tables:
--     mysql -u root -p < database/schema.sql
-- WARNING: it drops and recreates the tables, deleting existing data.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS barangayconnect
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE barangayconnect;

-- Foreign key checks are switched off only while the old tables are dropped.
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS feedback;
DROP TABLE IF EXISTS lost_found_reports;
DROP TABLE IF EXISTS events;
DROP TABLE IF EXISTS announcements;
DROP TABLE IF EXISTS emergency_reports;
DROP TABLE IF EXISTS appointments;
DROP TABLE IF EXISTS appointment_slots;
DROP TABLE IF EXISTS service_types;
DROP TABLE IF EXISTS audit_logs;
DROP TABLE IF EXISTS service_requests;
DROP TABLE IF EXISTS complaints;
DROP TABLE IF EXISTS residents;
DROP TABLE IF EXISTS attachments;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS id_sequences;
DROP TABLE IF EXISTS schema_version;
DROP TABLE IF EXISTS schema_migration_steps;
SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- schema_version: which migrations this database already has. The
-- application reads it at startup and applies any missing migration
-- (see com.barangayconnect.database.SchemaMigrator). A database created
-- from this file is already at the newest version.
-- ---------------------------------------------------------------------
CREATE TABLE schema_version (
    version         INT UNSIGNED  NOT NULL,
    description     VARCHAR(200)  NOT NULL,
    applied_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (version)
) ENGINE = InnoDB;

INSERT INTO schema_version (version, description) VALUES
    (1, 'Initial schema'),
    (2, 'Account-only registration and Resident IDs RES-001..RES-700'),
    (3, 'Complete system: profile, complaints, services, appointments, emergencies, community, notifications'),
    (4, 'Per-account appearance setting (Light, Dark, System default)');

-- ---------------------------------------------------------------------
-- schema_migration_steps: marks one-time data conversions inside a
-- migration as done, so running a migration again never repeats them.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS schema_migration_steps (
    step            VARCHAR(60)   NOT NULL,
    applied_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (step)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- id_sequences: counters for public IDs. The RESIDENT row hands out
-- RES-001 .. RES-700. The row is locked (SELECT ... FOR UPDATE) while a
-- number is taken, so two simultaneous registrations never get the same
-- ID, and the counter only moves forward, so a number is never reused
-- (not even after a resident record is deleted).
-- ---------------------------------------------------------------------
CREATE TABLE id_sequences (
    name            VARCHAR(30)   NOT NULL,
    next_value      INT UNSIGNED  NOT NULL,
    max_value       INT UNSIGNED  NOT NULL,
    PRIMARY KEY (name)
) ENGINE = InnoDB;

INSERT INTO id_sequences (name, next_value, max_value) VALUES ('RESIDENT', 1, 700);

-- ---------------------------------------------------------------------
-- users: login accounts for both roles. Only BCrypt hashes are stored.
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    username        VARCHAR(30)   NOT NULL,
    password_hash   CHAR(60)      NOT NULL,
    role            ENUM('ADMIN', 'RESIDENT') NOT NULL,
    full_name       VARCHAR(120)  NOT NULL,
    is_active       BOOLEAN       NOT NULL DEFAULT TRUE,
    notify_announcements BOOLEAN  NOT NULL DEFAULT TRUE,
    -- Appearance setting of the account: SYSTEM (follow the device), LIGHT or DARK
    theme_preference VARCHAR(10)  NOT NULL DEFAULT 'SYSTEM',
    last_login_at   DATETIME      NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_users_username UNIQUE (username)
) ENGINE = InnoDB;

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

-- ---------------------------------------------------------------------
-- residents: barangay resident records.
-- user_id links a resident record to its login account (one-to-one).
-- It is NULL for walk-in residents who were added by the Admin without
-- an account. resident_code (RES-001 .. RES-700) is the public unique ID.
-- It is taken from the id_sequences counter inside the same transaction
-- as the insert, so it is never duplicated or reused.
-- A resident who registered with only a username and password has NULL
-- personal details and profile_completed = FALSE until they complete
-- their profile.
-- ---------------------------------------------------------------------
CREATE TABLE residents (
    id                  INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    resident_code       VARCHAR(12)   NULL,
    user_id             INT UNSIGNED  NULL,
    first_name          VARCHAR(50)   NULL,
    middle_name         VARCHAR(50)   NULL,
    last_name           VARCHAR(50)   NULL,
    birth_date          DATE          NULL,
    gender              ENUM('MALE', 'FEMALE', 'OTHER') NULL,
    civil_status        VARCHAR(20)   NOT NULL DEFAULT 'Single',
    address             VARCHAR(200)  NULL,
    contact_number      VARCHAR(11)   NULL,
    email               VARCHAR(100)  NULL,
    nationality         VARCHAR(50)   NULL,
    purok               VARCHAR(10)   NULL,
    profile_photo_id    INT UNSIGNED  NULL,
    profile_completed   BOOLEAN       NOT NULL DEFAULT TRUE,
    is_active           BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_residents_code UNIQUE (resident_code),
    CONSTRAINT uq_residents_user UNIQUE (user_id),
    -- Prevents registering the same person twice (NULLs are ignored by MySQL).
    CONSTRAINT uq_residents_person UNIQUE (first_name, last_name, birth_date),
    CONSTRAINT fk_residents_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_residents_photo FOREIGN KEY (profile_photo_id)
        REFERENCES attachments (id) ON DELETE SET NULL,
    -- Purok 1 to Purok 7 only (the UI offers exactly these in a dropdown).
    CONSTRAINT chk_residents_purok CHECK (purok IS NULL OR purok IN
        ('Purok 1', 'Purok 2', 'Purok 3', 'Purok 4', 'Purok 5', 'Purok 6', 'Purok 7')),
    INDEX idx_residents_last_name (last_name)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- complaints: community complaints filed by (or for) a resident.
-- ---------------------------------------------------------------------
CREATE TABLE complaints (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    complaint_code  VARCHAR(12)   NULL,
    resident_id     INT UNSIGNED  NOT NULL,
    category        VARCHAR(40)   NOT NULL,
    category_other  VARCHAR(60)   NULL,
    subject         VARCHAR(120)  NOT NULL,
    description     TEXT          NOT NULL,
    location        VARCHAR(150)  NOT NULL,
    incident_date   DATE          NOT NULL,
    priority        ENUM('URGENT', 'HIGH', 'NORMAL', 'LOW') NOT NULL DEFAULT 'NORMAL',
    status          ENUM('PENDING', 'UNDER_REVIEW', 'IN_PROGRESS', 'RESOLVED', 'REJECTED')
                    NOT NULL DEFAULT 'PENDING',
    is_confidential BOOLEAN       NOT NULL DEFAULT FALSE,
    assigned_admin_id INT UNSIGNED NULL,
    admin_remarks   VARCHAR(500)  NULL,
    submitted_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at     DATETIME      NULL,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_complaints_code UNIQUE (complaint_code),
    -- RESTRICT: a resident with complaints cannot be hard-deleted (deactivate instead).
    CONSTRAINT fk_complaints_resident FOREIGN KEY (resident_id)
        REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_complaints_assigned FOREIGN KEY (assigned_admin_id)
        REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_complaints_status (status),
    INDEX idx_complaints_priority (priority),
    INDEX idx_complaints_submitted (submitted_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- service_requests: requests for barangay documents and services.
-- ---------------------------------------------------------------------
CREATE TABLE service_requests (
    id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    request_code    VARCHAR(12)   NULL,
    resident_id     INT UNSIGNED  NOT NULL,
    request_type    VARCHAR(50)   NOT NULL,
    purpose         VARCHAR(150)  NOT NULL,
    details         VARCHAR(500)  NULL,
    status          ENUM('PENDING', 'UNDER_REVIEW', 'APPROVED', 'PROCESSING', 'READY_FOR_RELEASE',
                         'COMPLETED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    admin_remarks   VARCHAR(500)  NULL,
    submitted_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at    DATETIME      NULL,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_requests_code UNIQUE (request_code),
    CONSTRAINT fk_requests_resident FOREIGN KEY (resident_id)
        REFERENCES residents (id) ON DELETE RESTRICT,
    INDEX idx_requests_status (status),
    INDEX idx_requests_submitted (submitted_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- audit_logs: who did what, and when.
-- username is copied so the log stays readable even if a user is removed.
-- entity_type + entity_ref identify the affected record (e.g. COMPLAINT, CMP-000012).
-- ---------------------------------------------------------------------
CREATE TABLE audit_logs (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id         INT UNSIGNED  NULL,
    username        VARCHAR(30)   NOT NULL,
    action          VARCHAR(40)   NOT NULL,
    entity_type     VARCHAR(20)   NULL,
    entity_ref      VARCHAR(20)   NULL,
    details         VARCHAR(500)  NULL,
    old_value       VARCHAR(255)  NULL,
    new_value       VARCHAR(255)  NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_audit_created (created_at),
    INDEX idx_audit_entity (entity_type, entity_ref)
) ENGINE = InnoDB;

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
