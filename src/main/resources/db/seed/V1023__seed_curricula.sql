-- ============================================================
-- V1023 (dev seed): curricula of the four Politecnico di Bari degree courses (V32)
--
-- From the regolamenti: INGEGNERIA GESTIONALE and INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE a.a. 2025/2026, the two
-- masters a.a. 2024/2025. V1015 had put one curriculum in each: it is the first here, the one of who chooses none.
-- The courses of the other ones are added, not mandatory for the degree course as a whole. Where the regolamento
-- is not clear the semester is only plausible, and so are the modules of "fabbrica digitale" and the third
-- course of the group of "Tecnologia e produzione".
-- Who is already enrolled keeps the plan of V1015. Every curriculum adds up to 180 or 120 CFU, slots included
-- (FlywaySchemaIntegrationTest).
-- ============================================================

CREATE TEMP TABLE s23_degree (key text PRIMARY KEY, id uuid NOT NULL) ON COMMIT DROP;
INSERT INTO s23_degree
SELECT v.key, dc.id
FROM (VALUES
    ('GL', 'INGEGNERIA GESTIONALE'),
    ('GM', 'INGEGNERIA GESTIONALE MAGISTRALE'),
    ('IL', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE'),
    ('IM', 'INGEGNERIA INFORMATICA MAGISTRALE')
) AS v(key, name)
JOIN academic.degree_courses dc ON dc.name = v.name;

-- ------------------------------------------------------------
-- 1. THE COURSES THAT WERE MISSING
-- ------------------------------------------------------------

CREATE TEMP TABLE s23_course (
    degree text, name text, type text, cfu int, year_of_study int, semester int, professor text, prefix text
) ON COMMIT DROP;
INSERT INTO s23_course VALUES
    ('GL', 'sistemi economici',                                          'ECONOMIA',         12, 2, 2, 'EF56GH78', 'ECO'),
    ('GL', 'elementi di meccanica dei materiali',                        'ING_MECCANICA',     6, 2, 2, 'PG86WX52', 'ING'),
    ('GL', 'idraulica ambientale',                                       'IDRAULICA',         6, 2, 2, 'CC53PR29', 'ING'),
    ('GL', 'fondamenti di automatica',                                   'ING_DEI_SISTEMI',  12, 2, 2, 'DR64ST30', 'ING'),
    ('GL', 'sistemi energetici sostenibili',                             'ING_ENERGETICA',   12, 2, 2, 'DR64ST30', 'ING'),
    ('GL', 'basi di dati',                                               'ING_INFORMATICA',   6, 2, 1, 'ME42NB18', 'INF'),
    ('GL', 'mobilità sostenibile',                                       'ING_CIVILE',        6, 3, 1, 'CC53PR29', 'ING'),
    ('GL', 'qualità e sostenibilità dei processi nell''industria 4.0',   'ING_GESTIONALE',   12, 3, 2, 'AB12CD34', 'ING'),
    ('GL', 'sistemi operativi',                                          'ING_INFORMATICA',   6, 3, 1, 'ME42NB18', 'INF'),

    ('IL', 'macchine elettriche',                                        'ING_ELETTRICA',    12, 3, 1, 'DR64ST30', 'ING'),

    ('GM', 'laboratorio di miglioramento continuo della sostenibilità dei processi', 'ING_GESTIONALE', 6, 1, 2, 'AB12CD34', 'ING'),
    ('GM', 'affidabilità e manutenzione dei sistemi',                    'ING_GESTIONALE',    6, 1, 2, 'PG86WX52', 'ING'),
    ('GM', 'tecnologie di assemblaggio e disassemblaggio',               'ING_MECCANICA',     6, 1, 1, 'PG86WX52', 'ING'),
    ('GM', 'fabbrica digitale',                                          'ING_GESTIONALE',   12, 1, 2, 'AB12CD34', 'ING'),
    ('GM', 'finanza e business planning',                                'ECONOMIA',         12, 2, 1, 'EF56GH78', 'ECO'),
    ('GM', 'sicurezza e salute del lavoro',                              'ING_GESTIONALE',    6, 2, 1, 'PG86WX52', 'ING'),
    ('GM', 'modellazione dei sistemi produttivi',                        'ING_GESTIONALE',    6, 2, 1, 'AB12CD34', 'ING'),
    ('GM', 'fondamenti di internet of things',                           'ING_ELETTRONICA',   6, 2, 1, 'DR64ST30', 'ING'),

    ('IM', 'secure programming laboratory',                              'ING_INFORMATICA',   6, 1, 1, 'ME42NB18', 'INF'),
    ('IM', 'control of network systems',                                 'ING_DEI_SISTEMI',   6, 1, 2, 'DR64ST30', 'ING'),
    ('IM', 'security by design',                                         'ING_INFORMATICA',  12, 1, 2, 'AB12CD34', 'INF'),
    ('IM', 'software architecture and pattern design',                   'ING_INFORMATICA',   6, 1, 1, 'AB12CD34', 'INF'),
    ('IM', 'information systems security and privacy',                   'ING_INFORMATICA',   6, 2, 1, 'AB12CD34', 'INF'),
    ('IM', 'artificial intelligence for automation',                     'ING_DEI_SISTEMI',   6, 1, 1, 'DR64ST30', 'ING'),
    ('IM', 'engineered intelligent systems',                             'ING_INFORMATICA',   6, 1, 2, 'ME42NB18', 'INF'),
    ('IM', 'advanced data acquisition and intelligent data processing',  'ING_ELETTRICA',     6, 1, 2, 'DR64ST30', 'ING'),
    ('IM', 'digital programmable systems',                               'ING_ELETTRONICA',   6, 1, 2, 'DR64ST30', 'ING'),
    ('IM', 'human-machine interaction and data visualization',           'ING_INFORMATICA',   6, 2, 1, 'ME42NB18', 'INF');

CREATE TEMP TABLE s23_module (degree text, course text, position int, name text, semester int, professor text) ON COMMIT DROP;
INSERT INTO s23_module VALUES
    ('GL', 'sistemi economici', 1, 'microeconomia', 1, 'EF56GH78'),
    ('GL', 'sistemi economici', 2, 'macroeconomia', 2, 'CC53PR29'),
    ('GL', 'fondamenti di automatica', 1, 'modulo I', 1, 'DR64ST30'),
    ('GL', 'fondamenti di automatica', 2, 'modulo II', 2, 'AB12CD34'),
    ('GL', 'sistemi energetici sostenibili', 1, 'macchine per l''energetica', 1, 'DR64ST30'),
    ('GL', 'sistemi energetici sostenibili', 2, 'sistemi per le energie rinnovabili', 2, 'EM75UV41'),
    ('GL', 'qualità e sostenibilità dei processi nell''industria 4.0', 1, 'qualità e sostenibilità dei processi', 1, 'AB12CD34'),
    ('GL', 'qualità e sostenibilità dei processi nell''industria 4.0', 2, 'processi nell''industria 4.0', 2, 'PG86WX52'),
    ('GM', 'fabbrica digitale', 1, 'modulo A', 2, 'AB12CD34'),
    ('GM', 'fabbrica digitale', 2, 'modulo B', 2, 'PG86WX52'),
    ('IM', 'security by design', 1, 'network security', 2, 'AB12CD34'),
    ('IM', 'security by design', 2, 'ethical hacking laboratory', 2, 'ME42NB18');

INSERT INTO academic.courses (id, miur_course_code, name, type, cfu, year_of_study, semester, mandatory_course, professor_code, degree_course_id)
SELECT gen_random_uuid(), c.prefix || '-' || gen_random_uuid(), c.name, c.type, c.cfu, c.year_of_study, c.semester, false,
       p.professor_code, d.id
FROM s23_course c
JOIN s23_degree d ON d.key = c.degree
LEFT JOIN people.professors p ON p.professor_code = c.professor
ON CONFLICT (name, degree_course_id) DO NOTHING;

INSERT INTO academic.course_modules (id, course_id, position, name, cfu, semester, professor_code)
SELECT gen_random_uuid(), c.id, m.position, m.name, 6, m.semester, p.professor_code
FROM s23_module m
JOIN s23_degree d ON d.key = m.degree
JOIN academic.courses c ON c.degree_course_id = d.id AND c.name = m.course
LEFT JOIN people.professors p ON p.professor_code = m.professor
ON CONFLICT DO NOTHING;

-- ------------------------------------------------------------
-- 2. THE CURRICULA AND THEIR COURSES
-- ------------------------------------------------------------

CREATE TEMP TABLE s23_curriculum (
    key text PRIMARY KEY, degree text, position int, name text, description text, id uuid DEFAULT gen_random_uuid()
) ON COMMIT DROP;
INSERT INTO s23_curriculum (key, degree, position, name, description) VALUES
    ('GL1', 'GL', 1, 'Industriale', 'Processi produttivi, impianti industriali e gestione dell''impresa.'),
    ('GL2', 'GL', 2, 'Infrastrutture', 'Sistemi economici, infrastrutture, ambiente e mobilità sostenibile.'),
    ('GL3', 'GL', 3, 'Informazione', 'Automatica, basi di dati e analisi dei dati per la gestione dell''impresa.'),
    ('IL1', 'IL', 1, 'Sistemi e Applicazioni Informatiche', 'Ingegneria del software, calcolatori e reti.'),
    ('IL2', 'IL', 2, 'Automazione', 'Macchine elettriche, meccanica e automazione industriale.'),
    ('GM1', 'GM', 1, 'Gestione delle operations', 'Produzione, logistica e supply chain.'),
    ('GM2', 'GM', 2, 'Tecnologia e produzione', 'Tecnologie di produzione e fabbrica digitale.'),
    ('IM1', 'IM', 1, 'Artificial Intelligence and Data Science', 'Machine learning, visione artificiale e grandi quantità di dati.'),
    ('IM2', 'IM', 2, 'Cybersecurity and Cloud', 'Sicurezza di reti e sistemi, sviluppo sicuro e crittografia.'),
    ('IM3', 'IM', 3, 'Cyberphysical Systems', 'Sistemi intelligenti a contatto con il mondo fisico.');

INSERT INTO academic.curricula (id, degree_course_id, name, description, position)
SELECT c.id, d.id, c.name, c.description, c.position
FROM s23_curriculum c JOIN s23_degree d ON d.key = c.degree;

-- a year only where it is not the course's own
CREATE TEMP TABLE s23_planned (curriculum text, course text, year_of_study int) ON COMMIT DROP;

-- the catalogue of V1015 is the first curriculum, without its electives
INSERT INTO s23_planned
SELECT cu.key, c.name, NULL
FROM s23_curriculum cu
JOIN s23_degree d ON d.key = cu.degree
JOIN academic.courses c ON c.degree_course_id = d.id AND c.mandatory_course
WHERE cu.position = 1;

-- the others share years or courses with it
INSERT INTO s23_planned
SELECT v.curriculum, c.name, NULL
FROM (VALUES ('GL2', 'GL', 1), ('GL3', 'GL', 1), ('IL2', 'IL', 2)) AS v(curriculum, degree, last_shared_year)
JOIN s23_degree d ON d.key = v.degree
JOIN academic.courses c ON c.degree_course_id = d.id AND c.mandatory_course AND c.year_of_study <= v.last_shared_year;

INSERT INTO s23_planned VALUES
    ('GL2', 'elementi di meccanica delle macchine e scienza delle costruzioni', NULL),
    ('GL2', 'tecnologia meccanica e dei materiali', NULL),
    ('GL2', 'sistemi economici', NULL),
    ('GL2', 'metodi di rappresentazione tecnica', NULL),
    ('GL2', 'elementi di meccanica dei materiali', NULL),
    ('GL2', 'idraulica ambientale', NULL),
    ('GL2', 'principi di ingegneria elettrica', NULL),
    ('GL2', 'impianti industriali e sicurezza del lavoro', NULL),
    ('GL2', 'metodi quantitativi per la valutazione immobiliare', NULL),
    ('GL2', 'gestione dell''impresa e dei progetti', NULL),
    ('GL2', 'mobilità sostenibile', NULL),
    ('GL2', 'risk management', NULL),
    ('GL2', 'tirocinio', NULL),
    ('GL2', 'prova finale', NULL),

    ('GL3', 'sistemi economici', NULL),
    ('GL3', 'metodi di rappresentazione tecnica', NULL),
    ('GL3', 'fondamenti di automatica', NULL),
    ('GL3', 'sistemi energetici sostenibili', NULL),
    ('GL3', 'principi di ingegneria elettrica', NULL),
    ('GL3', 'basi di dati', NULL),
    ('GL3', 'probabilità e statistica', NULL),
    ('GL3', 'qualità e sostenibilità dei processi nell''industria 4.0', NULL),
    ('GL3', 'sistemi operativi', NULL),
    ('GL3', 'gestione dell''impresa e dei progetti', NULL),
    ('GL3', 'risk management', NULL),
    ('GL3', 'business data analytics', NULL),
    ('GL3', 'tirocinio', NULL),
    ('GL3', 'prova finale', NULL),

    ('IL2', 'meccanica applicata', NULL),
    ('IL2', 'macchine elettriche', NULL),
    ('IL2', 'fondamenti di telecomunicazioni', NULL),
    ('IL2', 'controllo digitale', NULL),
    ('IL2', 'automazione industriale', NULL),
    ('IL2', 'fondamenti della misurazione', NULL),
    ('IL2', 'prova finale', NULL),

    ('GM2', 'sistemi informativi', NULL),
    ('GM2', 'strategia d''impresa', NULL),
    ('GM2', 'controllo di gestione', NULL),
    ('GM2', 'tecnologie di assemblaggio e disassemblaggio', NULL),
    ('GM2', 'fabbrica digitale', NULL),
    ('GM2', 'economia e gestione dell''innovazione', NULL),
    ('GM2', 'gestione della produzione industriale', NULL),
    ('GM2', 'tirocinio', NULL),
    ('GM2', 'prova finale', NULL),

    ('IM2', 'cryptography', 1),
    ('IM2', 'secure programming laboratory', NULL),
    ('IM2', 'control of network systems', NULL),
    ('IM2', 'security by design', NULL),
    ('IM2', 'software architecture and pattern design', NULL),
    ('IM2', 'digital business', NULL),
    ('IM2', 'foundations of machine learning', NULL),
    ('IM2', 'deep learning', NULL),
    ('IM2', 'information systems security and privacy', NULL),
    ('IM2', 'information systems design and big data', NULL),
    ('IM2', 'ambient intelligence', NULL),
    ('IM2', 'tirocinio', NULL),
    ('IM2', 'prova finale', NULL),

    ('IM3', 'software architecture and pattern design', NULL),
    ('IM3', 'artificial intelligence for automation', NULL),
    ('IM3', 'computer vision', NULL),
    ('IM3', 'engineered intelligent systems', NULL),
    ('IM3', 'digital business', NULL),
    ('IM3', 'advanced data acquisition and intelligent data processing', NULL),
    ('IM3', 'digital programmable systems', NULL),
    ('IM3', 'foundations of machine learning', NULL),
    ('IM3', 'ambient intelligence', NULL),
    ('IM3', 'information systems design and big data', NULL),
    ('IM3', 'human-machine interaction and data visualization', NULL),
    ('IM3', 'tirocinio', NULL),
    ('IM3', 'prova finale', NULL);

INSERT INTO academic.curriculum_courses (curriculum_id, course_id, degree_course_id, year_of_study)
SELECT cu.id, c.id, d.id, p.year_of_study
FROM s23_planned p
JOIN s23_curriculum cu ON cu.key = p.curriculum
JOIN s23_degree d ON d.key = cu.degree
JOIN academic.courses c ON c.degree_course_id = d.id AND c.name = p.course;

-- ------------------------------------------------------------
-- 3. THE ELECTIVE SLOTS
-- ------------------------------------------------------------

-- option_group: the courses the slot is limited to, null for a free choice
CREATE TEMP TABLE s23_slot (
    curriculum text, position int, year_of_study int, semester int, cfu int, option_group text, id uuid DEFAULT gen_random_uuid()
) ON COMMIT DROP;
INSERT INTO s23_slot (curriculum, position, year_of_study, semester, cfu, option_group) VALUES
    ('GL1', 1, 3, 1, 6, NULL), ('GL1', 2, 3, 2, 6, NULL),
    ('GL2', 1, 3, 1, 6, NULL), ('GL2', 2, 3, 2, 6, NULL),
    ('GL3', 1, 3, 1, 6, NULL), ('GL3', 2, 3, 2, 6, NULL),
    ('IL1', 1, 3, 2, 6, NULL), ('IL1', 2, 3, 2, 6, NULL),
    ('IL2', 1, 3, 1, 6, NULL), ('IL2', 2, 3, 2, 6, NULL),
    ('IM1', 1, 1, 1, 6, NULL), ('IM1', 2, 2, 2, 6, NULL),
    ('IM2', 1, 1, 1, 6, NULL), ('IM2', 2, 2, 2, 6, NULL),
    ('IM3', 1, 1, 1, 6, NULL), ('IM3', 2, 2, 2, 6, NULL),
    ('GM1', 1, 1, 2, 6, 'operations'), ('GM1', 2, 1, 2, 6, 'operations'), ('GM1', 3, 1, 2, 6, NULL),
    ('GM1', 4, 2, 1, 12, 'economics'), ('GM1', 5, 2, 1, 6, 'systems'), ('GM1', 6, 2, 1, 6, 'systems'), ('GM1', 7, 2, 2, 6, NULL),
    ('GM2', 1, 1, 2, 6, 'processes'), ('GM2', 2, 1, 2, 6, 'processes'), ('GM2', 3, 1, 2, 6, NULL),
    ('GM2', 4, 2, 1, 6, 'simulation'), ('GM2', 5, 2, 1, 6, 'logistics'), ('GM2', 6, 2, 2, 6, NULL);

INSERT INTO academic.curriculum_slots (id, curriculum_id, position, year_of_study, semester, cfu)
SELECT s.id, cu.id, s.position, s.year_of_study, s.semester, s.cfu
FROM s23_slot s JOIN s23_curriculum cu ON cu.key = s.curriculum;

INSERT INTO academic.curriculum_slot_options (slot_id, course_id)
SELECT s.id, c.id
FROM s23_slot s
JOIN s23_curriculum cu ON cu.key = s.curriculum
JOIN s23_degree d ON d.key = cu.degree
JOIN (VALUES
    ('operations', 'laboratorio di miglioramento continuo della sostenibilità dei processi'),
    ('operations', 'gestione della supply chain'),
    ('operations', 'lean production'),
    ('operations', 'affidabilità e manutenzione dei sistemi'),
    ('economics', 'finanza e business planning'),
    ('economics', 'economia e gestione dell''innovazione'),
    ('systems', 'analisi e simulazione dei sistemi'),
    ('systems', 'logistica industriale'),
    ('systems', 'sicurezza e salute del lavoro'),
    ('systems', 'modellazione dei sistemi produttivi'),
    ('processes', 'lean production'),
    ('processes', 'laboratorio di miglioramento continuo della sostenibilità dei processi'),
    ('processes', 'affidabilità e manutenzione dei sistemi'),
    ('simulation', 'analisi e simulazione dei sistemi'),
    ('simulation', 'fondamenti di internet of things'),
    ('logistics', 'logistica industriale'),
    ('logistics', 'modellazione dei sistemi produttivi')
) AS o(option_group, course) ON o.option_group = s.option_group
JOIN academic.courses c ON c.degree_course_id = d.id AND c.name = o.course;

-- ------------------------------------------------------------
-- 4. A STUDENT WITH CHOICES TO MAKE
--
--   100016  INGEGNERIA GESTIONALE MAGISTRALE, "Gestione delle operations", enrolled this academic year: one elective
--           chosen, six still empty. Password: UniJourney2026! Skipped when the id, username, tax code or
--           register is taken.
-- ------------------------------------------------------------

CREATE EXTENSION IF NOT EXISTS pgcrypto;

DO $$
DECLARE
    v_account  uuid := '77777777-0000-4000-8000-000000000016';
    v_plan     uuid := '88888888-0000-4000-8000-000000000016';
    v_username text := 'sofia.marchetti@unijourney.test';
    v_tax_code text := 'MRCSFO03C52A662K';
    v_october  date := make_date(extract(year FROM CURRENT_DATE)::int
                                 - CASE WHEN extract(month FROM CURRENT_DATE) >= 10 THEN 0 ELSE 1 END, 10, 1);
    v_course   uuid;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM s23_degree WHERE key = 'GM')
       OR EXISTS (SELECT 1 FROM auth.users WHERE id = v_account
                     OR (deleted = false AND (username = v_username OR tax_code = v_tax_code)))
       OR EXISTS (SELECT 1 FROM people.students WHERE register = '100016') THEN
        RAISE NOTICE 'V1023: account, register or degree course not available, student skipped';
        RETURN;
    END IF;

    INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, phone,
                            street, city, country, zip_code, deleted, created_at, updated_at, version)
    VALUES (v_account, v_username, 'Sofia', 'Marchetti', '2003-03-12', v_tax_code, '+393479990016',
            'Via Giovanni Amendola 126', 'Bari', 'Italy', '70126', false, v_october, NOW(), 0);
    INSERT INTO auth.user_roles (user_id, role) VALUES (v_account, 'STUDENT');
    INSERT INTO auth.credentials (user_id, password, enabled, locked, credentials_expiration_date,
                                  failed_login_attempts, last_failed_login)
    VALUES (v_account, crypt('UniJourney2026!', gen_salt('bf', 12)), true, false, '2090-01-01', 0, NULL);
    INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
    SELECT user_id, password, NOW() FROM auth.credentials WHERE user_id = v_account;

    -- the plan, copied from the curriculum as the application does
    INSERT INTO study.study_plans (study_plan_id, version, ordering, curriculum)
    SELECT v_plan, 0, 'ORD270', name FROM s23_curriculum WHERE key = 'GM1';
    INSERT INTO study.study_plan_courses (study_plan_id, course_id)
    SELECT v_plan, cc.course_id
    FROM academic.curriculum_courses cc JOIN s23_curriculum cu ON cu.id = cc.curriculum_id
    WHERE cu.key = 'GM1';
    INSERT INTO study.study_plan_slots (id, study_plan_id, position, year_of_study, semester, cfu)
    SELECT gen_random_uuid(), v_plan, position, year_of_study, semester, cfu FROM s23_slot WHERE curriculum = 'GM1';
    INSERT INTO study.study_plan_slot_options (slot_id, course_id)
    SELECT mine.id, o.course_id
    FROM study.study_plan_slots mine
    JOIN s23_slot s ON s.curriculum = 'GM1' AND s.position = mine.position
    JOIN academic.curriculum_slot_options o ON o.slot_id = s.id
    WHERE mine.study_plan_id = v_plan;

    SELECT c.id INTO v_course
    FROM academic.courses c JOIN s23_degree d ON d.id = c.degree_course_id
    WHERE d.key = 'GM' AND c.name = 'lean production';
    INSERT INTO study.study_plan_courses (study_plan_id, course_id) VALUES (v_plan, v_course);
    INSERT INTO study.study_plan_placements (study_plan_id, course_id, year_of_study) VALUES (v_plan, v_course, 1);
    UPDATE study.study_plan_slots SET course_id = v_course WHERE study_plan_id = v_plan AND position = 1;

    INSERT INTO people.students (id, account_id, register, degree_course_id, study_plan_id, status, is_current, enrolled_on)
    SELECT v_account, v_account, '100016', id, v_plan, 'ACTIVE', true, v_october FROM s23_degree WHERE key = 'GM';
END;
$$;
