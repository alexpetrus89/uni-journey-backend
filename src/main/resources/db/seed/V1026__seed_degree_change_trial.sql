-- ============================================================
-- V1026 (dev seed): what it takes to try a change of degree course
--
-- 1. Every degree course has a professor who evaluates the requests: V1025 entrusted four of them only, so a student
--    found one or two destinations. The professor is the one who teaches the most CFU there.
-- 2. Nadia Greco (100017), INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE, second year, curriculum "Sistemi e Applicazioni
--    Informatiche": the first-year exams are in the booklet and no grade waits for an answer, so she can ask, be
--    accepted and confirm. Most of those exams exist in INGEGNERIA GESTIONALE too.
--    Password: UniJourney2026! Skipped when the id, username, tax code or register is taken.
-- ============================================================

INSERT INTO people.professor_duties (degree_course_id, duty, professor_id)
SELECT DISTINCT ON (dc.id) dc.id, 'DEGREE_CHANGES', p.id
FROM academic.degree_courses dc
JOIN academic.courses c ON c.degree_course_id = dc.id
JOIN people.professors p ON p.professor_code = c.professor_code AND p.deleted = false
WHERE NOT EXISTS (SELECT 1 FROM people.professor_duties d WHERE d.degree_course_id = dc.id AND d.duty = 'DEGREE_CHANGES')
GROUP BY dc.id, p.id, p.professor_code
ORDER BY dc.id, sum(c.cfu) DESC, p.professor_code
ON CONFLICT DO NOTHING;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- one row per exam taken; module NULL for an ordinary course; month and day in the first academic year
CREATE TEMP TABLE s26_exam (course text, module text, month int, day int, grade int, honors boolean) ON COMMIT DROP;
INSERT INTO s26_exam VALUES
    ('geometria e algebra', NULL, 2, 4, 27, false),
    ('analisi matematica', 'analisi 1', 2, 18, 25, false),
    ('fisica generale', 'modulo A', 2, 25, 26, false),
    ('analisi matematica', 'analisi 2', 6, 17, 27, false),
    ('informatica per l''ingegneria', NULL, 6, 24, 30, true),
    ('chimica', NULL, 7, 8, 24, false),
    ('fisica generale', 'modulo B', 7, 20, 28, false),
    ('economia e organizzazione aziendale', NULL, 9, 9, 29, false);

DO $$
DECLARE
    v_account    uuid := '77777777-0000-4000-8000-000000000017';
    v_plan       uuid := '88888888-0000-4000-8000-000000000017';
    v_register   text := '100017';
    v_username   text := 'nadia.greco@unijourney.test';
    v_tax_code   text := 'GRCNDA05D55A662X';
    -- 1 October of the last academic year: the student is now in the second
    v_year       int := extract(year FROM CURRENT_DATE)::int - CASE WHEN extract(month FROM CURRENT_DATE) >= 10 THEN 1 ELSE 2 END;
    v_enrolled   date := make_date(v_year, 10, 1);
    v_degree     uuid;
    v_curriculum uuid;
    v_exam       record;
    v_appeal     bigint;
