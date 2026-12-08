-- =====================================================================
-- BarangayConnect migration V004: per-account Appearance setting.
--   * users.theme_preference: SYSTEM (follow the device), LIGHT or DARK.
--     Each account has its own value, so Admin and Resident accounts keep
--     independent themes. Existing accounts start at SYSTEM.
--
-- Applied automatically by the application at startup (SchemaMigrator).
-- Safe to repeat; only one column is added; no rows are changed or deleted.
-- =====================================================================

ALTER TABLE users ADD COLUMN theme_preference VARCHAR(10) NOT NULL DEFAULT 'SYSTEM' AFTER notify_announcements;
