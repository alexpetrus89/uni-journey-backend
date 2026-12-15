-- ============================================================
-- V1019 (dev seed): new password for the seeded super admin (admin@unijourney.test)
--
-- The 32-character password of V1017 was lost. This sets a new one, again kept outside the
-- repositories (the developer's credentials file); only its bcrypt hash (cost 12) is here.
-- It also clears any lockout, like V1017.
-- ============================================================

UPDATE auth.credentials
SET password = '$2a$12$TVCfMBMgt93/wS/Oie9SPONFHOL2R9x0Nsow/uPHrP5M11DX2OfCW',
    locked = false,
    failed_login_attempts = 0,
    last_failed_login = NULL
WHERE user_id = '11111111-1111-1111-1111-111111111111';

INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
SELECT user_id, password, NOW()
FROM auth.credentials
WHERE user_id = '11111111-1111-1111-1111-111111111111'
AND NOT EXISTS (
    SELECT 1 FROM auth.password_history ph
    WHERE ph.credentials = auth.credentials.user_id
    AND ph.encoded_password = auth.credentials.password
);
