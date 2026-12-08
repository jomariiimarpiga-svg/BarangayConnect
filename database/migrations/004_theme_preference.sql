-- =====================================================================
-- BarangayConnect migration V004: per-account Appearance setting.
--   * users.theme_preference: SYSTEM (follow the device), LIGHT or DARK.
--     Each account has its own value, so Admin and Resident accounts keep
--     independent themes. Existing accounts start at SYSTEM.
--
-- The application applies this automatically at startup (SchemaMigrator).
-- To apply it by hand instead (after a backup), use --force so a column
-- that already exists is skipped:
--     mysql -u root -p --force barangayconnect < database/migrations/004_theme_preference.sql
--
-- Rollback (optional, loses only the saved theme choices):
--     ALTER TABLE users DROP COLUMN theme_preference;
--     DELETE FROM schema_version WHERE version = 4;
-- =====================================================================

ALTER TABLE users ADD COLUMN theme_preference VARCHAR(10) NOT NULL DEFAULT 'SYSTEM' AFTER notify_announcements;

-- Record the version, so the application does not apply it again. Only
-- recorded when migration 003 is already in place (run 003 first).
INSERT IGNORE INTO schema_version (version, description)
SELECT 4, 'Per-account appearance setting (Light, Dark, System default)'
  FROM schema_version WHERE version = 3;