BEGIN
    SELECT dc.id, cu.id INTO v_degree, v_curriculum
    FROM academic.degree_courses dc
    JOIN academic.curricula cu ON cu.degree_course_id = dc.id AND cu.name = 'Sistemi e Applicazioni Informatiche'
    WHERE dc.name = 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE';
    IF v_curriculum IS NULL
       OR EXISTS (SELECT 1 FROM auth.users WHERE id = v_account
                     OR (deleted = false AND (username = v_username OR tax_code = v_tax_code)))
       OR EXISTS (SELECT 1 FROM people.students WHERE register = v_register) THEN
        RAISE NOTICE 'V1026: account, register or curriculum not available, student skipped';
        RETURN;
    END IF;

    INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, phone,
                            street, city, country, zip_code, deleted, created_at, updated_at, version)
    VALUES (v_account, v_username, 'Nadia', 'Greco', '2005-04-15', v_tax_code, '+393479990017',
            'Via Giulio Petroni 15', 'Bari', 'Italy', '70124', false, v_enrolled, NOW(), 0);
    INSERT INTO auth.user_roles (user_id, role) VALUES (v_account, 'STUDENT');
    INSERT INTO auth.credentials (user_id, password, enabled, locked, credentials_expiration_date,
                                  failed_login_attempts, last_failed_login)
    VALUES (v_account, crypt('UniJourney2026!', gen_salt('bf', 12)), true, false, '2090-01-01', 0, NULL);
    INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
    SELECT user_id, password, NOW() FROM auth.credentials WHERE user_id = v_account;

    -- the plan, copied from the curriculum as the application does; its electives are still to choose
    INSERT INTO study.study_plans (study_plan_id, version, ordering, curriculum)
    SELECT v_plan, 0, 'ORD270', name FROM academic.curricula WHERE id = v_curriculum;
    INSERT INTO study.study_plan_courses (study_plan_id, course_id)
    SELECT v_plan, course_id FROM academic.curriculum_courses WHERE curriculum_id = v_curriculum;
    INSERT INTO study.study_plan_placements (study_plan_id, course_id, year_of_study)
    SELECT v_plan, course_id, year_of_study FROM academic.curriculum_courses
    WHERE curriculum_id = v_curriculum AND year_of_study IS NOT NULL;
    INSERT INTO study.study_plan_slots (id, study_plan_id, position, year_of_study, semester, cfu)
    SELECT gen_random_uuid(), v_plan, position, year_of_study, semester, cfu
    FROM academic.curriculum_slots WHERE curriculum_id = v_curriculum;
    INSERT INTO study.study_plan_slot_options (slot_id, course_id)
    SELECT mine.id, o.course_id
    FROM study.study_plan_slots mine
    JOIN academic.curriculum_slots s ON s.curriculum_id = v_curriculum AND s.position = mine.position
    JOIN academic.curriculum_slot_options o ON o.slot_id = s.id
    WHERE mine.study_plan_id = v_plan;

    INSERT INTO people.students (id, account_id, register, degree_course_id, study_plan_id, status, is_current, enrolled_on)
    VALUES (v_account, v_account, v_register, v_degree, v_plan, 'ACTIVE', true, v_enrolled);

    -- appeals, bookings, accepted outcomes and module results
    FOR v_exam IN
        SELECT e.module, e.grade, e.honors, make_date(v_year + 1, e.month, e.day) AS date, c.id AS course_id, m.id AS module_id, m.cfu,
               CASE WHEN e.module IS NULL THEN c.professor_code ELSE m.professor_code END AS professor
        FROM s26_exam e
        JOIN academic.courses c ON c.degree_course_id = v_degree AND c.name = e.course
        LEFT JOIN academic.course_modules m ON m.course_id = c.id AND m.name = e.module
        ORDER BY e.month, e.day
    LOOP
        IF v_exam.professor IS NOT NULL THEN
            INSERT INTO academic.examination_appeals (course_id, module_id, date, description, professor_unique_code)
            VALUES (v_exam.course_id, v_exam.module_id, v_exam.date,
                    CASE extract(month FROM v_exam.date)
                        WHEN 2 THEN 'Appello ordinario - sessione invernale'
                        WHEN 9 THEN 'Appello ordinario - sessione autunnale'
                        ELSE 'Appello ordinario - sessione estiva'
                    END, v_exam.professor)
            RETURNING examination_appeal_id INTO v_appeal;
            INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register) VALUES (v_appeal, v_register);
            INSERT INTO academic.examination_outcomes (accepted, examination_appeal_id, grade, graded, message, present, register, with_honors)
            VALUES (true, v_appeal, v_exam.grade, true, NULL, true, v_register, v_exam.honors);
        END IF;
        IF v_exam.module_id IS NOT NULL THEN
            INSERT INTO academic.module_results (id, register, course_id, module_id, module_name_snapshot, cfu, grade,
                                                 with_honors, result_date, academic_year, examination_id)
            VALUES (gen_random_uuid(), v_register, v_exam.course_id, v_exam.module_id, v_exam.module, v_exam.cfu,
                    v_exam.grade, v_exam.honors, v_exam.date, v_year, NULL);
        END IF;
    END LOOP;

    -- booklet: one entry per course (an integrated one: weighted grade, rounded half up)
    INSERT INTO academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                                       student_first_name, student_last_name, with_honors)
    SELECT gen_random_uuid(), c.id, c.name, max(make_date(v_year + 1, e.month, e.day)),
           round(sum(e.grade * coalesce(m.cfu, 1))::numeric / sum(coalesce(m.cfu, 1)))::int,
           v_register, 'Nadia', 'Greco', bool_and(e.honors)
    FROM s26_exam e
    JOIN academic.courses c ON c.degree_course_id = v_degree AND c.name = e.course
    LEFT JOIN academic.course_modules m ON m.course_id = c.id AND m.name = e.module
    GROUP BY c.id, c.name;

    UPDATE academic.module_results r
    SET examination_id = x.id
    FROM academic.examinations x
    WHERE x.register = r.register AND x.course_id = r.course_id AND r.register = v_register;
END;
$$;
