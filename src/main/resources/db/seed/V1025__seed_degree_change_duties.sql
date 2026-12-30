-- ============================================================
-- V1025 (dev seed): who evaluates the requests to change degree course (V33)
--
-- Without anybody entrusted, a degree course is not among the destinations a student can ask for. Two professors for
-- each level, so that every seeded student has somewhere to go.
-- ============================================================

INSERT INTO people.professor_duties (degree_course_id, duty, professor_id)
SELECT dc.id, 'DEGREE_CHANGES', p.id
FROM (VALUES
    ('INGEGNERIA GESTIONALE', 'GF31KL07'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'GF31KL07'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'CC53PR29'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'CC53PR29')
) AS v(degree_course, professor)
JOIN academic.degree_courses dc ON dc.name = v.degree_course
JOIN people.professors p ON p.professor_code = v.professor
ON CONFLICT DO NOTHING;
