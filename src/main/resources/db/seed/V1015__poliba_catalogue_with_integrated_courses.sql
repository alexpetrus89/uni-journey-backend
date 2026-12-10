-- ============================================================
-- V1015 (dev seed): Politecnico di Bari catalogue, integrated courses (V21)
--
-- Rebuilds four degree courses on the study plans in force at the
-- Politecnico di Bari (regolamenti didattici a.a. 2025/2026), with their
-- integrated courses split into modules taught by different professors:
--   * INGEGNERIA GESTIONALE (L-9), curriculum Industriale;
--   * INGEGNERIA GESTIONALE MAGISTRALE (LM-31), piano "C - Gestione delle
--     operations";
--   * INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE (L-8, renamed from INGEGNERIA
--     INFORMATICA), curriculum A "Sistemi e Applicazioni Informatiche";
--   * INGEGNERIA INFORMATICA MAGISTRALE (LM-32), curriculum "Artificial
--     Intelligence and Data Science".
-- The app has no curricula yet, so each degree course holds one curriculum.
-- Elective slots ("a scelta") hold a course the regolamento suggests, as a
-- replaceable course. CFU per year follow the regolamenti (e.g. 57/60/63);
-- totals stay 180 (bachelor) and 120 (master).
--
-- The old courses of these degree courses go, with everything that hangs on
-- them in the dev database (appeals, bookings, outcomes, booklet entries,
-- study plan rows); the plans of their students are rebuilt and the
-- students of the seed get new exams, including integrated courses in
-- every state: recorded, one module passed, one module lapsed (passed in the
-- previous academic year), one module waiting for the student's decision
-- (accepting it records the course).
-- Helpers are prefixed s15_: in a fresh database Flyway runs every seed in
-- one session, so the pg_temp helpers of V1013/V1014 still exist.
-- ============================================================

-- ------------------------------------------------------------
-- 0. THE FOUR DEGREE COURSES
-- ------------------------------------------------------------

