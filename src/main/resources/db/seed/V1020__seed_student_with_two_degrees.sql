-- ============================================================
-- V1020 (dev seed): Dave Gahan, one step from the second degree
--
--   100014  INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE, graduated on 2024-10-15 (104/110)
--   100015  INGEGNERIA INFORMATICA MAGISTRALE, every course passed, degree not yet awarded:
--           the administrator awards it, then the account holds two closed careers.
--
-- The dates are fixed, in the exam sessions of the academic years 2021/2022 to 2026/2027 (the
-- other seeds count back from today). Modules of an integrated course are passed in the same
-- academic year; the course takes the date of the last one and the CFU-weighted grade.
-- Password: UniJourney2026! The whole seed is skipped when the id, username, tax code or a
-- register is taken, or a degree course is missing.
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- one row per exam taken; module NULL for an ordinary course
CREATE TEMP TABLE s20_exam (register text, course text, module text, date date, grade int, honors boolean) ON COMMIT DROP;
INSERT INTO s20_exam VALUES
    ('100014', 'informatica per l''ingegneria', NULL, '2022-01-24', 29, false),
    ('100014', 'analisi matematica', 'analisi 1', '2022-02-10', 25, false),
    ('100014', 'geometria e algebra', NULL, '2022-02-22', 26, false),
    ('100014', 'analisi matematica', 'analisi 2', '2022-06-16', 27, false),
    ('100014', 'chimica', NULL, '2022-06-28', 24, false),
    ('100014', 'fisica generale', 'modulo A', '2022-07-07', 25, false),
    ('100014', 'fisica generale', 'modulo B', '2022-07-21', 26, false),
    ('100014', 'economia e organizzazione aziendale', NULL, '2022-09-08', 28, false),
    ('100014', 'basi di dati', NULL, '2022-09-19', 30, true),
    ('100014', 'calcolo numerico', NULL, '2023-01-19', 27, false),
    ('100014', 'sistemi operativi', 'fondamenti dei sistemi operativi', '2023-02-02', 29, false),
    ('100014', 'laboratorio di programmazione', 'modulo I', '2023-02-16', 30, false),
    ('100014', 'fondamenti di automatica', 'analisi di sistemi di controllo', '2023-02-27', 26, false),
    ('100014', 'sistemi operativi', 'sistemi operativi mobili ed embedded', '2023-06-13', 28, false),
    ('100014', 'laboratorio di programmazione', 'modulo II', '2023-06-26', 30, false),
    ('100014', 'fondamenti di automatica', 'progettazione di sistemi di controllo', '2023-07-06', 27, false),
    ('100014', 'elettrotecnica', NULL, '2023-07-19', 24, false),
    ('100014', 'metodi della fisica quantistica per l''ingegneria informatica', NULL, '2023-09-07', 26, false),
    ('100014', 'fondamenti di elettronica', NULL, '2023-09-20', 25, false),
    ('100014', 'fondamenti di telecomunicazioni', NULL, '2024-01-18', 27, false),
    ('100014', 'calcolatori elettronici', NULL, '2024-01-30', 30, true),
    ('100014', 'ingegneria del software e fondamenti web', 'ingegneria del software', '2024-02-14', 30, false),
    ('100014', 'fondamenti della misurazione', NULL, '2024-02-26', 28, false),
    ('100014', 'ingegneria del software e fondamenti web', 'fondamenti del web', '2024-06-12', 29, false),
    ('100014', 'controllo digitale', NULL, '2024-06-25', 27, false),
    ('100014', 'reti di telecomunicazioni', NULL, '2024-07-09', 28, false),
    ('100014', 'automazione industriale', NULL, '2024-07-22', 29, false),
    ('100014', 'meccanica applicata', NULL, '2024-09-10', 26, false),
    ('100014', 'prova finale', NULL, '2024-10-14', 30, false),
    ('100015', 'statistical and mathematical methods for artificial intelligence', NULL, '2025-01-21', 28, false),
    ('100015', 'formal languages and compilers', NULL, '2025-02-05', 30, false),
    ('100015', 'foundations of machine learning', NULL, '2025-02-19', 30, true),
    ('100015', 'computer vision', 'image processing', '2025-02-27', 29, false),
    ('100015', 'computer vision', 'artificial vision', '2025-06-17', 30, false),
    ('100015', 'deep learning', NULL, '2025-06-30', 30, true),
    ('100015', 'agent-based artificial intelligence', NULL, '2025-07-10', 29, false),
    ('100015', 'digital business', NULL, '2025-07-23', 28, false),
    ('100015', 'internet of things', NULL, '2025-09-09', 27, false),
    ('100015', 'satellite systems for remote sensing and geolocation', NULL, '2025-09-22', 26, false),
    ('100015', 'information retrieval and personalization', NULL, '2026-01-22', 30, false),
    ('100015', 'ambient intelligence', 'cyberphysical systems', '2026-02-04', 28, false),
    ('100015', 'cryptography', NULL, '2026-02-18', 27, false),
    ('100015', 'ambient intelligence', 'web intelligence', '2026-06-11', 30, false),
    ('100015', 'information systems design and big data', NULL, '2026-06-29', 29, false),
    ('100015', 'tirocinio', NULL, '2026-10-30', 30, false),
    ('100015', 'prova finale', NULL, '2026-12-17', 30, true);

