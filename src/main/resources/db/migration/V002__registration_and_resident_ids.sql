-- BarangayConnect migration V002: account-only registration and Resident IDs.
-- Applied automatically by SchemaMigrator. Every statement is safe to repeat.
CREATE TABLE IF NOT EXISTS id_sequences (
    name            VARCHAR(30)   NOT NULL,
    next_value      INT UNSIGNED  NOT NULL,
    max_value       INT UNSIGNED  NOT NULL,
    PRIMARY KEY (name)
) ENGINE = InnoDB;

ALTER TABLE residents
    MODIFY first_name   VARCHAR(50)  NULL,
    MODIFY last_name    VARCHAR(50)  NULL,
    MODIFY birth_date   DATE         NULL,
    MODIFY gender       ENUM('MALE', 'FEMALE', 'OTHER') NULL,
    MODIFY address      VARCHAR(200) NULL;

ALTER TABLE residents ADD COLUMN profile_completed BOOLEAN NOT NULL DEFAULT TRUE AFTER email;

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

INSERT INTO id_sequences (name, next_value, max_value)
SELECT 'RESIDENT', COALESCE(MAX(CAST(SUBSTRING(resident_code, 5) AS UNSIGNED)), 0) + 1, 700
  FROM residents WHERE resident_code REGEXP '^RES-[0-9]+$'
ON DUPLICATE KEY UPDATE next_value = GREATEST(id_sequences.next_value, VALUES(next_value));
