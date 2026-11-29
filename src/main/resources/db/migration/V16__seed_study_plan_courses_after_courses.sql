-- ============================================================
-- V16: Re-seed study_plan_courses now that courses actually exist
--
-- V9 ("seed study plan courses") joined academic.courses, which
-- V7 had left empty (see V15's header for the root cause). V9
-- therefore also silently inserted 0 rows. V9 is already applied
-- and must not be edited (Flyway checksums), so this migration
-- repeats its body here, after V15 has populated academic.courses.
-- ============================================================

-- =====================================================
-- INGEGNERIA GESTIONALE MAGISTRALE
-- Study Plan: aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa
-- 16 courses
-- =====================================================

INSERT INTO study.study_plan_courses (
    study_plan_id,
    course_id
)
SELECT
    'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'::uuid,
    c.id
FROM academic.courses c
JOIN academic.degree_courses dc
    ON c.degree_course_id = dc.id
WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE'
AND c.name IN (
    'analisi dei sistemi dinamici',
    'sistemi informativi aziendali',
    'supply chain management avanzato',
    'strategia e innovazione',
    'big data analytics',
    'industria 4.0 e fabbrica digitale',
    'internet of things',
    'fondamenti di cybersecurity',
    'basi di dati avanzate',
    'economia circolare e sostenibilità',
    'project management avanzato',
    'finanza aziendale',
    'logistica industriale',
    'gestione della produzione industriale',
    'tirocinio',
    'tesi magistrale'
)
ON CONFLICT (study_plan_id, course_id) DO NOTHING;


-- =====================================================
-- INGEGNERIA INFORMATICA MAGISTRALE
-- Study Plan: bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb
-- 13 courses
-- =====================================================

INSERT INTO study.study_plan_courses (
    study_plan_id,
    course_id
)
SELECT
    'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'::uuid,
    c.id
FROM academic.courses c
JOIN academic.degree_courses dc
    ON c.degree_course_id = dc.id
WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE'
AND c.name IN (
    'analisi dei sistemi dinamici',
    'sistemi informativi distribuiti',
    'machine learning e deep learning',
    'cloud e edge computing',
    'cybersecurity avanzata',
    'internet of things avanzato',
    'basi di dati avanzate',
    'compilatori e linguaggi',
    'big data e data engineering',
    'blockchain e sistemi distribuiti',
    'vision e robotica',
    'tirocinio',
    'tesi magistrale'
)
ON CONFLICT (study_plan_id, course_id) DO NOTHING;