UPDATE academic.degree_courses
SET name = 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE'
WHERE name = 'INGEGNERIA INFORMATICA'
  AND NOT EXISTS (SELECT 1 FROM academic.degree_courses WHERE name = 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE');

CREATE TEMP TABLE s15_degree (key text PRIMARY KEY, name text NOT NULL) ON COMMIT DROP;
INSERT INTO s15_degree VALUES
    ('GL', 'INGEGNERIA GESTIONALE'),
    ('GM', 'INGEGNERIA GESTIONALE MAGISTRALE'),
    ('IL', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE'),
    ('IM', 'INGEGNERIA INFORMATICA MAGISTRALE');

CREATE TEMP TABLE s15_old_course ON COMMIT DROP AS
SELECT c.id
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
JOIN s15_degree d ON d.name = dc.name;

-- ------------------------------------------------------------
-- 1. CLEAR THE OLD CATALOGUE AND WHAT DEPENDS ON IT
-- ------------------------------------------------------------

DELETE FROM academic.examination_outcomes o
USING academic.examination_appeals a
WHERE a.examination_appeal_id = o.examination_appeal_id
  AND a.course_id IN (SELECT id FROM s15_old_course);

DELETE FROM academic.examination_appeal_registers r
USING academic.examination_appeals a
WHERE a.examination_appeal_id = r.examination_appeal_id
  AND a.course_id IN (SELECT id FROM s15_old_course);

DELETE FROM academic.examination_appeals WHERE course_id IN (SELECT id FROM s15_old_course);
DELETE FROM academic.examinations        WHERE course_id IN (SELECT id FROM s15_old_course);
DELETE FROM study.study_plan_placements  WHERE course_id IN (SELECT id FROM s15_old_course);
DELETE FROM study.study_plan_courses     WHERE course_id IN (SELECT id FROM s15_old_course);
DELETE FROM academic.courses             WHERE id        IN (SELECT id FROM s15_old_course);

-- ------------------------------------------------------------
-- 2. NEW CATALOGUE
-- ------------------------------------------------------------

CREATE TEMP TABLE s15_course (
    degree text, name text, type text, cfu int, year_of_study int, mandatory boolean, professor text, prefix text
) ON COMMIT DROP;

INSERT INTO s15_course VALUES
    -- INGEGNERIA GESTIONALE, curriculum Industriale: 57 + 60 + 63 CFU
    ('GL', 'analisi matematica',                                               'MATEMATICA',       12, 1, true,  'GF31KL07', 'MAT'),
    ('GL', 'geometria ed algebra',                                             'MATEMATICA',        6, 1, true,  'GF31KL07', 'MAT'),
    ('GL', 'informatica per l''ingegneria',                                    'INFORMATICA',       6, 1, true,  'ME42NB18', 'INF'),
    ('GL', 'fisica generale',                                                  'FISICA',           12, 1, true,  'EF56GH78', 'FIS'),
    ('GL', 'chimica',                                                          'CHIMICA',           6, 1, true,  'EM75UV41', 'CHI'),
    ('GL', 'metodi di ottimizzazione',                                         'MATEMATICA',        6, 1, true,  'AB12CD34', 'MAT'),
    ('GL', 'economia ed organizzazione aziendale',                             'ECONOMIA',          6, 1, true,  'EF56GH78', 'ECO'),
    ('GL', 'lingua inglese (B1)',                                              'LINGUA_STRANIERA',  3, 1, true,  'EF56GH78', 'LET'),
    ('GL', 'metodi di rappresentazione tecnica',                               'DISEGNO',           6, 2, true,  'PG86WX52', 'ING'),
    ('GL', 'principi di ingegneria elettrica',                                 'ING_ELETTRICA',     6, 2, true,  'DR64ST30', 'ING'),
    ('GL', 'elementi di meccanica delle macchine e scienza delle costruzioni', 'ING_MECCANICA',    12, 2, true,  'PG86WX52', 'ING'),
    ('GL', 'elementi di progettazione meccanica',                              'ING_MECCANICA',     6, 2, true,  'PG86WX52', 'ING'),
    ('GL', 'probabilità e statistica',                                         'MATEMATICA',        6, 2, true,  'GF31KL07', 'MAT'),
    ('GL', 'tecnologia meccanica e dei materiali',                             'ING_MECCANICA',    12, 2, true,  'PG86WX52', 'ING'),
    ('GL', 'fluidodinamica e sistemi energetici',                              'ING_ENERGETICA',   12, 2, true,  'DR64ST30', 'ING'),
    ('GL', 'progettazione, qualità e sostenibilità dei processi produttivi',   'ING_GESTIONALE',   12, 3, true,  'AB12CD34', 'ING'),
    ('GL', 'impianti industriali e sicurezza del lavoro',                      'ING_GESTIONALE',   12, 3, true,  'EF56GH78', 'ING'),
    ('GL', 'business data analytics',                                          'ING_GESTIONALE',    6, 3, true,  'ME42NB18', 'ING'),
    ('GL', 'gestione dell''impresa e dei progetti',                            'ING_GESTIONALE',   12, 3, true,  'AB12CD34', 'ING'),
    ('GL', 'risk management',                                                  'ING_GESTIONALE',    6, 3, false, 'AB12CD34', 'ING'),
    ('GL', 'metodi quantitativi per la valutazione immobiliare',               'ECONOMIA',          6, 3, false, 'CC53PR29', 'ECO'),
    ('GL', 'tirocinio',                                                        'ALTRO',             6, 3, true,  'EF56GH78', 'ING'),
    ('GL', 'prova finale',                                                     'ALTRO',             3, 3, true,  'AB12CD34', 'ING'),

    -- INGEGNERIA GESTIONALE MAGISTRALE, piano C: 60 + 60 CFU
    ('GM', 'sistemi informativi',                                              'ING_INFORMATICA',  12, 1, true,  'ME42NB18', 'INF'),
    ('GM', 'marketing e customer analytics',                                   'ECONOMIA',         12, 1, true,  'EF56GH78', 'ECO'),
    ('GM', 'controllo di gestione',                                            'ECONOMIA',          6, 1, true,  'AB12CD34', 'ECO'),
    ('GM', 'strategia d''impresa',                                             'ECONOMIA',          6, 1, true,  'EF56GH78', 'ECO'),
    ('GM', 'business process management',                                      'ING_GESTIONALE',    6, 1, true,  'AB12CD34', 'ING'),
    ('GM', 'gestione della supply chain',                                      'ING_GESTIONALE',    6, 1, false, 'PG86WX52', 'ING'),
    ('GM', 'lean production',                                                  'ING_GESTIONALE',    6, 1, false, 'PG86WX52', 'ING'),
    ('GM', 'simulazione e prototipazione virtuale',                            'DISEGNO',           6, 1, false, 'PG86WX52', 'ING'),
    ('GM', 'economia e gestione dell''innovazione',                            'ECONOMIA',         12, 2, false, 'AB12CD34', 'ECO'),
    ('GM', 'logistica industriale',                                            'ING_GESTIONALE',    6, 2, false, 'PG86WX52', 'ING'),
    ('GM', 'analisi e simulazione dei sistemi',                                'ING_GESTIONALE',    6, 2, false, 'AB12CD34', 'ING'),
    ('GM', 'pianificazione energetica ed ambientale',                          'ING_ENERGETICA',    6, 2, false, 'DR64ST30', 'ING'),
    ('GM', 'gestione della produzione industriale',                            'ING_GESTIONALE',   12, 2, true,  'PG86WX52', 'ING'),
    ('GM', 'tirocinio',                                                        'ALTRO',             6, 2, true,  'EF56GH78', 'ING'),
    ('GM', 'prova finale',                                                     'ALTRO',            12, 2, true,  'AB12CD34', 'ING'),

    -- INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE, curriculum A: 54 + 66 + 60 CFU
    ('IL', 'geometria e algebra',                                              'MATEMATICA',        6, 1, true,  'GF31KL07', 'MAT'),
    ('IL', 'analisi matematica',                                               'MATEMATICA',       12, 1, true,  'GF31KL07', 'MAT'),
    ('IL', 'fisica generale',                                                  'FISICA',           12, 1, true,  'EF56GH78', 'FIS'),
    ('IL', 'basi di dati',                                                     'ING_INFORMATICA',   6, 1, true,  'AB12CD34', 'INF'),
    ('IL', 'economia e organizzazione aziendale',                              'ECONOMIA',          6, 1, true,  'EF56GH78', 'ECO'),
    ('IL', 'informatica per l''ingegneria',                                    'INFORMATICA',       6, 1, true,  'ME42NB18', 'INF'),
    ('IL', 'chimica',                                                          'CHIMICA',           6, 1, true,  'EM75UV41', 'CHI'),
    ('IL', 'sistemi operativi',                                                'ING_INFORMATICA',  12, 2, true,  'ME42NB18', 'INF'),
    ('IL', 'fondamenti di automatica',                                         'ING_DEI_SISTEMI',  12, 2, true,  'DR64ST30', 'ING'),
    ('IL', 'elettrotecnica',                                                   'ING_ELETTRICA',     9, 2, true,  'DR64ST30', 'ING'),
    ('IL', 'metodi della fisica quantistica per l''ingegneria informatica',    'FISICA',            6, 2, true,  'GF31KL07', 'FIS'),
    ('IL', 'calcolo numerico',                                                 'MATEMATICA',        6, 2, true,  'GF31KL07', 'MAT'),
    ('IL', 'fondamenti di elettronica',                                        'ING_ELETTRONICA',   9, 2, true,  'DR64ST30', 'ING'),
    ('IL', 'laboratorio di programmazione',                                    'ING_INFORMATICA',  12, 2, true,  'ME42NB18', 'INF'),
    ('IL', 'fondamenti di telecomunicazioni',                                  'ING_ELETTRONICA',   9, 3, true,  'DR64ST30', 'ING'),
    ('IL', 'fondamenti della misurazione',                                     'ING_ELETTRICA',     6, 3, true,  'DR64ST30', 'ING'),
    ('IL', 'ingegneria del software e fondamenti web',                         'ING_INFORMATICA',  12, 3, true,  'AB12CD34', 'INF'),
    ('IL', 'controllo digitale',                                               'ING_DEI_SISTEMI',   6, 3, true,  'DR64ST30', 'ING'),
    ('IL', 'calcolatori elettronici',                                          'ING_INFORMATICA',   6, 3, true,  'ME42NB18', 'INF'),
    ('IL', 'reti di telecomunicazioni',                                        'ING_ELETTRONICA',   6, 3, true,  'DR64ST30', 'ING'),
    ('IL', 'automazione industriale',                                          'ING_DEI_SISTEMI',   6, 3, false, 'DR64ST30', 'ING'),
    ('IL', 'meccanica applicata',                                              'ING_MECCANICA',     6, 3, false, 'PG86WX52', 'ING'),
    ('IL', 'prova finale',                                                     'ALTRO',             3, 3, true,  'AB12CD34', 'ING'),

    -- INGEGNERIA INFORMATICA MAGISTRALE, curriculum AI and Data Science: 60 + 60 CFU
    ('IM', 'statistical and mathematical methods for artificial intelligence', 'MATEMATICA',        6, 1, true,  'GF31KL07', 'MAT'),
    ('IM', 'formal languages and compilers',                                   'ING_INFORMATICA',   6, 1, true,  'ME42NB18', 'INF'),
    ('IM', 'computer vision',                                                  'ING_INFORMATICA',  12, 1, true,  'ME42NB18', 'INF'),
    ('IM', 'agent-based artificial intelligence',                              'ING_INFORMATICA',   6, 1, true,  'AB12CD34', 'INF'),
    ('IM', 'digital business',                                                 'ECONOMIA',          6, 1, true,  'EF56GH78', 'ECO'),
    ('IM', 'foundations of machine learning',                                  'ING_INFORMATICA',   6, 1, true,  'AB12CD34', 'INF'),
    ('IM', 'deep learning',                                                    'ING_INFORMATICA',   6, 1, true,  'ME42NB18', 'INF'),
    ('IM', 'internet of things',                                               'ING_ELETTRONICA',   6, 1, true,  'DR64ST30', 'ING'),
    ('IM', 'satellite systems for remote sensing and geolocation',             'FISICA',            6, 1, false, 'GF31KL07', 'FIS'),
    ('IM', 'information retrieval and personalization',                        'ING_INFORMATICA',   6, 2, true,  'AB12CD34', 'INF'),
    ('IM', 'information systems design and big data',                          'ING_INFORMATICA',  12, 2, true,  'ME42NB18', 'INF'),
    ('IM', 'ambient intelligence',                                             'ING_INFORMATICA',  12, 2, true,  'AB12CD34', 'INF'),
    ('IM', 'cryptography',                                                     'MATEMATICA',        6, 2, false, 'GF31KL07', 'MAT'),
    ('IM', 'tirocinio',                                                        'ALTRO',             6, 2, true,  'EF56GH78', 'ING'),
    ('IM', 'prova finale',                                                     'ALTRO',            18, 2, true,  'AB12CD34', 'ING');

CREATE TEMP TABLE s15_module (degree text, course text, position int, name text, cfu int, professor text) ON COMMIT DROP;

INSERT INTO s15_module VALUES
    ('GL', 'analisi matematica', 1, 'modulo A', 6, 'GF31KL07'),
    ('GL', 'analisi matematica', 2, 'modulo B', 6, 'AB12CD34'),
    ('GL', 'fisica generale', 1, 'modulo A', 6, 'EF56GH78'),
    ('GL', 'fisica generale', 2, 'modulo B', 6, 'GF31KL07'),
    ('GL', 'elementi di meccanica delle macchine e scienza delle costruzioni', 1, 'elementi di meccanica delle macchine', 6, 'PG86WX52'),
    ('GL', 'elementi di meccanica delle macchine e scienza delle costruzioni', 2, 'scienza delle costruzioni', 6, 'CC53PR29'),
    ('GL', 'tecnologia meccanica e dei materiali', 1, 'tecnologia meccanica', 6, 'PG86WX52'),
    ('GL', 'tecnologia meccanica e dei materiali', 2, 'tecnologia dei materiali', 6, 'EM75UV41'),
    ('GL', 'fluidodinamica e sistemi energetici', 1, 'fluidodinamica', 6, 'CC53PR29'),
    ('GL', 'fluidodinamica e sistemi energetici', 2, 'sistemi energetici', 6, 'DR64ST30'),
    ('GL', 'progettazione, qualità e sostenibilità dei processi produttivi', 1, 'qualità e sostenibilità dei processi', 6, 'AB12CD34'),
    ('GL', 'progettazione, qualità e sostenibilità dei processi produttivi', 2, 'progettazione dei processi produttivi', 6, 'PG86WX52'),
    ('GL', 'impianti industriali e sicurezza del lavoro', 1, 'impianti industriali', 6, 'EF56GH78'),
    ('GL', 'impianti industriali e sicurezza del lavoro', 2, 'sicurezza del lavoro', 6, 'PG86WX52'),
    ('GL', 'gestione dell''impresa e dei progetti', 1, 'gestione dell''impresa', 6, 'AB12CD34'),
    ('GL', 'gestione dell''impresa e dei progetti', 2, 'gestione dei progetti', 6, 'EF56GH78'),

    ('GM', 'sistemi informativi', 1, 'sistemi informativi A', 6, 'ME42NB18'),
    ('GM', 'sistemi informativi', 2, 'sistemi informativi B', 6, 'AB12CD34'),
    ('GM', 'marketing e customer analytics', 1, 'marketing', 6, 'EF56GH78'),
    ('GM', 'marketing e customer analytics', 2, 'customer analytics', 6, 'ME42NB18'),
    ('GM', 'economia e gestione dell''innovazione', 1, 'economia dell''innovazione', 6, 'AB12CD34'),
    ('GM', 'economia e gestione dell''innovazione', 2, 'gestione dell''innovazione', 6, 'EF56GH78'),
    ('GM', 'gestione della produzione industriale', 1, 'gestione della produzione industriale A', 6, 'PG86WX52'),
    ('GM', 'gestione della produzione industriale', 2, 'gestione della produzione industriale B', 6, 'AB12CD34'),

    ('IL', 'analisi matematica', 1, 'analisi 1', 6, 'GF31KL07'),
    ('IL', 'analisi matematica', 2, 'analisi 2', 6, 'AB12CD34'),
    ('IL', 'fisica generale', 1, 'modulo A', 6, 'EF56GH78'),
    ('IL', 'fisica generale', 2, 'modulo B', 6, 'GF31KL07'),
    ('IL', 'sistemi operativi', 1, 'fondamenti dei sistemi operativi', 6, 'ME42NB18'),
    ('IL', 'sistemi operativi', 2, 'sistemi operativi mobili ed embedded', 6, 'EF56GH78'),
    ('IL', 'fondamenti di automatica', 1, 'analisi di sistemi di controllo', 6, 'DR64ST30'),
    ('IL', 'fondamenti di automatica', 2, 'progettazione di sistemi di controllo', 6, 'AB12CD34'),
    ('IL', 'laboratorio di programmazione', 1, 'modulo I', 6, 'ME42NB18'),
    ('IL', 'laboratorio di programmazione', 2, 'modulo II', 6, 'AB12CD34'),
    ('IL', 'ingegneria del software e fondamenti web', 1, 'ingegneria del software', 6, 'AB12CD34'),
    ('IL', 'ingegneria del software e fondamenti web', 2, 'fondamenti del web', 6, 'ME42NB18'),

    ('IM', 'computer vision', 1, 'image processing', 6, 'ME42NB18'),
    ('IM', 'computer vision', 2, 'artificial vision', 6, 'DR64ST30'),
    ('IM', 'ambient intelligence', 1, 'cyberphysical systems', 6, 'DR64ST30'),
    ('IM', 'ambient intelligence', 2, 'web intelligence', 6, 'AB12CD34');

INSERT INTO academic.courses (id, miur_course_code, name, type, cfu, year_of_study, mandatory_course, professor_code, degree_course_id)
SELECT gen_random_uuid(), c.prefix || '-' || gen_random_uuid(), c.name, c.type, c.cfu, c.year_of_study, c.mandatory,
       p.professor_code, dc.id
FROM s15_course c
JOIN s15_degree d ON d.key = c.degree
JOIN academic.degree_courses dc ON dc.name = d.name
LEFT JOIN people.professors p ON p.professor_code = c.professor
ON CONFLICT (name, degree_course_id) DO NOTHING;

INSERT INTO academic.course_modules (id, course_id, position, name, cfu, professor_code)
SELECT gen_random_uuid(), co.id, m.position, m.name, m.cfu, p.professor_code
FROM s15_module m
JOIN s15_degree d ON d.key = m.degree
JOIN academic.degree_courses dc ON dc.name = d.name
JOIN academic.courses co ON co.degree_course_id = dc.id AND co.name = m.course
LEFT JOIN people.professors p ON p.professor_code = m.professor
ON CONFLICT DO NOTHING;

-- ------------------------------------------------------------
-- 3. STUDY PLANS: every course of the degree course
-- ------------------------------------------------------------

INSERT INTO study.study_plan_courses (study_plan_id, course_id)
SELECT s.study_plan_id, c.id
FROM people.students s
JOIN academic.degree_courses dc ON dc.id = s.degree_course_id
JOIN s15_degree d ON d.name = dc.name
JOIN academic.courses c ON c.degree_course_id = dc.id
WHERE s.study_plan_id IS NOT NULL
ON CONFLICT DO NOTHING;

-- ------------------------------------------------------------
-- 4. EXAM HELPERS
-- ------------------------------------------------------------

-- 1 September of the academic year of a date
CREATE OR REPLACE FUNCTION pg_temp.s15_ay_start(p_date date) RETURNS date LANGUAGE sql AS $$
    SELECT make_date(CASE WHEN extract(month FROM p_date) >= 9 THEN extract(year FROM p_date)::int
                          ELSE extract(year FROM p_date)::int - 1 END, 9, 1);
$$;

-- p_days ago, but not before the current academic year (a module still valid today)
CREATE OR REPLACE FUNCTION pg_temp.s15_this_year(p_days int) RETURNS date LANGUAGE sql AS $$
    SELECT greatest(pg_temp.s15_ay_start(CURRENT_DATE), CURRENT_DATE - p_days);
$$;

-- p_days before the current academic year started (a module that has lapsed)
CREATE OR REPLACE FUNCTION pg_temp.s15_last_year(p_days int) RETURNS date LANGUAGE sql AS $$
    SELECT pg_temp.s15_ay_start(CURRENT_DATE) - p_days;
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_course(p_degree text, p_course text) RETURNS uuid LANGUAGE sql AS $$
    SELECT c.id FROM academic.courses c JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = p_degree AND c.name = p_course;
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_module(p_degree text, p_course text, p_module text) RETURNS uuid LANGUAGE sql AS $$
    SELECT m.id FROM academic.course_modules m WHERE m.course_id = pg_temp.s15_course(p_degree, p_course) AND m.name = p_module;
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_description(p_date date) RETURNS text LANGUAGE sql AS $$
    SELECT CASE
        WHEN extract(month FROM p_date) IN (1, 2) THEN 'Appello ordinario - sessione invernale'
        WHEN extract(month FROM p_date) IN (6, 7) THEN 'Appello ordinario - sessione estiva'
        WHEN extract(month FROM p_date) = 9       THEN 'Appello ordinario - sessione autunnale'
        ELSE 'Appello straordinario'
    END;
$$;

-- the appeal of a course (p_module NULL) or of a module on a date, created on first use
-- with the course's or the module's professor; NULL when either is missing
CREATE OR REPLACE FUNCTION pg_temp.s15_appeal(p_degree text, p_course text, p_module text, p_date date)
RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    v_course    uuid := pg_temp.s15_course(p_degree, p_course);
    v_module    uuid;
    v_professor text;
    v_appeal    bigint;
BEGIN
    IF v_course IS NULL THEN
        RAISE NOTICE 'V1015: course % / % not found, skipped', p_degree, p_course;
        RETURN NULL;
    END IF;
    IF p_module IS NULL THEN
        SELECT professor_code INTO v_professor FROM academic.courses WHERE id = v_course;
    ELSE
        SELECT id, professor_code INTO v_module, v_professor FROM academic.course_modules
        WHERE course_id = v_course AND name = p_module;
        IF v_module IS NULL THEN
            RAISE NOTICE 'V1015: module % of % not found, skipped', p_module, p_course;
            RETURN NULL;
        END IF;
    END IF;
    IF v_professor IS NULL THEN RETURN NULL; END IF;

    SELECT examination_appeal_id INTO v_appeal FROM academic.examination_appeals
    WHERE course_id = v_course AND date = p_date AND module_id IS NOT DISTINCT FROM v_module
    LIMIT 1;

    IF v_appeal IS NULL THEN
        INSERT INTO academic.examination_appeals (course_id, module_id, date, description, professor_unique_code)
        VALUES (v_course, v_module, p_date, pg_temp.s15_description(p_date), v_professor)
        RETURNING examination_appeal_id INTO v_appeal;
    END IF;
    RETURN v_appeal;
END;
$$;

-- books the appeal for the student; NULL when the student or the appeal is missing
CREATE OR REPLACE FUNCTION pg_temp.s15_book(p_register text, p_degree text, p_course text, p_module text, p_date date)
RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    v_appeal bigint;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM people.students WHERE register = p_register AND deleted = false) THEN
        RETURN NULL;
    END IF;
    v_appeal := pg_temp.s15_appeal(p_degree, p_course, p_module, p_date);
    IF v_appeal IS NOT NULL THEN
        INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
        VALUES (v_appeal, p_register) ON CONFLICT DO NOTHING;
    END IF;
    RETURN v_appeal;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_outcome(
    p_appeal bigint, p_register text, p_present boolean, p_grade int, p_honors boolean, p_resolved boolean
) RETURNS void LANGUAGE sql AS $$
    INSERT INTO academic.examination_outcomes (accepted, examination_appeal_id, grade, graded, message, present, register, with_honors)
    SELECT p_resolved, p_appeal, p_grade, true, NULL, p_present, p_register, p_honors
    WHERE p_appeal IS NOT NULL
    ON CONFLICT (examination_appeal_id, register) DO NOTHING;
$$;

-- a module passed and accepted on p_date: a pending module result (not a booklet entry)
CREATE OR REPLACE FUNCTION pg_temp.s15_module_passed(
    p_register text, p_degree text, p_course text, p_module text, p_date date, p_grade int, p_honors boolean
) RETURNS uuid LANGUAGE plpgsql AS $$
DECLARE
    v_appeal bigint := pg_temp.s15_book(p_register, p_degree, p_course, p_module, p_date);
    v_id     uuid := gen_random_uuid();
BEGIN
    IF v_appeal IS NULL THEN RETURN NULL; END IF;
    PERFORM pg_temp.s15_outcome(v_appeal, p_register, true, p_grade, p_honors, true);
    INSERT INTO academic.module_results (id, register, course_id, module_id, module_name_snapshot, cfu, grade,
                                         with_honors, result_date, academic_year, examination_id)
    SELECT v_id, p_register, m.course_id, m.id, m.name, m.cfu, p_grade, p_honors, p_date,
           extract(year FROM pg_temp.s15_ay_start(p_date))::int, NULL
    FROM academic.course_modules m
    WHERE m.id = pg_temp.s15_module(p_degree, p_course, p_module)
    ON CONFLICT (register, module_id, academic_year) DO NOTHING;
    RETURN v_id;
END;
$$;

-- passed and recorded in the booklet. An integrated course is passed module by module, two
-- weeks apart within the academic year of p_days_ago, every module with the same grade.
CREATE OR REPLACE FUNCTION pg_temp.s15_passed(p_register text, p_degree text, p_course text, p_days_ago int, p_grade int, p_honors boolean)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_date    date := CURRENT_DATE - p_days_ago;
    v_course  uuid := pg_temp.s15_course(p_degree, p_course);
    v_modules int;
    v_module  record;
    v_exam    uuid := gen_random_uuid();
    v_results uuid[] := ARRAY[]::uuid[];
    v_result  uuid;
BEGIN
    IF v_course IS NULL
       OR NOT EXISTS (SELECT 1 FROM people.students WHERE register = p_register AND deleted = false)
       OR EXISTS (SELECT 1 FROM academic.examinations WHERE register = p_register AND course_id = v_course) THEN
        RETURN;
    END IF;

    SELECT count(*) INTO v_modules FROM academic.course_modules WHERE course_id = v_course;
    IF v_modules = 0 THEN
        PERFORM pg_temp.s15_outcome(pg_temp.s15_book(p_register, p_degree, p_course, NULL, v_date), p_register, true, p_grade, p_honors, true);
    ELSE
        FOR v_module IN SELECT name, position FROM academic.course_modules WHERE course_id = v_course ORDER BY position LOOP
            v_result := pg_temp.s15_module_passed(p_register, p_degree, p_course, v_module.name,
                greatest(pg_temp.s15_ay_start(v_date), v_date - (v_modules - v_module.position) * 14), p_grade, p_honors);
            IF v_result IS NULL THEN RETURN; END IF;
            v_results := v_results || v_result;
        END LOOP;
    END IF;

    INSERT INTO academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                                       student_first_name, student_last_name, with_honors)
    SELECT v_exam, c.id, c.name, v_date, p_grade, p_register, u.first_name, u.last_name, p_honors
    FROM academic.courses c
    JOIN people.students s ON s.register = p_register
    JOIN auth.users u ON u.id = s.account_id
    WHERE c.id = v_course;

    UPDATE academic.module_results SET examination_id = v_exam WHERE id = ANY (v_results);
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_failed(p_register text, p_degree text, p_course text, p_module text, p_date date, p_grade int, p_acknowledged boolean)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.s15_outcome(pg_temp.s15_book(p_register, p_degree, p_course, p_module, p_date), p_register, true, p_grade, false, p_acknowledged);
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_absent(p_register text, p_degree text, p_course text, p_module text, p_date date)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.s15_outcome(pg_temp.s15_book(p_register, p_degree, p_course, p_module, p_date), p_register, false, 0, false, true);
$$;

