-- ============================================================
-- V1002 (dev seed): users, credentials and staff profiles (admin, professors)
-- ============================================================

-- ------------------------------------------------------------
-- 1. USERS
-- ------------------------------------------------------------

INSERT INTO auth.users (
    id,
    username,
    first_name,
    last_name,
    dob,
    tax_code,
    phone,
    role,
    street,
    city,
    country,
    zip_code,
    deleted,
    created_at,
    updated_at,
    version
)
VALUES
(
    '11111111-1111-1111-1111-111111111111',
    'admin@unijourney.test',
    'Mario',
    'Rossi',
    '1980-05-15',
    'RSSMRA80E15H501Z',
    '+39 02 1234567',
    'ADMIN',
    'Via Roma 1',
    'Milano',
    'Italy',
    '20121',
    false,
    NOW(),
    NOW(),
    0
),
(
    '22222222-2222-2222-2222-222222222222',
    'prof.bianchi',
    'Luigi',
    'Bianchi',
    '1975-03-22',
    'BNCLGU75C22F205X',
    '+39 06 9876543',
    'PROFESSOR',
    'Via Garibaldi 5',
    'Roma',
    'Italy',
    '00185',
    false,
    NOW(),
    NOW(),
    0
),
(
    '33333333-3333-3333-3333-333333333333',
    'prof.verdi',
    'Anna',
    'Verdi',
    '1978-11-10',
    'VRDNNA78S50G273K',
    '+39 011 5556677',
    'PROFESSOR',
    'Corso Vittorio 12',
    'Torino',
    'Italy',
    '10121',
    false,
    NOW(),
    NOW(),
    0
)
ON CONFLICT DO NOTHING;


-- ------------------------------------------------------------
-- 2. CREDENTIALS
-- ------------------------------------------------------------

INSERT INTO auth.credentials (
    user_id,
    password,
    enabled,
    locked,
    credentials_expiration_date,
    failed_login_attempts,
    last_failed_login
)
VALUES
(
    '11111111-1111-1111-1111-111111111111',
    '$2a$12$VRTzc/4.xoSeIcLNbw412e/BZbT7CkRGio8iZCt1wILsVeuCX7D/2',
    true,
    false,
    '2090-01-01',
    0,
    NULL
),
(
    '22222222-2222-2222-2222-222222222222',
    '$2a$12$VRTzc/4.xoSeIcLNbw412e/BZbT7CkRGio8iZCt1wILsVeuCX7D/2',
    true,
    false,
    '2090-01-01',
    0,
    NULL
),
(
    '33333333-3333-3333-3333-333333333333',
    '$2a$12$VRTzc/4.xoSeIcLNbw412e/BZbT7CkRGio8iZCt1wILsVeuCX7D/2',
    true,
    false,
    '2090-01-01',
    0,
    NULL
)
ON CONFLICT DO NOTHING;


-- ------------------------------------------------------------
-- 3. PASSWORD HISTORY
-- id is generated automatically by the IDENTITY column
-- ------------------------------------------------------------

INSERT INTO auth.password_history (
    credentials,
    encoded_password,
    changed_at
)
SELECT
    seed.credentials,
    seed.encoded_password,
    NOW()
FROM (
    VALUES
        (
            '11111111-1111-1111-1111-111111111111'::uuid,
            '$2a$12$VRTzc/4.xoSeIcLNbw412e/BZbT7CkRGio8iZCt1wILsVeuCX7D/2'
        ),
        (
            '22222222-2222-2222-2222-222222222222'::uuid,
            '$2a$12$VRTzc/4.xoSeIcLNbw412e/BZbT7CkRGio8iZCt1wILsVeuCX7D/2'
        ),
        (
            '33333333-3333-3333-3333-333333333333'::uuid,
            '$2a$12$VRTzc/4.xoSeIcLNbw412e/BZbT7CkRGio8iZCt1wILsVeuCX7D/2'
        )
) AS seed(credentials, encoded_password)
WHERE NOT EXISTS (
    SELECT 1
    FROM auth.password_history ph
    WHERE ph.credentials = seed.credentials
        AND ph.encoded_password = seed.encoded_password
);


-- ------------------------------------------------------------
-- 4. ADMIN PROFILE
-- ------------------------------------------------------------

INSERT INTO people.admins (
    id,
    admin_code
)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    'ADMAB12CD34'
)
ON CONFLICT DO NOTHING;


-- ------------------------------------------------------------
-- 5. PROFESSOR PROFILES
-- ------------------------------------------------------------

INSERT INTO people.professors (
    id,
    professor_code
)
VALUES
(
    '22222222-2222-2222-2222-222222222222',
    'AB12CD34'
),
(
    '33333333-3333-3333-3333-333333333333',
    'EF56GH78'
)
ON CONFLICT DO NOTHING;
