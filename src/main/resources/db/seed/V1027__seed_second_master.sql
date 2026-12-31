-- ============================================================
-- V1027 (dev seed): Marta Leone, ready for a second master, and who evaluates the credits already earned (V38, V39)
--
--   100018  INGEGNERIA DELLE TELECOMUNICAZIONI, graduated on 2023-10-12
--   100019  INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE, graduated on 2025-12-16
--
-- INGEGNERIA ELETTRONICA MAGISTRALE has "elaborazione avanzata dei segnali" too: enrolling there opens the file by itself. The
-- booklets have no appeals behind them: nobody looks at them here. Password: UniJourney2026! The student is skipped when the id, the
-- username, the tax code or a register is taken, or a degree course is missing.
--
-- Every master gets a professor for the credits already earned: the one who teaches the most courses there.
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO people.professor_duties (degree_course_id, duty, professor_id)
SELECT DISTINCT ON (dc.id) dc.id, 'CREDIT_RECOGNITIONS', p.id
FROM academic.degree_courses dc
JOIN academic.courses c ON c.degree_course_id = dc.id
JOIN people.professors p ON p.professor_code = c.professor_code AND NOT p.deleted
WHERE dc.graduation_class = 'MASTER'
GROUP BY dc.id, p.id, p.professor_code
ORDER BY dc.id, count(*) DESC, p.professor_code
ON CONFLICT DO NOTHING;

DO $$
DECLARE
    v_account       uuid := '77777777-0000-4000-8000-000000000018';
    v_master_career uuid := '99999999-0000-4000-8000-000000000019';
    v_bachelor_plan uuid := '88888888-0000-4000-8000-000000000018';
    v_master_plan   uuid := '88888888-0000-4000-8000-000000000019';
    v_username      text := 'marta.leone@unijourney.test';
    v_tax_code      text := 'LNEMRT01H52A662Q';
    v_bachelor      uuid;
    v_master        uuid;
BEGIN
    SELECT id INTO v_bachelor FROM academic.degree_courses WHERE name = 'INGEGNERIA DELLE TELECOMUNICAZIONI';
    SELECT id INTO v_master FROM academic.degree_courses WHERE name = 'INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE';
    IF v_bachelor IS NULL OR v_master IS NULL
       OR EXISTS (SELECT 1 FROM auth.users WHERE id = v_account
                     OR (deleted = false AND (username = v_username OR tax_code = v_tax_code)))
       OR EXISTS (SELECT 1 FROM people.students WHERE register IN ('100018', '100019')) THEN
        RAISE NOTICE 'V1027: account, register or degree course not available, skipped';
        RETURN;
    END IF;

    -- account
    INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, phone,
                            street, city, country, zip_code, deleted, created_at, updated_at, version)
    VALUES (v_account, v_username, 'Marta', 'Leone', '2001-06-12', v_tax_code, '+393479990018',
            'Via Amendola 126', 'Bari', 'Italy', '70126', false, '2020-09-14', NOW(), 0);
    INSERT INTO auth.user_roles (user_id, role) VALUES (v_account, 'STUDENT');
    INSERT INTO auth.credentials (user_id, password, enabled, locked, credentials_expiration_date,
                                  failed_login_attempts, last_failed_login)
    VALUES (v_account, crypt('UniJourney2026!', gen_salt('bf', 12)), true, false, '2090-01-01', 0, NULL);
    INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
    SELECT user_id, password, NOW() FROM auth.credentials WHERE user_id = v_account;

    -- two finished careers, each with the whole degree course as study plan
    INSERT INTO study.study_plans (study_plan_id, version, ordering)
    VALUES (v_bachelor_plan, 0, 'ORD270'), (v_master_plan, 0, 'ORD270');
    INSERT INTO study.study_plan_courses (study_plan_id, course_id)
    SELECT CASE degree_course_id WHEN v_bachelor THEN v_bachelor_plan ELSE v_master_plan END, id
    FROM academic.courses WHERE degree_course_id IN (v_bachelor, v_master);
    INSERT INTO people.students (id, account_id, register, degree_course_id, study_plan_id, status, is_current,
                                 enrolled_on, graduated_on, final_grade, final_honors)
    VALUES (v_account, v_account, '100018', v_bachelor, v_bachelor_plan, 'GRADUATED', false,
            '2020-09-14', '2023-10-12', 102, false),
           (v_master_career, v_account, '100019', v_master, v_master_plan, 'GRADUATED', true,
            '2023-10-23', '2025-12-16', 108, false);

    -- booklets: the exams of a year one after the other from January, the internship and the final exam at the end
    INSERT INTO academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                                       student_first_name, student_last_name, with_honors)
    SELECT gen_random_uuid(), e.id, e.name,
           CASE e.activity
               WHEN 'FINAL_EXAM' THEN e.graduated_on - 1
               WHEN 'INTERNSHIP' THEN e.graduated_on - 14
               ELSE make_date(extract(year FROM e.enrolled_on)::int + e.year_of_study, 1, 20) + (e.n * 20)::int
           END,
           24 + (e.n * 5 % 7)::int, e.register, 'Marta', 'Leone', false
    FROM (
        SELECT c.*, s.register, s.enrolled_on, s.graduated_on,
               row_number() OVER (PARTITION BY c.degree_course_id, c.year_of_study ORDER BY c.semester, c.name) AS n
        FROM academic.courses c
        JOIN people.students s ON s.degree_course_id = c.degree_course_id AND s.register IN ('100018', '100019')
    ) e;
END;
$$;