-- graded, waiting for the student to accept or refuse
CREATE OR REPLACE FUNCTION pg_temp.s15_awaiting_decision(p_register text, p_degree text, p_course text, p_module text, p_date date, p_grade int, p_honors boolean)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.s15_outcome(pg_temp.s15_book(p_register, p_degree, p_course, p_module, p_date), p_register, true, p_grade, p_honors, false);
$$;

-- exam taken, waiting for the professor's grade
CREATE OR REPLACE FUNCTION pg_temp.s15_awaiting_grade(p_register text, p_degree text, p_course text, p_module text, p_date date)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.s15_book(p_register, p_degree, p_course, p_module, p_date);
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_booked(p_register text, p_degree text, p_course text, p_module text, p_days_ahead int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.s15_book(p_register, p_degree, p_course, p_module, CURRENT_DATE + p_days_ahead);
$$;

CREATE OR REPLACE FUNCTION pg_temp.s15_open_appeal(p_degree text, p_course text, p_module text, p_days_ahead int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.s15_appeal(p_degree, p_course, p_module, CURRENT_DATE + p_days_ahead);
$$;

-- every course of the career's plan passed, one about every three weeks before p_last_days_ago
CREATE OR REPLACE FUNCTION pg_temp.s15_pass_whole_plan(p_register text, p_degree text, p_last_days_ago int)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_grades int[] := ARRAY[27, 30, 24, 28, 26, 29, 25, 30, 23, 28, 27, 26, 30, 29, 25];
    v_course record;
    v_index  int := 0;
    v_total  int;
    v_grade  int;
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
        v_grade := v_grades[1 + v_index % array_length(v_grades, 1)];
        PERFORM pg_temp.s15_passed(p_register, p_degree, v_course.name,
                                   p_last_days_ago + (v_total - 1 - v_index) * 21,
                                   v_grade, v_grade = 30 AND v_index % 4 = 1);
        v_index := v_index + 1;
    END LOOP;
END;
$$;

-- ------------------------------------------------------------
-- 5. EXAMS OF THE SEEDED STUDENTS
-- ------------------------------------------------------------

-- 100004 Giorgia Conti, INGEGNERIA GESTIONALE, second year
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'analisi matematica', 330, 25, false);
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'geometria ed algebra', 300, 27, false);
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'informatica per l''ingegneria', 265, 29, false);
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'chimica', 230, 21, false);
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'metodi di ottimizzazione', 195, 30, true);
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'economia ed organizzazione aziendale', 160, 27, false);
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'lingua inglese (B1)', 125, 28, false);
SELECT pg_temp.s15_passed('100004', 'INGEGNERIA GESTIONALE', 'metodi di rappresentazione tecnica', 20, 26, false);
-- fisica generale: modulo A passed this year, modulo B to accept -> accepting records the course
SELECT pg_temp.s15_module_passed('100004', 'INGEGNERIA GESTIONALE', 'fisica generale', 'modulo A', pg_temp.s15_this_year(40), 24, false);
SELECT pg_temp.s15_awaiting_decision('100004', 'INGEGNERIA GESTIONALE', 'fisica generale', 'modulo B', pg_temp.s15_this_year(4), 26, false);
-- tecnologia meccanica e dei materiali: tecnologia meccanica passed last year, lapsed
SELECT pg_temp.s15_module_passed('100004', 'INGEGNERIA GESTIONALE', 'tecnologia meccanica e dei materiali', 'tecnologia meccanica', pg_temp.s15_last_year(70), 27, false);
SELECT pg_temp.s15_booked('100004', 'INGEGNERIA GESTIONALE', 'tecnologia meccanica e dei materiali', 'tecnologia dei materiali', 9);
SELECT pg_temp.s15_failed('100004', 'INGEGNERIA GESTIONALE', 'principi di ingegneria elettrica', NULL, CURRENT_DATE - 35, 14, true);
SELECT pg_temp.s15_awaiting_grade('100004', 'INGEGNERIA GESTIONALE', 'probabilità e statistica', NULL, CURRENT_DATE - 2);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE', 'elementi di progettazione meccanica', NULL, 12);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE', 'fluidodinamica e sistemi energetici', 'fluidodinamica', 15);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE', 'fluidodinamica e sistemi energetici', 'sistemi energetici', 22);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE', 'elementi di meccanica delle macchine e scienza delle costruzioni', 'scienza delle costruzioni', 18);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE', 'tecnologia meccanica e dei materiali', 'tecnologia meccanica', 25);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE', 'principi di ingegneria elettrica', NULL, 30);