DO $$
DECLARE
    v_account       uuid := '77777777-0000-4000-8000-000000000014';
    v_master_career uuid := '99999999-0000-4000-8000-000000000015';
    v_bachelor_plan uuid := '88888888-0000-4000-8000-000000000014';
    v_master_plan   uuid := '88888888-0000-4000-8000-000000000015';
    v_username      text := 'dave.gahan@unijourney.test';
    v_tax_code      text := 'GHNDVA02E09Z114T';
    v_bachelor      uuid;
    v_master        uuid;
    v_exam          record;
    v_appeal        bigint;
BEGIN
    SELECT id INTO v_bachelor FROM academic.degree_courses WHERE name = 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE';
    SELECT id INTO v_master FROM academic.degree_courses WHERE name = 'INGEGNERIA INFORMATICA MAGISTRALE';
    IF v_bachelor IS NULL OR v_master IS NULL
       OR EXISTS (SELECT 1 FROM auth.users WHERE id = v_account
                     OR (deleted = false AND (username = v_username OR tax_code = v_tax_code)))
       OR EXISTS (SELECT 1 FROM people.students WHERE register IN ('100014', '100015')) THEN
        RAISE NOTICE 'V1020: account, register or degree course not available, skipped';
        RETURN;
    END IF;

    -- account
    INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, phone,
                            street, city, country, zip_code, deleted, created_at, updated_at, version)
    VALUES (v_account, v_username, 'Dave', 'Gahan', '2002-05-09', v_tax_code, '+393479990014',
            'Via Edoardo Orabona 4', 'Bari', 'Italy', '70125', false, '2021-09-13', NOW(), 0);
    INSERT INTO auth.user_roles (user_id, role) VALUES (v_account, 'STUDENT');
    INSERT INTO auth.credentials (user_id, password, enabled, locked, credentials_expiration_date,
                                  failed_login_attempts, last_failed_login)
    VALUES (v_account, crypt('UniJourney2026!', gen_salt('bf', 12)), true, false, '2090-01-01', 0, NULL);
    INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
    SELECT user_id, password, NOW() FROM auth.credentials WHERE user_id = v_account;

    -- careers, each with the whole degree course as study plan
    INSERT INTO study.study_plans (study_plan_id, version, ordering)
    VALUES (v_bachelor_plan, 0, 'ORD270'), (v_master_plan, 0, 'ORD270');
    INSERT INTO study.study_plan_courses (study_plan_id, course_id)
    SELECT CASE degree_course_id WHEN v_bachelor THEN v_bachelor_plan ELSE v_master_plan END, id
    FROM academic.courses WHERE degree_course_id IN (v_bachelor, v_master);

    INSERT INTO people.students (id, account_id, register, degree_course_id, study_plan_id, status, is_current,
                                 enrolled_on, graduated_on, final_grade, final_honors)
    VALUES (v_account, v_account, '100014', v_bachelor, v_bachelor_plan, 'GRADUATED', false,
            '2021-09-13', '2024-10-15', 104, false),
           (v_master_career, v_account, '100015', v_master, v_master_plan, 'ACTIVE', true,
            '2024-10-28', NULL, NULL, false);

    -- appeals, bookings, outcomes and module results
    FOR v_exam IN
        SELECT e.*, c.id AS course_id, m.id AS module_id, m.cfu,
               CASE WHEN e.module IS NULL THEN c.professor_code ELSE m.professor_code END AS professor
        FROM s20_exam e
        JOIN people.students s ON s.register = e.register
        JOIN academic.courses c ON c.degree_course_id = s.degree_course_id AND c.name = e.course
        LEFT JOIN academic.course_modules m ON m.course_id = c.id AND m.name = e.module
        ORDER BY e.date
    LOOP
        IF v_exam.professor IS NOT NULL THEN
            INSERT INTO academic.examination_appeals (course_id, module_id, date, description, professor_unique_code)
            VALUES (v_exam.course_id, v_exam.module_id, v_exam.date,
                    CASE
                        WHEN extract(month FROM v_exam.date) IN (1, 2) THEN 'Appello ordinario - sessione invernale'
                        WHEN extract(month FROM v_exam.date) IN (6, 7) THEN 'Appello ordinario - sessione estiva'
                        WHEN extract(month FROM v_exam.date) = 9       THEN 'Appello ordinario - sessione autunnale'
                        ELSE 'Appello straordinario'
                    END, v_exam.professor)
            RETURNING examination_appeal_id INTO v_appeal;
            INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
            VALUES (v_appeal, v_exam.register);
            INSERT INTO academic.examination_outcomes (accepted, examination_appeal_id, grade, graded, message, present, register, with_honors)
            VALUES (true, v_appeal, v_exam.grade, true, NULL, true, v_exam.register, v_exam.honors);
        END IF;

        IF v_exam.module_id IS NOT NULL THEN
            INSERT INTO academic.module_results (id, register, course_id, module_id, module_name_snapshot, cfu, grade,
                                                 with_honors, result_date, academic_year, examination_id)
            VALUES (gen_random_uuid(), v_exam.register, v_exam.course_id, v_exam.module_id, v_exam.module, v_exam.cfu,
                    v_exam.grade, v_exam.honors, v_exam.date,
                    extract(year FROM v_exam.date - interval '8 months')::int, NULL);
        END IF;
    END LOOP;

    -- booklet: one entry per course (an integrated one: weighted grade, rounded half up)
    INSERT INTO academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                                       student_first_name, student_last_name, with_honors)
    SELECT gen_random_uuid(), c.id, c.name, max(e.date),
           round(sum(e.grade * coalesce(m.cfu, 1))::numeric / sum(coalesce(m.cfu, 1)))::int,
           e.register, 'Dave', 'Gahan', bool_and(e.honors)
    FROM s20_exam e
    JOIN people.students s ON s.register = e.register
    JOIN academic.courses c ON c.degree_course_id = s.degree_course_id AND c.name = e.course
    LEFT JOIN academic.course_modules m ON m.course_id = c.id AND m.name = e.module
    GROUP BY e.register, c.id, c.name;

    UPDATE academic.module_results r
    SET examination_id = x.id
    FROM academic.examinations x
    WHERE x.register = r.register AND x.course_id = r.course_id AND r.register IN ('100014', '100015');
END;
$$;
