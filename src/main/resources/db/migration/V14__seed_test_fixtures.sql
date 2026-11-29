-- ============================================================
-- V14: Test fixtures for manual QA of the three roles
--
-- 1) Gives every already-seeded account (admin, 2 professors,
--    2 students) a KNOWN password, since the bcrypt hash seeded
--    by V10/V11 had no documented plaintext anywhere in the repo.
-- 2) Seeds examination appeals (available + booked), outcomes
--    (passed + failed) and the resulting booklet entries, so the
--    student/professor/admin exam flows all have real data to
--    exercise.
--
-- Test password for ALL accounts below: UniJourney2026!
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
    '11111111-1111-1111-1111-111111111111', -- anacleto@gmail.com    (ADMIN)
    '22222222-2222-2222-2222-222222222222', -- prof.bianchi          (PROFESSOR)
    '33333333-3333-3333-3333-333333333333', -- prof.verdi            (PROFESSOR)
    '44444444-4444-4444-4444-444444444444', -- alexpetruzzi89@gmail.com (STUDENT)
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


-- ------------------------------------------------------------
-- 2. BRANT BJORK (register 100001, INGEGNERIA GESTIONALE MAGISTRALE)
-- ------------------------------------------------------------

-- Appeal available (not booked by anyone) -> GET /examination-appeal/available
INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
SELECT c.id, DATE '2026-12-22', 'Appello ordinario - sessione invernale', c.professor_code
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'project management avanzato';

-- Appeal booked, outcome not yet registered -> GET /examination-appeal/booked (pending grade)
WITH new_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-12-10', 'Appello ordinario - sessione invernale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'big data analytics'
    RETURNING examination_appeal_id
)
INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
SELECT examination_appeal_id, '100001' FROM new_appeal;

-- Past appeal, booked and PASSED (with honors) -> outcome + booklet entry
WITH past_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-11-05', 'Appello straordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'supply chain management avanzato'
    RETURNING examination_appeal_id
), past_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100001' FROM past_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT true, examination_appeal_id, 30, true, 'Prova eccellente, piena padronanza della materia.', true, register, true
FROM past_register;

INSERT INTO academic.examinations (
    id, course_id, course_name_snapshot, examination_date, grade, register,
    student_first_name, student_last_name, with_honors
)
SELECT gen_random_uuid(), c.id, c.name, DATE '2026-11-05', 30, '100001', 'Brant', 'Bjork', true
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'supply chain management avanzato';

-- Past appeal, booked and FAILED -> outcome only, no booklet entry
WITH failed_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-10-20', 'Appello ordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'industria 4.0 e fabbrica digitale'
    RETURNING examination_appeal_id
), failed_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100001' FROM failed_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT false, examination_appeal_id, 16, true, 'Voto insufficiente, esame da ripetere.', true, register, false
FROM failed_register;


-- ------------------------------------------------------------
-- 3. SOFIA ROMANO (register 100002, INGEGNERIA INFORMATICA MAGISTRALE)
-- ------------------------------------------------------------

-- Appeal available (not booked by anyone)
INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
SELECT c.id, DATE '2026-12-19', 'Appello ordinario - sessione invernale', c.professor_code
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'cybersecurity avanzata';

-- Appeal booked, outcome not yet registered (pending grade)
WITH new_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-12-12', 'Appello ordinario - sessione invernale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'machine learning e deep learning'
    RETURNING examination_appeal_id
)
INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
SELECT examination_appeal_id, '100002' FROM new_appeal;

-- Past appeal, booked and PASSED -> outcome + booklet entry
WITH past_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-11-10', 'Appello straordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'basi di dati avanzate'
    RETURNING examination_appeal_id
), past_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100002' FROM past_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT true, examination_appeal_id, 28, true, 'Ottima prova, buona padronanza degli argomenti.', true, register, false
FROM past_register;

INSERT INTO academic.examinations (
    id, course_id, course_name_snapshot, examination_date, grade, register,
    student_first_name, student_last_name, with_honors
)
SELECT gen_random_uuid(), c.id, c.name, DATE '2026-11-10', 28, '100002', 'Sofia', 'Romano', false
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'basi di dati avanzate';

-- Past appeal, booked and FAILED -> outcome only, no booklet entry
WITH failed_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-10-25', 'Appello ordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'cloud e edge computing'
    RETURNING examination_appeal_id
), failed_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100002' FROM failed_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT false, examination_appeal_id, 15, true, 'Preparazione insufficiente, esame da ripetere.', true, register, false
FROM failed_register;
