-- =====================================================================
-- BarangayConnect clean start: ONE Admin account and nothing else.
--
-- Use this when you want to test the system with an empty database
-- (no residents, no complaints, no service requests).
--
-- Run AFTER schema.sql (schema.sql deletes ALL existing data):
--     mysql -u root -p < database/schema.sql
--     mysql -u root -p barangayconnect < database/clean_start.sql
--
-- Login: admin / Admin@123   -> change this password right after the first login
--                               (header > Password).
-- Residents then register themselves with "Create Your Account";
-- the first one receives Resident ID RES-001.
-- =====================================================================

USE barangayconnect;

INSERT INTO users (username, password_hash, role, full_name)
VALUES ('admin', '$2a$10$ckliCyeDsJBueeXDuwYG8ObUNLeHU1j2tdJ3mQZjJZG/DXdslR/7u', 'ADMIN', 'Barangay Secretary');

INSERT INTO id_sequences (name, next_value, max_value) VALUES ('RESIDENT', 1, 700)
ON DUPLICATE KEY UPDATE next_value = 1;
