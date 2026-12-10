-- ============================================================
-- V1011 (dev seed): every degree course adds up to its CFU
--
-- A student's initial study plan holds all the courses of the degree course,
-- so the catalogue of a degree course must add up to 180 CFU for a bachelor
-- (3 years x 60) and 120 CFU for a master (2 years x 60). The V1003 seed did
-- not: this migration balances each year to 60 CFU by
--   1. moving a few courses to another year and trimming a few CFU,
--   2. adding the missing courses,
--   3. adding the new courses to the study plans of the students already
--      enrolled in those degree courses,
--   4. giving the courses of each area to the professors of V1010 (only the
--      courses without appeals, so existing appeals keep their professor).
-- ============================================================

-- ------------------------------------------------------------
-- 1. MOVES AND CFU TRIMS (excess years)
-- ------------------------------------------------------------

CREATE FUNCTION pg_temp.set_course(p_degree text, p_course text, p_year int, p_cfu int)
RETURNS void LANGUAGE sql AS $$
    UPDATE academic.courses c
    SET year_of_study = COALESCE(p_year, c.year_of_study),
        cfu           = COALESCE(p_cfu, c.cfu),
        version       = c.version + 1
    FROM academic.degree_courses dc
    WHERE dc.id = c.degree_course_id
      AND dc.name = p_degree
      AND c.name = p_course;
$$;

