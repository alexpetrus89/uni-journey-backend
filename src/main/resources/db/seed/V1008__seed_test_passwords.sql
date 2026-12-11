-- ============================================================
-- V1008 (dev seed): known password for every seeded account
--
-- Test password for ALL seeded accounts: UniJourney2026!
-- (admin, 2 professors, 2 students). The exam fixtures that used
-- to live here are in V1009.
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ------------------------------------------------------------
-- 1. KNOWN PASSWORD FOR ALL SEEDED ACCOUNTS
-- ------------------------------------------------------------

UPDATE auth.credentials
SET password = crypt('UniJourney2026!', gen_salt('bf', 12)),
    locked = false,
    failed_login_attempts = 0,
    last_failed_login = NULL
WHERE user_id IN (
    '11111111-1111-1111-1111-111111111111', -- admin@unijourney.test    (ADMIN)
    '22222222-2222-2222-2222-222222222222', -- prof.bianchi          (PROFESSOR)
    '33333333-3333-3333-3333-333333333333', -- prof.verdi            (PROFESSOR)
    '44444444-4444-4444-4444-444444444444', -- brant.bjork@unijourney.test (STUDENT)
    '55555555-5555-5555-5555-555555555555'  -- stud.romano           (STUDENT)
);

INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
SELECT user_id, password, NOW()
FROM auth.credentials
WHERE user_id IN (
    '11111111-1111-1111-1111-111111111111',
    '22222222-2222-2222-2222-222222222222',
    '33333333-3333-3333-3333-333333333333',
    '44444444-4444-4444-4444-444444444444',
    '55555555-5555-5555-5555-555555555555'
)
AND NOT EXISTS (
    SELECT 1 FROM auth.password_history ph
    WHERE ph.credentials = auth.credentials.user_id
    AND ph.encoded_password = auth.credentials.password
);
