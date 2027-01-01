-- ============================================================
-- V1029 (dev seed): Sanne de Vries (100020), a master's student from another country (V43)
--
-- No Italian tax code but a passport, a postcode with letters, and a bachelor's degree declared and not verified yet: she books no
-- exam until an administrator verifies it ("Titoli di altri atenei"). INGEGNERIA INFORMATICA MAGISTRALE, first year, first curriculum.
-- Password: UniJourney2026! Skipped when the id, username, identifier or register is taken, or the curriculum is missing.
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

DO $$
DECLARE
    v_account    uuid := '77777777-0000-4000-8000-000000000020';
    v_plan       uuid := '88888888-0000-4000-8000-000000000020';
    v_register   text := '100020';
    v_username   text := 'sanne.devries@unijourney.test';
    -- as PersonalIdEmbeddable makes it
    v_tax_code   text := 'EXT_' || upper(left(encode(sha256('PASSPORT NL NX4K7P2R1'), 'hex'), 12));
    v_enrolled   date := make_date(extract(year FROM CURRENT_DATE)::int - CASE WHEN extract(month FROM CURRENT_DATE) >= 10 THEN 0 ELSE 1 END, 10, 1);
    v_degree     uuid;
    v_curriculum uuid;
BEGIN
    SELECT dc.id, cu.id INTO v_degree, v_curriculum
    FROM academic.degree_courses dc
    JOIN academic.curricula cu ON cu.degree_course_id = dc.id
    WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE'
    ORDER BY cu.position LIMIT 1;
    IF v_curriculum IS NULL
       OR EXISTS (SELECT 1 FROM auth.users WHERE id = v_account
                     OR (deleted = false AND (username = v_username OR tax_code = v_tax_code)))
       OR EXISTS (SELECT 1 FROM people.students WHERE register = v_register) THEN
        RAISE NOTICE 'V1029: account, register or curriculum not available, student skipped';
        RETURN;
    END IF;

    INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, document_kind, document_country, document_number, phone,
                            street, city, country, zip_code, postal_code, deleted, created_at, updated_at, version)
    VALUES (v_account, v_username, 'Sanne', 'de Vries', '2003-08-22', v_tax_code, 'PASSPORT', 'NL', 'NX4K7P2R1', '+31612345678',
            'Oudegracht 120', 'Utrecht', 'NL', '00000', '3511 AW', false, v_enrolled, NOW(), 0);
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

    INSERT INTO people.external_degrees (account_id, university, title, country, awarded_on, grade, status, declared_at)
    VALUES (v_account, 'Universiteit Utrecht', 'Bachelor of Science in Informatica', 'NL', v_enrolled - 90, '7.8', 'DECLARED', v_enrolled);
END;
$$;
