-- ============================================================
-- V13: Fix seeded phone numbers to match PhoneNumber value object format
--
-- PhoneNumber enforces ^\+?\d{7,15}$ (optional leading '+', digits only),
-- but V10/V11 seeded human-readable numbers with spaces
-- (e.g. '+39 02 1234567'). Loading any of those users for authentication
-- throws IllegalArgumentException ("invalid phone format") from the
-- PhoneNumber constructor, which Spring Security wraps into an
-- InternalAuthenticationServiceException -> 503 on login.
-- ============================================================

UPDATE auth.users
SET phone = regexp_replace(phone, '\s+', '', 'g')
WHERE phone ~ '\s';