-- 100013 Andrea Ferrara, INGEGNERIA GESTIONALE: every course passed, degree to award
SELECT pg_temp.s15_pass_whole_plan('100013', 'INGEGNERIA GESTIONALE', 15);

-- 100001 Brant Bjork, INGEGNERIA GESTIONALE MAGISTRALE
SELECT pg_temp.s15_passed('100001', 'INGEGNERIA GESTIONALE MAGISTRALE', 'strategia d''impresa', 35, 30, true);
SELECT pg_temp.s15_module_passed('100001', 'INGEGNERIA GESTIONALE MAGISTRALE', 'sistemi informativi', 'sistemi informativi A', pg_temp.s15_this_year(30), 25, false);
SELECT pg_temp.s15_awaiting_decision('100001', 'INGEGNERIA GESTIONALE MAGISTRALE', 'sistemi informativi', 'sistemi informativi B', pg_temp.s15_this_year(3), 28, false);
SELECT pg_temp.s15_awaiting_grade('100001', 'INGEGNERIA GESTIONALE MAGISTRALE', 'controllo di gestione', NULL, CURRENT_DATE - 1);
SELECT pg_temp.s15_booked('100001', 'INGEGNERIA GESTIONALE MAGISTRALE', 'economia e gestione dell''innovazione', 'economia dell''innovazione', 12);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE MAGISTRALE', 'business process management', NULL, 14);