-- INGEGNERIA CIVILE: year 2 had 78 CFU
SELECT pg_temp.set_course('INGEGNERIA CIVILE', 'analisi matematica 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA CIVILE', 'calcolo numerico', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA CIVILE', 'topografia e cartografia', 1, NULL);

-- INGEGNERIA DELL'AUTOMAZIONE: year 3 had 63 CFU
SELECT pg_temp.set_course('INGEGNERIA DELL''AUTOMAZIONE', 'visione artificiale', 2, NULL);

-- INGEGNERIA DELLE TELECOMUNICAZIONI: year 2 had 63 CFU
SELECT pg_temp.set_course('INGEGNERIA DELLE TELECOMUNICAZIONI', 'analisi matematica 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA DELLE TELECOMUNICAZIONI', 'fisica generale 2', 1, NULL);

-- INGEGNERIA ELETTRICA: year 3 had 63 CFU
SELECT pg_temp.set_course('INGEGNERIA ELETTRICA', 'analisi matematica 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA ELETTRICA', 'fisica generale 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA ELETTRICA', 'trasmissione e distribuzione energia', 2, NULL);

-- INGEGNERIA ELETTRONICA: year 2 had 66 CFU
SELECT pg_temp.set_course('INGEGNERIA ELETTRONICA', 'analisi matematica 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA ELETTRONICA', 'fisica generale 2', 1, NULL);

-- INGEGNERIA GESTIONALE: year 1 had 69 CFU
SELECT pg_temp.set_course('INGEGNERIA GESTIONALE', 'calcolo numerico', 3, NULL);
SELECT pg_temp.set_course('INGEGNERIA GESTIONALE', 'inglese tecnico', 3, NULL);

-- INGEGNERIA INFORMATICA: 192 CFU, year 2 had 81
SELECT pg_temp.set_course('INGEGNERIA INFORMATICA', 'analisi matematica 1', NULL, 9);
SELECT pg_temp.set_course('INGEGNERIA INFORMATICA', 'analisi matematica 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA INFORMATICA', 'statistica e probabilità', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA INFORMATICA', 'ingegneria del software', NULL, 6);
SELECT pg_temp.set_course('INGEGNERIA INFORMATICA', 'reti di calcolatori', NULL, 6);
SELECT pg_temp.set_course('INGEGNERIA INFORMATICA', 'sistemi operativi', NULL, 6);

-- INGEGNERIA MECCANICA: 189 CFU, year 2 had 87
SELECT pg_temp.set_course('INGEGNERIA MECCANICA', 'chimica generale', NULL, 6);
SELECT pg_temp.set_course('INGEGNERIA MECCANICA', 'analisi matematica 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA MECCANICA', 'fisica generale 2', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA MECCANICA', 'statistica e probabilità', 1, NULL);
SELECT pg_temp.set_course('INGEGNERIA MECCANICA', 'principi di ingegneria elettrica', 3, NULL);
SELECT pg_temp.set_course('INGEGNERIA MECCANICA', 'fisica tecnica', NULL, 6);
SELECT pg_temp.set_course('INGEGNERIA MECCANICA', 'metallurgia e scienza dei materiali', NULL, 6);

-- INGEGNERIA GESTIONALE MAGISTRALE: 120 CFU, but 51 + 69
SELECT pg_temp.set_course('INGEGNERIA GESTIONALE MAGISTRALE', 'project management avanzato', 1, NULL);


-- ------------------------------------------------------------
-- 2. MISSING COURSES
-- ------------------------------------------------------------

CREATE TEMPORARY TABLE seed_new_courses (
    degree_name      text,
    year_of_study    int,
    name             text,
    type             text,
    cfu              int,
    mandatory_course boolean,
    professor_code   text
);

INSERT INTO seed_new_courses VALUES
    ('INGEGNERIA AEROSPAZIALE', 1, 'disegno tecnico aeronautico', 'DISEGNO', 9, true, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE', 1, 'meccanica razionale', 'MATEMATICA', 9, true, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE', 1, 'calcolo numerico', 'MATEMATICA', 6, true, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE', 1, 'laboratorio di programmazione scientifica', 'INFORMATICA', 3, true, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE', 2, 'sicurezza nei luoghi di lavoro', 'ALTRO', 3, true, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE', 3, 'dinamica e controllo di assetto', 'ING_MECCANICA', 6, false, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE', 3, 'sistemi propulsivi spaziali', 'ING_MECCANICA', 6, false, 'PG86WX52'),
    ('INGEGNERIA AMBIENTALE', 1, 'fisica generale 2', 'FISICA', 6, true, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE', 1, 'disegno tecnico e cartografia', 'DISEGNO', 6, true, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE', 1, 'biologia generale', 'BIOLOGIA', 6, true, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE', 1, 'laboratorio di matlab', 'INFORMATICA', 3, true, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE', 2, 'fondamenti di geotecnica', 'ING_CIVILE', 6, true, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE', 3, 'sistemi informativi territoriali', 'ING_AMBIENTALE', 6, false, 'CC53PR29'),
    ('INGEGNERIA BIOMEDICA', 1, 'chimica organica e biochimica', 'CHIMICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 1, 'anatomia umana', 'BIOLOGIA', 6, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 1, 'laboratorio di matlab', 'INFORMATICA', 3, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 2, 'elettrotecnica', 'ING_ELETTRICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 2, 'calcolo numerico', 'MATEMATICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 3, 'bioingegneria della riabilitazione', 'ING_DEI_SISTEMI', 6, false, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 3, 'strumentazione biomedica', 'ING_ELETTRONICA', 9, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 3, 'informatica medica', 'ING_INFORMATICA', 6, false, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA', 3, 'sicurezza nei luoghi di lavoro', 'ALTRO', 3, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA', 1, 'disegno tecnico industriale', 'DISEGNO', 6, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA', 1, 'laboratorio di matlab', 'INFORMATICA', 3, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA', 2, 'scienza e tecnologia dei materiali', 'ING_DEI_MATERIALI', 6, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA', 2, 'elettrotecnica', 'ING_ELETTRICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA', 3, 'controllo dei processi chimici', 'ING_DEI_PROCESSI', 6, false, 'EM75UV41'),
    ('INGEGNERIA CHIMICA', 3, 'chimica industriale', 'CHIMICA', 6, false, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 1, 'chimica organica e biochimica', 'CHIMICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 1, 'disegno tecnico per dispositivi medici', 'DISEGNO', 6, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 1, 'programmazione in python', 'INFORMATICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 2, 'elettrotecnica', 'ING_ELETTRICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 2, 'sensori e trasduttori biomedici', 'ING_ELETTRONICA', 6, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 2, 'sicurezza nei luoghi di lavoro', 'ALTRO', 3, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 3, 'gestione delle tecnologie sanitarie', 'ING_GESTIONALE', 6, false, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI', 3, 'robotica medica', 'ING_DEI_SISTEMI', 6, false, 'EM75UV41'),
    ('INGEGNERIA EDILE', 1, 'fisica generale 2', 'FISICA', 6, true, 'CC53PR29'),
    ('INGEGNERIA EDILE', 1, 'storia dell''architettura', 'ALTRO', 6, true, 'CC53PR29'),
    ('INGEGNERIA EDILE', 1, 'calcolo numerico', 'MATEMATICA', 6, true, 'CC53PR29'),
    ('INGEGNERIA EDILE', 2, 'sicurezza nei luoghi di lavoro', 'ALTRO', 3, true, 'CC53PR29'),
    ('INGEGNERIA EDILE', 3, 'progettazione di edifici sostenibili', 'ING_CIVILE', 6, false, 'CC53PR29'),
    ('INGEGNERIA CIVILE', 1, 'laboratorio di matlab', 'INFORMATICA', 3, true, 'CC53PR29'),
    ('INGEGNERIA DELL''AUTOMAZIONE', 1, 'laboratorio di matlab', 'INFORMATICA', 3, true, 'DR64ST30'),
    ('INGEGNERIA DELL''AUTOMAZIONE', 2, 'teoria dei sistemi', 'ING_INFORMATICA', 6, true, 'DR64ST30'),
    ('INGEGNERIA DELL''AUTOMAZIONE', 2, 'meccanica applicata alle macchine', 'ING_MECCANICA', 6, true, 'DR64ST30'),
    ('INGEGNERIA DELL''AUTOMAZIONE', 3, 'sicurezza nei luoghi di lavoro', 'ALTRO', 3, true, 'DR64ST30'),
    ('INGEGNERIA DELLE TELECOMUNICAZIONI', 1, 'calcolo numerico', 'MATEMATICA', 6, true, 'DR64ST30'),
    ('INGEGNERIA DELLE TELECOMUNICAZIONI', 2, 'elettronica digitale', 'ING_ELETTRONICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA DELLE TELECOMUNICAZIONI', 3, 'comunicazioni ottiche', 'ING_INFORMATICA', 9, false, 'DR64ST30'),
    ('INGEGNERIA ELETTRICA', 1, 'laboratorio di matlab', 'INFORMATICA', 3, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRICA', 2, 'fisica tecnica', 'FISICA', 6, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRICA', 2, 'meccanica applicata alle macchine', 'ING_MECCANICA', 6, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRICA', 3, 'sicurezza nei luoghi di lavoro', 'ALTRO', 3, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRONICA', 1, 'programmazione in c', 'INFORMATICA', 6, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRONICA', 2, 'elettrotecnica', 'ING_ELETTRICA', 6, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRONICA', 3, 'sicurezza nei luoghi di lavoro', 'ALTRO', 3, true, 'DR64ST30'),
    ('INGEGNERIA GESTIONALE', 3, 'sistemi informativi aziendali', 'ING_GESTIONALE', 6, false, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE MAGISTRALE', 1, 'meccanica del volo avanzata', 'ING_MECCANICA', 9, true, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE MAGISTRALE', 1, 'fluidodinamica computazionale', 'ING_MECCANICA', 9, true, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE MAGISTRALE', 1, 'dinamica strutturale aerospaziale', 'ING_MECCANICA', 6, false, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 12, false, 'PG86WX52'),
    ('INGEGNERIA AEROSPAZIALE MAGISTRALE', 2, 'avionica e sistemi di bordo', 'ING_ELETTRONICA', 6, false, 'PG86WX52'),
    ('INGEGNERIA AMBIENTALE MAGISTRALE', 1, 'idrologia e rischio idraulico', 'ING_AMBIENTALE', 9, true, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE MAGISTRALE', 1, 'trattamento avanzato delle acque reflue', 'ING_AMBIENTALE', 9, true, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE MAGISTRALE', 1, 'valutazione del ciclo di vita', 'ING_AMBIENTALE', 9, false, 'CC53PR29'),
    ('INGEGNERIA AMBIENTALE MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 9, false, 'CC53PR29'),
    ('INGEGNERIA BIOMEDICA MAGISTRALE', 1, 'biomeccanica avanzata', 'ING_DEI_SISTEMI', 9, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA MAGISTRALE', 1, 'elaborazione avanzata di bioimmagini', 'ING_INFORMATICA', 9, true, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA MAGISTRALE', 1, 'biosensori e nanobiotecnologie', 'ING_ELETTRONICA', 9, false, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 12, false, 'EM75UV41'),
    ('INGEGNERIA BIOMEDICA MAGISTRALE', 2, 'ulteriori conoscenze professionalizzanti', 'ALTRO', 3, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA MAGISTRALE', 1, 'fenomeni di trasporto avanzati', 'ING_DEI_PROCESSI', 9, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA MAGISTRALE', 1, 'progettazione di impianti chimici', 'ING_DEI_PROCESSI', 9, true, 'EM75UV41'),
    ('INGEGNERIA CHIMICA MAGISTRALE', 1, 'catalisi industriale', 'CHIMICA', 9, false, 'EM75UV41'),
    ('INGEGNERIA CHIMICA MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 12, false, 'EM75UV41'),
    ('INGEGNERIA CHIMICA MAGISTRALE', 2, 'ulteriori conoscenze professionalizzanti', 'ALTRO', 3, true, 'EM75UV41'),
    ('INGEGNERIA CIVILE MAGISTRALE', 1, 'meccanica computazionale delle strutture', 'ING_CIVILE', 9, true, 'CC53PR29'),
    ('INGEGNERIA CIVILE MAGISTRALE', 1, 'infrastrutture viarie avanzate', 'ING_CIVILE', 9, false, 'CC53PR29'),
    ('INGEGNERIA CIVILE MAGISTRALE', 1, 'monitoraggio strutturale', 'ING_CIVILE', 6, false, 'CC53PR29'),
    ('INGEGNERIA CIVILE MAGISTRALE', 2, 'ulteriori conoscenze professionalizzanti', 'ALTRO', 3, true, 'CC53PR29'),
    ('INGEGNERIA DEI SISTEMI MEDICALI MAGISTRALE', 1, 'elaborazione di dati clinici', 'ING_INFORMATICA', 9, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI MAGISTRALE', 1, 'dispositivi medici attivi', 'ING_ELETTRONICA', 9, true, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI MAGISTRALE', 1, 'ingegneria clinica', 'ING_DEI_SISTEMI', 9, false, 'EM75UV41'),
    ('INGEGNERIA DEI SISTEMI MEDICALI MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 12, false, 'EM75UV41'),
    ('INGEGNERIA DELL''AUTOMAZIONE MAGISTRALE', 1, 'identificazione dei sistemi', 'ING_INFORMATICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA DELL''AUTOMAZIONE MAGISTRALE', 1, 'controllo ottimo', 'ING_INFORMATICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA DELL''AUTOMAZIONE MAGISTRALE', 1, 'sistemi di controllo digitale', 'ING_INFORMATICA', 9, false, 'DR64ST30'),
    ('INGEGNERIA DELL''AUTOMAZIONE MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 9, false, 'DR64ST30'),
    ('INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE', 1, 'teoria dell''informazione e codici', 'ING_INFORMATICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE', 1, 'antenne e propagazione avanzata', 'ING_ELETTRONICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE', 1, 'reti di telecomunicazioni avanzate', 'ING_INFORMATICA', 9, false, 'DR64ST30'),
    ('INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 12, false, 'DR64ST30'),
    ('INGEGNERIA EDILE MAGISTRALE', 1, 'progettazione architettonica integrata', 'ING_CIVILE', 9, true, 'CC53PR29'),
    ('INGEGNERIA EDILE MAGISTRALE', 1, 'consolidamento degli edifici esistenti', 'ING_CIVILE', 9, true, 'CC53PR29'),
    ('INGEGNERIA EDILE MAGISTRALE', 1, 'impianti per l''edilizia sostenibile', 'ING_ENERGETICA', 6, false, 'CC53PR29'),
    ('INGEGNERIA EDILE MAGISTRALE', 1, 'estimo avanzato', 'ECONOMIA', 6, false, 'CC53PR29'),
    ('INGEGNERIA EDILE MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 6, false, 'CC53PR29'),
    ('INGEGNERIA ELETTRICA MAGISTRALE', 1, 'modellistica dei sistemi elettrici', 'ING_ELETTRICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRICA MAGISTRALE', 1, 'metodi numerici per l''elettromagnetismo', 'ING_ELETTRICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRICA MAGISTRALE', 1, 'sistemi di accumulo dell''energia', 'ING_ENERGETICA', 6, false, 'DR64ST30'),
    ('INGEGNERIA ELETTRICA MAGISTRALE', 2, 'ulteriori conoscenze professionalizzanti', 'ALTRO', 3, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRONICA MAGISTRALE', 1, 'elettronica analogica avanzata', 'ING_ELETTRONICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRONICA MAGISTRALE', 1, 'sensori e sistemi mems', 'ING_ELETTRONICA', 9, true, 'DR64ST30'),
    ('INGEGNERIA ELETTRONICA MAGISTRALE', 1, 'elettronica digitale avanzata e fpga', 'ING_ELETTRONICA', 9, false, 'DR64ST30'),
    ('INGEGNERIA ELETTRONICA MAGISTRALE', 2, 'attività a scelta dello studente', 'ALTRO', 9, false, 'DR64ST30'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 1, 'algoritmi avanzati', 'ING_INFORMATICA', 9, true, 'ME42NB18'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 2, 'elaborazione del linguaggio naturale', 'ING_INFORMATICA', 6, false, 'ME42NB18'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 2, 'ingegneria del software avanzata', 'ING_INFORMATICA', 6, false, 'ME42NB18'),
    ('INGEGNERIA MECCANICA MAGISTRALE', 1, 'vibrazioni meccaniche', 'ING_MECCANICA', 9, true, 'PG86WX52'),
    ('INGEGNERIA MECCANICA MAGISTRALE', 1, 'termofluidodinamica applicata', 'ING_ENERGETICA', 9, true, 'PG86WX52'),
    ('INGEGNERIA MECCANICA MAGISTRALE', 2, 'ulteriori conoscenze professionalizzanti', 'ALTRO', 3, true, 'PG86WX52')
;

INSERT INTO academic.courses (
    id, miur_course_code, name, type, cfu, year_of_study, mandatory_course, professor_code, degree_course_id
)
SELECT
    gen_random_uuid(),
    left(n.type, 3) || '-' || gen_random_uuid(),
    n.name, n.type, n.cfu, n.year_of_study, n.mandatory_course, p.professor_code, dc.id
FROM seed_new_courses n
JOIN academic.degree_courses dc ON dc.name = n.degree_name
LEFT JOIN people.professors p ON p.professor_code = n.professor_code
ON CONFLICT (name, degree_course_id) DO NOTHING;


-- ------------------------------------------------------------
-- 3. NEW COURSES IN THE PLANS OF THE STUDENTS ALREADY ENROLLED
-- ------------------------------------------------------------

INSERT INTO study.study_plan_courses (study_plan_id, course_id)
SELECT s.study_plan_id, c.id
FROM seed_new_courses n
JOIN academic.degree_courses dc ON dc.name = n.degree_name
JOIN academic.courses c ON c.degree_course_id = dc.id AND c.name = n.name
JOIN people.students s ON s.degree_course_id = dc.id AND s.deleted = false
ON CONFLICT (study_plan_id, course_id) DO NOTHING;


-- ------------------------------------------------------------
-- 4. COURSES BY AREA TO THE PROFESSORS OF V1010
-- prof.bianchi and prof.verdi keep the two master degree courses of the
-- seeded students; a course that already has appeals keeps its professor.
-- ------------------------------------------------------------

UPDATE academic.courses c
SET professor_code = CASE
        WHEN dc.graduation_class = 'BACHELOR'
             AND c.type IN ('MATEMATICA', 'FISICA', 'CHIMICA', 'LINGUA_STRANIERA')       THEN 'GF31KL07'
        WHEN dc.name LIKE 'INGEGNERIA INFORMATICA%'                                      THEN 'ME42NB18'
        WHEN dc.name ~ '^INGEGNERIA (CIVILE|EDILE|AMBIENTALE)'                           THEN 'CC53PR29'
        WHEN dc.name ~ '^INGEGNERIA (ELETTRICA|ELETTRONICA|DELLE TELECOMUNICAZIONI|DELL''AUTOMAZIONE)' THEN 'DR64ST30'
        WHEN dc.name ~ '^INGEGNERIA (BIOMEDICA|DEI SISTEMI MEDICALI|CHIMICA)'            THEN 'EM75UV41'
        ELSE 'PG86WX52'
    END,
    version = c.version + 1
FROM academic.degree_courses dc
WHERE dc.id = c.degree_course_id
  AND dc.name NOT IN ('INGEGNERIA GESTIONALE MAGISTRALE', 'INGEGNERIA INFORMATICA MAGISTRALE')
  AND c.professor_code IN ('AB12CD34', 'EF56GH78')
  AND NOT EXISTS (SELECT 1 FROM academic.examination_appeals a WHERE a.course_id = c.id)
  AND EXISTS (SELECT 1 FROM people.professors p WHERE p.professor_code = 'GF31KL07');

DROP TABLE seed_new_courses;
