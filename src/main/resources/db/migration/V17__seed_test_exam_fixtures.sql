-- ============================================================
-- V17: Exam fixtures for manual QA (available/booked appeals,
-- passed/failed outcomes, booklet entries).
--
-- V14 already tried to seed this, but at that point
-- academic.courses was still empty (see V15's header for why),
-- so every INSERT...SELECT in V14 matched zero rows and silently
-- inserted nothing. V14 is already applied and must not be edited
-- (Flyway checksums); this migration repeats its exam-fixture
-- section here, now that V15/V16 have populated courses and
-- study_plan_courses for real.
--
-- (V14's password/credentials update for the 5 seeded accounts
-- was NOT course-dependent and already succeeded - test password
-- for all of them remains: UniJourney2026!)
-- ============================================================

-- ------------------------------------------------------------
-- BRANT BJORK (register 100001, INGEGNERIA GESTIONALE MAGISTRALE)
-- ------------------------------------------------------------

-- Appeal available (not booked by anyone) -> GET /examination-appeal/available
INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
SELECT c.id, DATE '2026-12-22', 'Appello ordinario - sessione invernale', c.professor_code
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'project management avanzato';

-- Appeal booked, outcome not yet registered -> GET /examination-appeal/booked (pending grade)
WITH new_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-12-10', 'Appello ordinario - sessione invernale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'big data analytics'
    RETURNING examination_appeal_id
)
INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
SELECT examination_appeal_id, '100001' FROM new_appeal;

-- Past appeal, booked and PASSED (with honors) -> outcome + booklet entry
WITH past_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-11-05', 'Appello straordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'supply chain management avanzato'
    RETURNING examination_appeal_id
), past_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100001' FROM past_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT true, examination_appeal_id, 30, true, 'Prova eccellente, piena padronanza della materia.', true, register, true
FROM past_register;

INSERT INTO academic.examinations (
    id, course_id, course_name_snapshot, examination_date, grade, register,
    student_first_name, student_last_name, with_honors
)
SELECT gen_random_uuid(), c.id, c.name, DATE '2026-11-05', 30, '100001', 'Brant', 'Bjork', true
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'supply chain management avanzato';

-- Past appeal, booked and FAILED -> outcome only, no booklet entry
WITH failed_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-10-20', 'Appello ordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA GESTIONALE MAGISTRALE' AND c.name = 'industria 4.0 e fabbrica digitale'
    RETURNING examination_appeal_id
), failed_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100001' FROM failed_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT false, examination_appeal_id, 16, true, 'Voto insufficiente, esame da ripetere.', true, register, false
FROM failed_register;


-- ------------------------------------------------------------
-- SOFIA ROMANO (register 100002, INGEGNERIA INFORMATICA MAGISTRALE)
-- ------------------------------------------------------------

-- Appeal available (not booked by anyone)
INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
SELECT c.id, DATE '2026-12-19', 'Appello ordinario - sessione invernale', c.professor_code
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'cybersecurity avanzata';

-- Appeal booked, outcome not yet registered (pending grade)
WITH new_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-12-12', 'Appello ordinario - sessione invernale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'machine learning e deep learning'
    RETURNING examination_appeal_id
)
INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
SELECT examination_appeal_id, '100002' FROM new_appeal;

-- Past appeal, booked and PASSED -> outcome + booklet entry
WITH past_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-11-10', 'Appello straordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'basi di dati avanzate'
    RETURNING examination_appeal_id
), past_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100002' FROM past_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT true, examination_appeal_id, 28, true, 'Ottima prova, buona padronanza degli argomenti.', true, register, false
FROM past_register;

INSERT INTO academic.examinations (
    id, course_id, course_name_snapshot, examination_date, grade, register,
    student_first_name, student_last_name, with_honors
)
SELECT gen_random_uuid(), c.id, c.name, DATE '2026-11-10', 28, '100002', 'Sofia', 'Romano', false
FROM academic.courses c
JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'basi di dati avanzate';

-- Past appeal, booked and FAILED -> outcome only, no booklet entry
WITH failed_appeal AS (
    INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
    SELECT c.id, DATE '2026-10-25', 'Appello ordinario - sessione autunnale', c.professor_code
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = 'INGEGNERIA INFORMATICA MAGISTRALE' AND c.name = 'cloud e edge computing'
    RETURNING examination_appeal_id
), failed_register AS (
    INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
    SELECT examination_appeal_id, '100002' FROM failed_appeal
    RETURNING examination_appeal_id, register
)
INSERT INTO academic.examination_outcomes (
    accepted, examination_appeal_id, grade, graded, message, present, register, with_honors
)
SELECT false, examination_appeal_id, 15, true, 'Preparazione insufficiente, esame da ripetere.', true, register, false
FROM failed_register;
