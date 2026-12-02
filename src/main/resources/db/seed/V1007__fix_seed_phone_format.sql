-- ============================================================
-- V1007 (dev seed): normalize seeded phone numbers
-- PhoneNumber enforces ^\+?\d{7,15}$; the seeds above use readable numbers with spaces.
-- ============================================================

UPDATE auth.users
SET phone = regexp_replace(phone, '\s+', '', 'g')
WHERE phone ~ '\s';
