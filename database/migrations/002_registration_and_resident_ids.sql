-- =====================================================================
-- BarangayConnect migration 002: account-only registration and
-- Resident IDs RES-001 .. RES-700.            (Phase 1 + 2 enhancements)
--
-- Run this ONCE on an EXISTING database (it keeps all data):
--     mysql -u root -p barangayconnect < database/migrations/002_registration_and_resident_ids.sql
--
-- Do NOT run schema.sql on a database you want to keep: schema.sql drops
-- every table. A brand-new installation only needs schema.sql (it already
-- contains these changes).
--
-- The script is safe to run more than once. It deletes no rows.
-- Take a backup first (see database/README.md, "Backup").
-- =====================================================================

-- 1. ID counter table --------------------------------------------------
CREATE TABLE IF NOT EXISTS id_sequences (
    name            VARCHAR(30)   NOT NULL,
    next_value      INT UNSIGNED  NOT NULL,
    max_value       INT UNSIGNED  NOT NULL,
    PRIMARY KEY (name)
) ENGINE = InnoDB;

-- 2. Personal details become optional so a resident can register with only
--    a username and password and complete the profile after logging in.
ALTER TABLE residents
    MODIFY first_name   VARCHAR(50)  NULL,
    MODIFY last_name    VARCHAR(50)  NULL,
    MODIFY birth_date   DATE         NULL,
    MODIFY gender       ENUM('MALE', 'FEMALE', 'OTHER') NULL,
    MODIFY address      VARCHAR(200) NULL;

-- 3. profile_completed column (added only if it is missing).
SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residents'
                   AND COLUMN_NAME = 'profile_completed');
SET @ddl := IF(@has_col = 0,
    'ALTER TABLE residents ADD COLUMN profile_completed BOOLEAN NOT NULL DEFAULT TRUE AFTER email',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 4. Shorten existing codes from RES-00042 to RES-042 (numbers up to 999).
--    The number itself does not change, so every resident keeps "their" ID.
--    Audit trail references to residents are updated to match.
UPDATE audit_logs
   SET entity_ref = CONCAT('RES-', LPAD(CAST(SUBSTRING(entity_ref, 5) AS UNSIGNED), 3, '0'))
 WHERE entity_type = 'RESIDENT'
   AND entity_ref REGEXP '^RES-[0-9]{5}$'
   AND CAST(SUBSTRING(entity_ref, 5) AS UNSIGNED) <= 999;

UPDATE residents
   SET updated_at = updated_at, -- keep the record's real last-change time
       resident_code = CONCAT('RES-', LPAD(CAST(SUBSTRING(resident_code, 5) AS UNSIGNED), 3, '0'))
 WHERE resident_code REGEXP '^RES-[0-9]{5}$'
   AND CAST(SUBSTRING(resident_code, 5) AS UNSIGNED) <= 999;

-- 5. Start the counter after the highest number already used, so an
--    existing ID is never handed out again. Capacity: 700 residents.
INSERT INTO id_sequences (name, next_value, max_value)
SELECT 'RESIDENT',
       COALESCE(MAX(CAST(SUBSTRING(resident_code, 5) AS UNSIGNED)), 0) + 1,
       700
  FROM residents
 WHERE resident_code REGEXP '^RES-[0-9]+$'
ON DUPLICATE KEY UPDATE
       next_value = GREATEST(id_sequences.next_value, VALUES(next_value));

-- 6. Summary ------------------------------------------------------------
SELECT next_value AS next_resident_number,
       max_value  AS capacity,
       (SELECT COUNT(*) FROM residents) AS residents_on_record
  FROM id_sequences WHERE name = 'RESIDENT';

-- 7. Record the version, so the application does not apply it again ----
CREATE TABLE IF NOT EXISTS schema_version (
    version         INT UNSIGNED  NOT NULL,
    description     VARCHAR(200)  NOT NULL,
    applied_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (version)
) ENGINE = InnoDB;
INSERT IGNORE INTO schema_version (version, description) VALUES
    (1, 'Initial schema'),
    (2, 'Account-only registration and Resident IDs RES-001..RES-700');
