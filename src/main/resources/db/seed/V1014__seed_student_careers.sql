-- ============================================================
-- V1014 (dev seed): careers (V20)
--
-- Giulia Rinaldi   (100011 -> 100012): bachelor INGEGNERIA INFORMATICA completed
--                  (110 e lode), now enrolled in INGEGNERIA INFORMATICA MAGISTRALE.
--                  Her bachelor booklet stays readable from the careers page.
-- Andrea Ferrara   (100013): every course of INGEGNERIA GESTIONALE passed, the degree
--                  not yet awarded -> the administrator sees "graduate".
-- Password: UniJourney2026! A student whose id, username, tax code or register is
-- taken is skipped as a whole. The helpers are CREATE OR REPLACE: Flyway runs the
-- migrations in one session, so the pg_temp functions of V1012/V1013 still exist.
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE OR REPLACE FUNCTION pg_temp.seed_student(
    p_id uuid, p_username text, p_first_name text, p_last_name text, p_dob date,
    p_tax_code text, p_phone text, p_street text, p_city text, p_zip_code text,
    p_register text, p_degree_course text, p_study_plan_id uuid
) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_degree_course_id uuid;
BEGIN
    SELECT id INTO v_degree_course_id FROM academic.degree_courses WHERE name = p_degree_course;

    IF v_degree_course_id IS NULL
       OR EXISTS (SELECT 1 FROM auth.users WHERE id = p_id
                     OR (deleted = false AND (username = p_username OR tax_code = p_tax_code)))
       OR EXISTS (SELECT 1 FROM people.students WHERE register = p_register)
       OR EXISTS (SELECT 1 FROM study.study_plans WHERE study_plan_id = p_study_plan_id) THEN
        RETURN;
    END IF;

    INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, phone,
                            street, city, country, zip_code, deleted, created_at, updated_at, version)
    VALUES (p_id, p_username, p_first_name, p_last_name, p_dob, p_tax_code, p_phone,
            p_street, p_city, 'Italy', p_zip_code, false, NOW(), NOW(), 0);

    INSERT INTO auth.user_roles (user_id, role) VALUES (p_id, 'STUDENT');

    INSERT INTO auth.credentials (user_id, password, enabled, locked, credentials_expiration_date,
                                  failed_login_attempts, last_failed_login)
    VALUES (p_id, crypt('UniJourney2026!', gen_salt('bf', 12)), true, false, '2090-01-01', 0, NULL);

    INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
    SELECT p_id, password, NOW() FROM auth.credentials WHERE user_id = p_id;

    INSERT INTO study.study_plans (study_plan_id, version, ordering) VALUES (p_study_plan_id, 0, 'ORD270');

    INSERT INTO study.study_plan_courses (study_plan_id, course_id)
    SELECT p_study_plan_id, c.id FROM academic.courses c WHERE c.degree_course_id = v_degree_course_id;

    INSERT INTO people.students (id, register, degree_course_id, study_plan_id)
    VALUES (p_id, p_register, v_degree_course_id, p_study_plan_id);
END;
$$;

-- course of a degree course, or NULL
CREATE OR REPLACE FUNCTION pg_temp.course(p_degree text, p_course text) RETURNS uuid LANGUAGE sql AS $$
    SELECT c.id
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = p_degree AND c.name = p_course;
$$;

-- the appeal of a course on a date, created on first use with the course's professor
CREATE OR REPLACE FUNCTION pg_temp.appeal(p_degree text, p_course text, p_date date) RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    v_course uuid := pg_temp.course(p_degree, p_course);
    v_appeal bigint;
BEGIN
    IF v_course IS NULL THEN
        RAISE NOTICE 'V1013: course % / % not found, skipped', p_degree, p_course;
        RETURN NULL;
    END IF;

    SELECT examination_appeal_id INTO v_appeal
    FROM academic.examination_appeals
    WHERE course_id = v_course AND date = p_date
    LIMIT 1;

    IF v_appeal IS NULL THEN
        INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
        SELECT c.id, p_date,
               CASE
                   WHEN extract(month FROM p_date) IN (1, 2)    THEN 'Appello ordinario - sessione invernale'
                   WHEN extract(month FROM p_date) IN (6, 7)    THEN 'Appello ordinario - sessione estiva'
                   WHEN extract(month FROM p_date) = 9          THEN 'Appello ordinario - sessione autunnale'
                   ELSE 'Appello straordinario'
               END,
               c.professor_code
        FROM academic.courses c
        WHERE c.id = v_course AND c.professor_code IS NOT NULL
        RETURNING examination_appeal_id INTO v_appeal;
    END IF;
    RETURN v_appeal;