-- 100010 Valentina Caruso, INGEGNERIA GESTIONALE MAGISTRALE
SELECT pg_temp.s15_passed('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'controllo di gestione', 90, 28, false);
SELECT pg_temp.s15_passed('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'marketing e customer analytics', 50, 26, false);
SELECT pg_temp.s15_passed('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'business process management', 20, 29, false);
SELECT pg_temp.s15_module_passed('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'sistemi informativi', 'sistemi informativi A', pg_temp.s15_this_year(25), 27, false);
SELECT pg_temp.s15_booked('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'sistemi informativi', 'sistemi informativi B', 8);
SELECT pg_temp.s15_awaiting_decision('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'lean production', NULL, CURRENT_DATE - 4, 25, false);
SELECT pg_temp.s15_awaiting_grade('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'gestione della supply chain', NULL, CURRENT_DATE - 1);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE MAGISTRALE', 'strategia d''impresa', NULL, 14);
SELECT pg_temp.s15_open_appeal('INGEGNERIA GESTIONALE MAGISTRALE', 'gestione della produzione industriale', 'gestione della produzione industriale A', 20);

-- 100003 Luca Moretti, INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE, second year
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'analisi matematica', 470, 26, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'geometria e algebra', 430, 24, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'informatica per l''ingegneria', 400, 30, true);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fisica generale', 330, 22, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'chimica', 300, 20, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'basi di dati', 265, 30, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'economia e organizzazione aziendale', 230, 27, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'calcolo numerico', 120, 25, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'laboratorio di programmazione', 90, 29, false);
SELECT pg_temp.s15_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'elettrotecnica', 55, 23, false);
SELECT pg_temp.s15_module_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'sistemi operativi', 'fondamenti dei sistemi operativi', pg_temp.s15_this_year(45), 28, false);
SELECT pg_temp.s15_awaiting_decision('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'sistemi operativi', 'sistemi operativi mobili ed embedded', pg_temp.s15_this_year(3), 26, false);
SELECT pg_temp.s15_module_passed('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di automatica', 'analisi di sistemi di controllo', pg_temp.s15_last_year(40), 24, false);
SELECT pg_temp.s15_booked('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di automatica', 'progettazione di sistemi di controllo', 9);
SELECT pg_temp.s15_absent('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di elettronica', NULL, CURRENT_DATE - 45);
SELECT pg_temp.s15_booked('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di elettronica', NULL, 6);
SELECT pg_temp.s15_awaiting_grade('100003', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'metodi della fisica quantistica per l''ingegneria informatica', NULL, CURRENT_DATE - 1);
SELECT pg_temp.s15_open_appeal('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di telecomunicazioni', NULL, 12);
SELECT pg_temp.s15_open_appeal('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'ingegneria del software e fondamenti web', 'ingegneria del software', 15);
SELECT pg_temp.s15_open_appeal('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'ingegneria del software e fondamenti web', 'fondamenti del web', 20);
SELECT pg_temp.s15_open_appeal('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di automatica', 'analisi di sistemi di controllo', 16);

-- 100011 Giulia Rinaldi, INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE, graduated: every course
-- passed before her graduation day
DO $$
DECLARE
    v_graduated date;
BEGIN
    SELECT graduated_on INTO v_graduated FROM people.students WHERE register = '100011' AND deleted = false;
    IF v_graduated IS NOT NULL THEN
        PERFORM pg_temp.s15_pass_whole_plan('100011', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', (CURRENT_DATE - v_graduated) + 10);
    END IF;
END;
$$;

-- 100002 Sofia Romano, INGEGNERIA INFORMATICA MAGISTRALE
SELECT pg_temp.s15_passed('100002', 'INGEGNERIA INFORMATICA MAGISTRALE', 'foundations of machine learning', 60, 28, false);
SELECT pg_temp.s15_passed('100002', 'INGEGNERIA INFORMATICA MAGISTRALE', 'deep learning', 30, 30, true);
SELECT pg_temp.s15_module_passed('100002', 'INGEGNERIA INFORMATICA MAGISTRALE', 'computer vision', 'image processing', pg_temp.s15_this_year(40), 27, false);
SELECT pg_temp.s15_awaiting_decision('100002', 'INGEGNERIA INFORMATICA MAGISTRALE', 'computer vision', 'artificial vision', pg_temp.s15_this_year(2), 29, false);
SELECT pg_temp.s15_awaiting_grade('100002', 'INGEGNERIA INFORMATICA MAGISTRALE', 'formal languages and compilers', NULL, CURRENT_DATE - 1);
SELECT pg_temp.s15_open_appeal('INGEGNERIA INFORMATICA MAGISTRALE', 'internet of things', NULL, 16);

-- 100009 Simone Barbieri, INGEGNERIA INFORMATICA MAGISTRALE, second year
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'statistical and mathematical methods for artificial intelligence', 300, 27, false);
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'formal languages and compilers', 265, 29, false);
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'computer vision', 230, 28, false);
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'agent-based artificial intelligence', 195, 30, true);
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'digital business', 160, 26, false);
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'foundations of machine learning', 125, 30, false);
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'deep learning', 90, 28, false);
SELECT pg_temp.s15_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'internet of things', 55, 26, false);
SELECT pg_temp.s15_awaiting_decision('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'information retrieval and personalization', NULL, CURRENT_DATE - 3, 27, false);
SELECT pg_temp.s15_module_passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'ambient intelligence', 'cyberphysical systems', pg_temp.s15_this_year(20), 28, false);
SELECT pg_temp.s15_booked('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'ambient intelligence', 'web intelligence', 10);
SELECT pg_temp.s15_awaiting_grade('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'satellite systems for remote sensing and geolocation', NULL, CURRENT_DATE - 1);
SELECT pg_temp.s15_open_appeal('INGEGNERIA INFORMATICA MAGISTRALE', 'information systems design and big data', NULL, 17);

-- 100012 Giulia Rinaldi, INGEGNERIA INFORMATICA MAGISTRALE (her second career)
SELECT pg_temp.s15_passed('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'foundations of machine learning', 40, 29, false);
SELECT pg_temp.s15_passed('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'deep learning', 25, 30, true);
SELECT pg_temp.s15_awaiting_decision('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'agent-based artificial intelligence', NULL, CURRENT_DATE - 3, 26, false);
SELECT pg_temp.s15_booked('100012', 'INGEGNERIA INFORMATICA MAGISTRALE', 'computer vision', 'image processing', 9);
SELECT pg_temp.s15_open_appeal('INGEGNERIA INFORMATICA MAGISTRALE', 'digital business', NULL, 18);

-- ------------------------------------------------------------
-- 6. ENROLLMENT DATES: before the first exam (as in V1014)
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
