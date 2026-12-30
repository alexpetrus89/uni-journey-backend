-- ============================================================
-- V1024 (dev seed): what the panel of the curricula needs (V33, V35)
-- ============================================================

UPDATE academic.courses SET activity = 'INTERNSHIP' WHERE name = 'tirocinio';
UPDATE academic.courses SET activity = 'FINAL_EXAM' WHERE name IN ('prova finale', 'tesi magistrale');

-- The regolamento 2025/26 of INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE has the internship only in a curriculum we do not
-- have. In the catalogue it lets a new curriculum hold one; the two of V1023 stay as they are.
INSERT INTO academic.courses (id, miur_course_code, name, type, cfu, year_of_study, semester, mandatory_course, activity, degree_course_id)
SELECT gen_random_uuid(), 'INF-' || gen_random_uuid(), 'tirocinio', 'ING_INFORMATICA', 6, 3, 2, false, 'INTERNSHIP', id
FROM academic.degree_courses WHERE name = 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE'
ON CONFLICT (name, degree_course_id) DO NOTHING;

-- marco.esposito looks after the two bachelors
INSERT INTO people.professor_duties (degree_course_id, duty, professor_id)
SELECT d.id, 'CURRICULA', p.id
FROM academic.degree_courses d, people.professors p
WHERE d.name IN ('INGEGNERIA GESTIONALE', 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE') AND p.professor_code = 'ME42NB18'
ON CONFLICT DO NOTHING;

-- a draft half way: the first two years of the other curricula, the final exam, and nothing else yet
INSERT INTO academic.curriculum_drafts (id, degree_course_id, name, description, content, updated_at)
SELECT '77777777-0000-4000-8000-000000000001', d.id, 'Reti e sicurezza', 'Reti di telecomunicazioni e sicurezza informatica.',
       jsonb_build_object('courses', jsonb_agg(jsonb_build_object('course', c.id, 'year', null)),
                          'slots', '[{"year": 3, "semester": 2, "cfu": 6, "options": []}]'::jsonb),
       now()
FROM academic.degree_courses d
JOIN academic.curricula cu ON cu.degree_course_id = d.id AND cu.position = 1
JOIN academic.curriculum_courses cc ON cc.curriculum_id = cu.id
JOIN academic.courses c ON c.id = cc.course_id
WHERE d.name = 'INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE' AND (c.year_of_study < 3 OR c.activity = 'FINAL_EXAM')
GROUP BY d.id;
