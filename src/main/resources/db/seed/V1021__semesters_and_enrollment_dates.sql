-- ============================================================
-- V1021 (dev seed): semester of the lectures (V30) and enrollment dates that agree with it
--
-- The four Politecnico di Bari degree courses (V1015) follow the regolamenti 2025/2026; where the
-- plan is not clear, and for the other degree courses, the semester is only plausible: "... 2" after
-- "... 1", thesis and internship last, about half of the CFU of the year each.
--
-- The seeded students were enrolled a month before their first exam: now that an exam opens after the
-- lectures of its semester, they would have taken exams they could not take, and could book nothing.
-- Their enrollment goes back to the academic year that makes their history possible.
-- ============================================================

CREATE TEMP TABLE s21_first (degree text, course text) ON COMMIT DROP;
INSERT INTO s21_first VALUES
    ('INGEGNERIA GESTIONALE', 'analisi matematica'),
    ('INGEGNERIA GESTIONALE', 'geometria ed algebra'),
    ('INGEGNERIA GESTIONALE', 'informatica per l''ingegneria'),
    ('INGEGNERIA GESTIONALE', 'elementi di meccanica delle macchine e scienza delle costruzioni'),
    ('INGEGNERIA GESTIONALE', 'tecnologia meccanica e dei materiali'),
    ('INGEGNERIA GESTIONALE', 'principi di ingegneria elettrica'),
    ('INGEGNERIA GESTIONALE', 'business data analytics'),
    ('INGEGNERIA GESTIONALE', 'risk management'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'sistemi informativi'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'controllo di gestione'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'marketing e customer analytics'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'economia e gestione dell''innovazione'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'logistica industriale'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'analisi e simulazione dei sistemi'),
    ('INGEGNERIA GESTIONALE MAGISTRALE', 'pianificazione energetica ed ambientale'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'geometria e algebra'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'analisi matematica'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'elettrotecnica'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'metodi della fisica quantistica per l''ingegneria informatica'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di telecomunicazioni'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'calcolatori elettronici'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti della misurazione'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'reti di telecomunicazioni'),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'meccanica applicata'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'statistical and mathematical methods for artificial intelligence'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'computer vision'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'foundations of machine learning'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'deep learning'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'satellite systems for remote sensing and geolocation'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'information retrieval and personalization'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'ambient intelligence'),
    ('INGEGNERIA INFORMATICA MAGISTRALE', 'information systems design and big data');

UPDATE academic.courses c
SET semester = CASE WHEN EXISTS (SELECT 1 FROM s21_first f WHERE f.degree = dc.name AND f.course = c.name) THEN 1 ELSE 2 END
FROM academic.degree_courses dc
WHERE dc.id = c.degree_course_id AND c.semester IS NULL
  AND dc.name IN (SELECT degree FROM s21_first);

-- modules taught before the rest of their course: the others follow it (second semester)
UPDATE academic.course_modules m
SET semester = 1
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE c.id = m.course_id
  AND (dc.name, c.name, m.position) IN (VALUES
    ('INGEGNERIA GESTIONALE', 'progettazione, qualità e sostenibilità dei processi produttivi', 1),
    ('INGEGNERIA GESTIONALE', 'impianti industriali e sicurezza del lavoro', 1),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fisica generale', 1),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'sistemi operativi', 1),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'fondamenti di automatica', 1),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'laboratorio di programmazione', 1),
    ('INGEGNERIA INFORMATICA E DELL''AUTOMAZIONE', 'ingegneria del software e fondamenti web', 1));

-- the other degree courses
UPDATE academic.courses c
SET semester = CASE WHEN o.cfu_before < o.cfu_of_year / 2.0 THEN 1 ELSE 2 END
FROM (
    SELECT id,
           coalesce(sum(cfu) OVER (w ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING), 0) AS cfu_before,
           sum(cfu) OVER (PARTITION BY degree_course_id, year_of_study) AS cfu_of_year
    FROM academic.courses
    WHERE semester IS NULL
    WINDOW w AS (PARTITION BY degree_course_id, year_of_study
                 ORDER BY name ~* '(tirocinio|prova finale|tesi)', name ~ ' 2$', name)
) o
WHERE o.id = c.id;

-- ------------------------------------------------------------
-- ENROLLMENT DATES
-- ------------------------------------------------------------

-- academic year of a date, by its first calendar year
CREATE FUNCTION pg_temp.s21_year(p_date date) RETURNS int LANGUAGE sql AS $$
    SELECT extract(year FROM p_date)::int - CASE WHEN extract(month FROM p_date) >= 9 THEN 0 ELSE 1 END;
$$;

-- the last academic year in which one could enroll and sit on p_date the exam of a course of that year and
-- semester (lectures end on 8 January and 11 June: app.exams.* in application.properties)
CREATE FUNCTION pg_temp.s21_enrollment(p_date date, p_year int, p_semester int) RETURNS int LANGUAGE sql AS $$
    SELECT y - (p_year - 1)
           - CASE WHEN p_date > CASE p_semester WHEN 1 THEN make_date(y + 1, 1, 8) ELSE make_date(y + 1, 6, 11) END THEN 0 ELSE 1 END
    FROM (SELECT pg_temp.s21_year(p_date) AS y) a;
$$;

WITH plan AS (
    SELECT s.id AS career, s.register, c.id AS course_id, c.semester, coalesce(p.year_of_study, c.year_of_study) AS year
    FROM people.students s
    JOIN study.study_plan_courses pc ON pc.study_plan_id = s.study_plan_id
    JOIN academic.courses c ON c.id = pc.course_id
    LEFT JOIN study.study_plan_placements p ON p.study_plan_id = s.study_plan_id AND p.course_id = c.id
    WHERE s.status = 'ACTIVE' AND NOT s.deleted
), exam AS (
    SELECT plan.career, plan.year, coalesce(m.semester, plan.semester, 2) AS semester, a.date, r.register IS NOT NULL AS booked,
           EXISTS (SELECT 1 FROM academic.examinations e WHERE e.register = plan.register AND e.course_id = plan.course_id) AS passed
    FROM plan
    JOIN academic.examination_appeals a ON a.course_id = plan.course_id
    LEFT JOIN academic.course_modules m ON m.id = a.module_id
    LEFT JOIN academic.examination_appeal_registers r
           ON r.examination_appeal_id = a.examination_appeal_id AND r.register = plan.register
), reached AS (
    SELECT career, max(year) AS year FROM exam WHERE booked GROUP BY career
), wanted AS (
    -- the exams taken or booked, and the open ones of the years the student has reached
    SELECT e.career, make_date(min(pg_temp.s21_enrollment(e.date, e.year, e.semester)), 10, 1) AS enrolled_on
    FROM exam e JOIN reached USING (career)
    WHERE e.booked OR (e.date > CURRENT_DATE AND NOT e.passed AND e.year <= reached.year)
    GROUP BY e.career
)
UPDATE people.students s
SET enrolled_on = w.enrolled_on
FROM wanted w
WHERE w.career = s.id
  AND pg_temp.s21_year(w.enrolled_on) < pg_temp.s21_year(s.enrolled_on)
  -- a master cannot start before the bachelor ends: that student has exams not open yet, a case worth seeing
  AND NOT EXISTS (SELECT 1 FROM people.students b WHERE b.account_id = s.account_id AND b.graduated_on > w.enrolled_on);