END;
$$;

-- books the appeal for the student; NULL when the student or the appeal is missing
CREATE OR REPLACE FUNCTION pg_temp.book(p_register text, p_degree text, p_course text, p_date date) RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    v_appeal bigint;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM people.students WHERE register = p_register AND deleted = false) THEN
        RETURN NULL;
    END IF;
    v_appeal := pg_temp.appeal(p_degree, p_course, p_date);
    IF v_appeal IS NOT NULL THEN
        INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
        VALUES (v_appeal, p_register)
        ON CONFLICT DO NOTHING;
    END IF;
    RETURN v_appeal;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.outcome(
    p_appeal bigint, p_register text, p_present boolean, p_grade int, p_honors boolean, p_resolved boolean
) RETURNS void LANGUAGE sql AS $$
    INSERT INTO academic.examination_outcomes (accepted, examination_appeal_id, grade, graded, message, present, register, with_honors)
    SELECT p_resolved, p_appeal, p_grade, true, NULL, p_present, p_register, p_honors
    WHERE p_appeal IS NOT NULL
    ON CONFLICT (examination_appeal_id, register) DO NOTHING;
$$;

-- passed and accepted: resolved outcome + booklet entry
CREATE OR REPLACE FUNCTION pg_temp.passed(p_register text, p_degree text, p_course text, p_days_ago int, p_grade int, p_honors boolean)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_date   date := CURRENT_DATE - p_days_ago;
    v_appeal bigint := pg_temp.book(p_register, p_degree, p_course, v_date);
BEGIN
    IF v_appeal IS NULL THEN RETURN; END IF;
    PERFORM pg_temp.outcome(v_appeal, p_register, true, p_grade, p_honors, true);

    INSERT INTO academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                                       student_first_name, student_last_name, with_honors)
    SELECT gen_random_uuid(), c.id, c.name, v_date, p_grade, p_register, u.first_name, u.last_name, p_honors
    FROM academic.courses c
    JOIN people.students s ON s.register = p_register
    JOIN auth.users u ON u.id = s.account_id
    WHERE c.id = pg_temp.course(p_degree, p_course)
      AND NOT EXISTS (SELECT 1 FROM academic.examinations e WHERE e.register = p_register AND e.course_id = c.id);
END;
$$;

-- graded, waiting for the student to accept or refuse
CREATE OR REPLACE FUNCTION pg_temp.awaiting_decision(p_register text, p_degree text, p_course text, p_days_ago int, p_grade int, p_honors boolean)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.outcome(pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE - p_days_ago),
                           p_register, true, p_grade, p_honors, false);
$$;
-- exam taken, waiting for the professor's grade (no outcome yet)
CREATE OR REPLACE FUNCTION pg_temp.awaiting_grade(p_register text, p_degree text, p_course text, p_days_ago int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE - p_days_ago);
$$;
-- booked future appeal
CREATE OR REPLACE FUNCTION pg_temp.booked(p_register text, p_degree text, p_course text, p_days_ahead int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE + p_days_ahead);
$$;
-- future appeal nobody booked yet
CREATE OR REPLACE FUNCTION pg_temp.open_appeal(p_degree text, p_course text, p_days_ahead int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.appeal(p_degree, p_course, CURRENT_DATE + p_days_ahead);
$$;

-- every course of the career's plan passed, one appeal about every three weeks
-- before p_last_days_ago, with grades from a fixed sequence
CREATE OR REPLACE FUNCTION pg_temp.pass_whole_plan(p_register text, p_degree text, p_last_days_ago int)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_grades int[] := ARRAY[27, 30, 24, 28, 26, 29, 25, 30, 23, 28, 27, 26, 30, 29, 25];
    v_course record;
    v_index  int := 0;
    v_total  int;
BEGIN
    SELECT count(*) INTO v_total
    FROM study.study_plan_courses spc JOIN people.students s ON s.study_plan_id = spc.study_plan_id
    WHERE s.register = p_register;

    FOR v_course IN
        SELECT c.name
        FROM people.students s
        JOIN study.study_plan_courses spc ON spc.study_plan_id = s.study_plan_id
        JOIN academic.courses c ON c.id = spc.course_id
        WHERE s.register = p_register
        ORDER BY c.year_of_study, c.name
    LOOP
        PERFORM pg_temp.passed(p_register, p_degree, v_course.name,
                               p_last_days_ago + (v_total - 1 - v_index) * 21,
                               v_grades[1 + v_index % array_length(v_grades, 1)],
                               v_grades[1 + v_index % array_length(v_grades, 1)] = 30 AND v_index % 4 = 1);
        v_index := v_index + 1;
    END LOOP;
END;
$$;


-- ------------------------------------------------------------
-- GIULIA RINALDI: bachelor completed, master in progress
-- ------------------------------------------------------------

SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000011', 'giulia.rinaldi@unijourney.test',
    'Giulia', 'Rinaldi', '2002-10-08', 'RNLGLI02R48L736J', '+393409990011',
    'Via Garibaldi 31', 'Venezia', '30122', '100011', 'INGEGNERIA INFORMATICA', '88888888-0000-4000-8000-000000000011');

