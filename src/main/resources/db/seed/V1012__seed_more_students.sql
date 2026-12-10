-- ============================================================
-- V1012 (dev seed): more students
--
-- Eight students, bachelor and master, each with the initial study plan of
-- the degree course (all its courses, as StudentProfileService.enroll does).
-- Their exams are in V1013. Password of every account: UniJourney2026!
-- A student is skipped as a whole when its id, username, tax code or
-- register is already taken.
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE FUNCTION pg_temp.seed_student(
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

-- Bachelor, 3rd year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000003', 'luca.moretti@unijourney.test',
    'Luca', 'Moretti', '2004-05-12', 'MRTLCU04E12F205A', '+393331112233',
    'Via Padova 21', 'Milano', '20127', '100003', 'INGEGNERIA INFORMATICA', '88888888-0000-4000-8000-000000000003');

-- Bachelor, 2nd year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000004', 'giorgia.conti@unijourney.test',
    'Giorgia', 'Conti', '2005-01-28', 'CNTGRG05A68L219B', '+393402223344',
    'Via Nizza 150', 'Torino', '10126', '100004', 'INGEGNERIA GESTIONALE', '88888888-0000-4000-8000-000000000004');

-- Bachelor, 1st year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000005', 'matteo.galli@unijourney.test',
    'Matteo', 'Galli', '2006-09-07', 'GLLMTT06P07A794C', '+393473334455',
    'Via Broseta 9', 'Bergamo', '24128', '100005', 'INGEGNERIA MECCANICA', '88888888-0000-4000-8000-000000000005');

-- Bachelor, 3rd year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000006', 'francesca.lombardi@unijourney.test',
    'Francesca', 'Lombardi', '2003-11-19', 'LMBFNC03S59H501D', '+393284445566',
    'Via Tiburtina 88', 'Roma', '00185', '100006', 'INGEGNERIA CIVILE', '88888888-0000-4000-8000-000000000006');

-- Bachelor, 2nd year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000007', 'alessio.deluca@unijourney.test',
    'Alessio', 'De Luca', '2005-03-03', 'DLCLSS05C03F839E', '+393395556677',
    'Via Foria 40', 'Napoli', '80137', '100007', 'INGEGNERIA ELETTRONICA', '88888888-0000-4000-8000-000000000007');

-- Bachelor, 1st year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000008', 'martina.fontana@unijourney.test',
    'Martina', 'Fontana', '2006-07-22', 'FNTMTN06L62A944F', '+393206667788',
    'Via San Felice 3', 'Bologna', '40122', '100008', 'INGEGNERIA BIOMEDICA', '88888888-0000-4000-8000-000000000008');

-- Master, 2nd year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000009', 'simone.barbieri@unijourney.test',
    'Simone', 'Barbieri', '2001-12-14', 'BRBSMN01T14G273G', '+393357778899',
    'Via Maqueda 60', 'Palermo', '90133', '100009', 'INGEGNERIA INFORMATICA MAGISTRALE', '88888888-0000-4000-8000-000000000009');

-- Master, 1st year
SELECT pg_temp.seed_student('77777777-0000-4000-8000-000000000010', 'valentina.caruso@unijourney.test',
    'Valentina', 'Caruso', '2002-04-30', 'CRSVLN02D70F205H', '+393488889900',
    'Corso Buenos Aires 12', 'Milano', '20124', '100010', 'INGEGNERIA GESTIONALE MAGISTRALE', '88888888-0000-4000-8000-000000000010');
