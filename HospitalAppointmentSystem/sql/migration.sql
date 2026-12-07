-- HAMS 2.0 Schema & Legacy Migration Notes
-- 1. Schema is automatically applied on startup via src/main/resources/db/schema.sql.
-- 2. Legacy HAMS 1.0 appointments.txt (Base64 pipe-delimited) is automatically migrated
--    by hospital.db.DataSeeder#migrateLegacyAppointments() on startup without duplicating
--    existing appointment_code values.

-- Example incremental migration for future versions:
-- ALTER TABLE appointments ADD COLUMN IF NOT EXISTS external_ref VARCHAR(64) NULL;