SELECT pg_temp.pass_whole_plan('100011', 'INGEGNERIA INFORMATICA', 130);

UPDATE people.students
SET status = 'GRADUATED', graduated_on = CURRENT_DATE - 120, final_grade = 110, final_honors = true,
    is_current = false, enrolled_on = CURRENT_DATE - 1250
WHERE register = '100011' AND status = 'ACTIVE'
  AND NOT EXISTS (SELECT 1 FROM people.students WHERE register = '100012');

DO $$
DECLARE
    v_account uuid := '77777777-0000-4000-8000-000000000011';
    v_plan    uuid := '88888888-0000-4000-8000-000000000012';
    v_master  uuid;
BEGIN
    SELECT id INTO v_master FROM academic.degree_courses WHERE name = 'INGEGNERIA INFORMATICA MAGISTRALE';
    IF v_master IS NULL
       OR NOT EXISTS (SELECT 1 FROM people.students WHERE register = '100011' AND account_id = v_account AND status = 'GRADUATED')
       OR EXISTS (SELECT 1 FROM people.students WHERE register = '100012')
       OR EXISTS (SELECT 1 FROM study.study_plans WHERE study_plan_id = v_plan) THEN
        RETURN;
    END IF;

    INSERT INTO study.study_plans (study_plan_id, version, ordering) VALUES (v_plan, 0, 'ORD270');
    INSERT INTO study.study_plan_courses (study_plan_id, course_id)
    SELECT v_plan, c.id FROM academic.courses c WHERE c.degree_course_id = v_master;

    INSERT INTO people.students (id, account_id, register, degree_course_id, study_plan_id, status, is_current, enrolled_on)
    VALUES ('99999999-0000-4000-8000-000000000012', v_account, '100012', v_master, v_plan, 'ACTIVE', true, CURRENT_DATE - 100);
END;
$$;

SELECT pg_temp.passed('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'machine learning e deep learning', 40, 29, false);
SELECT pg_temp.passed('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'algoritmi avanzati', 25, 30, true);
SELECT pg_temp.awaiting_decision('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'sistemi informativi distribuiti', 3, 26, false);
SELECT pg_temp.booked('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'cloud e edge computing', 9);
SELECT pg_temp.open_appeal('INGEGNERIA INFORMATICA MAGISTRALE', 'internet of things avanzato', 18);


-- ------------------------------------------------------------
-- ANDREA FERRARA: every course passed, degree to award
-- ------------------------------------------------------------

SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000012', 'andrea.ferrara@unijourney.test',
    'Andrea', 'Ferrara', '2003-02-19', 'FRRNDR03B19D969K', '+393479990012',
    'Via XX Settembre 5', 'Genova', '16121', '100013', 'INGEGNERIA GESTIONALE', '88888888-0000-4000-8000-000000000013');

SELECT pg_temp.pass_whole_plan('100013', 'INGEGNERIA GESTIONALE', 15);


-- ------------------------------------------------------------
-- ENROLLMENT DATES
-- Careers created by the seeds are enrolled "today" (V20 default, or the account's
-- creation): move them before their first exam.
-- ------------------------------------------------------------

UPDATE people.students s
SET enrolled_on = first_exam.date - 30
FROM (
    SELECT r.register, min(a.date) AS date
    FROM academic.examination_appeal_registers r
    JOIN academic.examination_appeals a USING (examination_appeal_id)
    GROUP BY r.register
) first_exam
WHERE first_exam.register = s.register
  AND first_exam.date - 30 < s.enrolled_on
  AND (s.graduated_on IS NULL OR first_exam.date - 30 <= s.graduated_on);
