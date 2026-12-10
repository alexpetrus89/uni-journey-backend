-- ============================================================
-- V1013 (dev seed): exams of the V1012 students
--
-- For each student: passed exams (outcome accepted + booklet entry), failed
-- or missed exams, outcomes waiting for the student (accept or refuse),
-- exams taken and waiting for the professor's grade, booked appeals and
-- open appeals to book. Dates are relative to the day the seed runs, so a
-- fresh database always has past exams and future appeals.
-- A student skipped by V1012 is skipped here too.
-- ============================================================

-- course of a degree course, or NULL
CREATE FUNCTION pg_temp.course(p_degree text, p_course text) RETURNS uuid LANGUAGE sql AS $$
    SELECT c.id
    FROM academic.courses c
    JOIN academic.degree_courses dc ON dc.id = c.degree_course_id
    WHERE dc.name = p_degree AND c.name = p_course;
$$;

-- the appeal of a course on a date, created on first use with the course's professor
CREATE FUNCTION pg_temp.appeal(p_degree text, p_course text, p_date date) RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    v_course uuid := pg_temp.course(p_degree, p_course);
    v_appeal bigint;
BEGIN
    IF v_course IS NULL THEN
        RAISE NOTICE 'V1013: course % / % not found, skipped', p_degree, p_course;
        RETURN NULL;
    END IF;

    SELECT examination_appeal_id INTO v_appeal
    FROM academic.examination_appeals
    WHERE course_id = v_course AND date = p_date
    LIMIT 1;

    IF v_appeal IS NULL THEN
        INSERT INTO academic.examination_appeals (course_id, date, description, professor_unique_code)
        SELECT c.id, p_date,
               CASE
                   WHEN extract(month FROM p_date) IN (1, 2)    THEN 'Appello ordinario - sessione invernale'
                   WHEN extract(month FROM p_date) IN (6, 7)    THEN 'Appello ordinario - sessione estiva'
                   WHEN extract(month FROM p_date) = 9          THEN 'Appello ordinario - sessione autunnale'
                   ELSE 'Appello straordinario'
               END,
               c.professor_code
        FROM academic.courses c
        WHERE c.id = v_course AND c.professor_code IS NOT NULL
        RETURNING examination_appeal_id INTO v_appeal;
    END IF;
    RETURN v_appeal;
END;
$$;

-- books the appeal for the student; NULL when the student or the appeal is missing
CREATE FUNCTION pg_temp.book(p_register text, p_degree text, p_course text, p_date date) RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    v_appeal bigint;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM people.students WHERE register = p_register AND deleted = false) THEN
        RETURN NULL;
    END IF;
    v_appeal := pg_temp.appeal(p_degree, p_course, p_date);
    IF v_appeal IS NOT NULL THEN
        INSERT INTO academic.examination_appeal_registers (examination_appeal_id, register)
        VALUES (v_appeal, p_register)
        ON CONFLICT DO NOTHING;
    END IF;
    RETURN v_appeal;
END;
$$;

CREATE FUNCTION pg_temp.outcome(
    p_appeal bigint, p_register text, p_present boolean, p_grade int, p_honors boolean, p_resolved boolean
) RETURNS void LANGUAGE sql AS $$
    INSERT INTO academic.examination_outcomes (accepted, examination_appeal_id, grade, graded, message, present, register, with_honors)
    SELECT p_resolved, p_appeal, p_grade, true, NULL, p_present, p_register, p_honors
    WHERE p_appeal IS NOT NULL
    ON CONFLICT (examination_appeal_id, register) DO NOTHING;
$$;

-- passed and accepted: resolved outcome + booklet entry
CREATE FUNCTION pg_temp.passed(p_register text, p_degree text, p_course text, p_days_ago int, p_grade int, p_honors boolean)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_date   date := CURRENT_DATE - p_days_ago;
    v_appeal bigint := pg_temp.book(p_register, p_degree, p_course, v_date);
BEGIN
    IF v_appeal IS NULL THEN RETURN; END IF;
    PERFORM pg_temp.outcome(v_appeal, p_register, true, p_grade, p_honors, true);

    INSERT INTO academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                                       student_first_name, student_last_name, with_honors)
    SELECT gen_random_uuid(), c.id, c.name, v_date, p_grade, p_register, u.first_name, u.last_name, p_honors
    FROM academic.courses c
    JOIN people.students s ON s.register = p_register
    JOIN auth.users u ON u.id = s.id
    WHERE c.id = pg_temp.course(p_degree, p_course)
      AND NOT EXISTS (SELECT 1 FROM academic.examinations e WHERE e.register = p_register AND e.course_id = c.id);
END;
$$;

-- failed: acknowledged by the student, or still to acknowledge
CREATE FUNCTION pg_temp.failed(p_register text, p_degree text, p_course text, p_days_ago int, p_grade int, p_acknowledged boolean)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.outcome(pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE - p_days_ago),
                           p_register, true, p_grade, false, p_acknowledged);
$$;

-- booked but did not show up, acknowledged
CREATE FUNCTION pg_temp.absent(p_register text, p_degree text, p_course text, p_days_ago int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.outcome(pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE - p_days_ago),
                           p_register, false, 0, false, true);
$$;

-- graded, waiting for the student to accept or refuse
CREATE FUNCTION pg_temp.awaiting_decision(p_register text, p_degree text, p_course text, p_days_ago int, p_grade int, p_honors boolean)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.outcome(pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE - p_days_ago),
                           p_register, true, p_grade, p_honors, false);
$$;

-- exam taken, waiting for the professor's grade (no outcome yet)
CREATE FUNCTION pg_temp.awaiting_grade(p_register text, p_degree text, p_course text, p_days_ago int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE - p_days_ago);
$$;

-- booked future appeal
CREATE FUNCTION pg_temp.booked(p_register text, p_degree text, p_course text, p_days_ahead int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.book(p_register, p_degree, p_course, CURRENT_DATE + p_days_ahead);
$$;

-- future appeal nobody booked yet
CREATE FUNCTION pg_temp.open_appeal(p_degree text, p_course text, p_days_ahead int)
RETURNS void LANGUAGE sql AS $$
    SELECT pg_temp.appeal(p_degree, p_course, CURRENT_DATE + p_days_ahead);
$$;

-- 100003, INGEGNERIA INFORMATICA
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'analisi matematica 1', 475, 26, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'fondamenti di informatica', 440, 30, true);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'geometria e algebra lineare', 405, 24, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'inglese tecnico', 370, 28, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'fisica generale 1', 335, 22, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'chimica generale', 300, 20, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'programmazione ad oggetti', 265, 29, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'analisi matematica 2', 230, 23, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'statistica e probabilità', 195, 25, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'algoritmi e strutture dati', 160, 27, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'architettura degli elaboratori', 125, 26, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'basi di dati', 90, 30, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'sistemi operativi', 55, 28, false);
SELECT pg_temp.passed('100003', 'INGEGNERIA INFORMATICA', 'ingegneria del software', 20, 30, true);
SELECT pg_temp.failed('100003', 'INGEGNERIA INFORMATICA', 'reti di calcolatori', 60, 15, true);
SELECT pg_temp.absent('100003', 'INGEGNERIA INFORMATICA', 'fondamenti di elettronica', 45);
SELECT pg_temp.awaiting_decision('100003', 'INGEGNERIA INFORMATICA', 'reti di calcolatori', 3, 24, false);
SELECT pg_temp.awaiting_grade('100003', 'INGEGNERIA INFORMATICA', 'calcolo numerico', 1);
SELECT pg_temp.booked('100003', 'INGEGNERIA INFORMATICA', 'fondamenti di elettronica', 6);
SELECT pg_temp.open_appeal('INGEGNERIA INFORMATICA', 'fondamenti di telecomunicazioni', 12);
SELECT pg_temp.open_appeal('INGEGNERIA INFORMATICA', 'sicurezza informatica', 15);
SELECT pg_temp.open_appeal('INGEGNERIA INFORMATICA', 'intelligenza artificiale', 20);
SELECT pg_temp.open_appeal('INGEGNERIA INFORMATICA', 'cloud computing', 25);

-- 100004, INGEGNERIA GESTIONALE
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'analisi matematica 1', 335, 25, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'geometria e algebra lineare', 300, 27, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'fondamenti di informatica', 265, 29, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'chimica generale', 230, 21, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'fisica generale 1', 195, 23, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'statistica per l''ingegneria', 160, 28, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'metodi di rappresentazione tecnica', 125, 26, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'analisi matematica 2', 90, 22, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'metodi di ottimizzazione', 55, 30, false);
SELECT pg_temp.passed('100004', 'INGEGNERIA GESTIONALE', 'gestione aziendale', 20, 27, false);
SELECT pg_temp.failed('100004', 'INGEGNERIA GESTIONALE', 'fisica tecnica e sistemi energetici', 40, 14, true);
SELECT pg_temp.awaiting_decision('100004', 'INGEGNERIA GESTIONALE', 'fisica generale 2', 4, 21, false);
SELECT pg_temp.awaiting_grade('100004', 'INGEGNERIA GESTIONALE', 'ricerca operativa', 2);
SELECT pg_temp.booked('100004', 'INGEGNERIA GESTIONALE', 'meccanica dei fluidi', 8);
SELECT pg_temp.open_appeal('INGEGNERIA GESTIONALE', 'scienza delle costruzioni', 10);
SELECT pg_temp.open_appeal('INGEGNERIA GESTIONALE', 'principi di ingegneria elettrica', 18);
SELECT pg_temp.open_appeal('INGEGNERIA GESTIONALE', 'tecnologie meccaniche e dei materiali', 30);

-- 100005, INGEGNERIA MECCANICA
SELECT pg_temp.passed('100005', 'INGEGNERIA MECCANICA', 'analisi matematica 1', 125, 24, false);
SELECT pg_temp.passed('100005', 'INGEGNERIA MECCANICA', 'geometria e algebra lineare', 90, 19, false);
SELECT pg_temp.passed('100005', 'INGEGNERIA MECCANICA', 'fondamenti di informatica', 55, 28, false);
SELECT pg_temp.passed('100005', 'INGEGNERIA MECCANICA', 'inglese tecnico', 20, 30, true);
SELECT pg_temp.failed('100005', 'INGEGNERIA MECCANICA', 'fisica generale 1', 5, 12, false);
SELECT pg_temp.awaiting_decision('100005', 'INGEGNERIA MECCANICA', 'chimica generale', 2, 18, false);
SELECT pg_temp.awaiting_grade('100005', 'INGEGNERIA MECCANICA', 'disegno tecnico industriale', 1);
SELECT pg_temp.booked('100005', 'INGEGNERIA MECCANICA', 'analisi matematica 2', 7);
SELECT pg_temp.open_appeal('INGEGNERIA MECCANICA', 'fisica generale 1', 14);
SELECT pg_temp.open_appeal('INGEGNERIA MECCANICA', 'statistica e probabilità', 21);

-- 100006, INGEGNERIA CIVILE
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'analisi matematica 1', 580, 27, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'chimica generale', 545, 24, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'disegno tecnico e rappresentazione', 510, 28, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'fisica generale 1', 475, 25, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'fondamenti di informatica', 440, 26, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'geometria e algebra lineare', 405, 29, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'inglese tecnico', 370, 30, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'analisi matematica 2', 335, 26, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'calcolo numerico', 300, 27, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'topografia e cartografia', 265, 28, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'laboratorio di matlab', 230, 30, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'fisica tecnica', 195, 24, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'geologia applicata', 160, 27, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'geotecnica', 125, 25, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'idraulica', 90, 26, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'meccanica dei fluidi', 55, 23, false);
SELECT pg_temp.passed('100006', 'INGEGNERIA CIVILE', 'scienza delle costruzioni', 20, 30, true);
SELECT pg_temp.awaiting_decision('100006', 'INGEGNERIA CIVILE', 'tecnica delle costruzioni', 5, 26, false);
SELECT pg_temp.awaiting_grade('100006', 'INGEGNERIA CIVILE', 'costruzioni in cemento armato', 1);
SELECT pg_temp.booked('100006', 'INGEGNERIA CIVILE', 'strade e ferrovie', 9);
SELECT pg_temp.open_appeal('INGEGNERIA CIVILE', 'ponti e strutture', 16);
SELECT pg_temp.open_appeal('INGEGNERIA CIVILE', 'tecnica urbanistica', 23);

-- 100007, INGEGNERIA ELETTRONICA
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'analisi matematica 1', 370, 23, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'chimica generale', 335, 25, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'circuiti elettronici 1', 300, 28, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'fisica generale 1', 265, 24, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'fondamenti di informatica', 230, 30, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'geometria e algebra lineare', 195, 26, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'inglese tecnico', 160, 27, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'analisi matematica 2', 125, 21, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'fisica generale 2', 90, 22, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'programmazione in c', 55, 29, false);
SELECT pg_temp.passed('100007', 'INGEGNERIA ELETTRONICA', 'calcolo numerico', 20, 25, false);
SELECT pg_temp.failed('100007', 'INGEGNERIA ELETTRONICA', 'campi elettromagnetici', 30, 17, true);
SELECT pg_temp.awaiting_decision('100007', 'INGEGNERIA ELETTRONICA', 'dispositivi elettronici', 3, 30, true);
SELECT pg_temp.awaiting_grade('100007', 'INGEGNERIA ELETTRONICA', 'elettronica digitale', 3);
SELECT pg_temp.booked('100007', 'INGEGNERIA ELETTRONICA', 'campi elettromagnetici', 11);
SELECT pg_temp.open_appeal('INGEGNERIA ELETTRONICA', 'circuiti elettronici 2', 13);
SELECT pg_temp.open_appeal('INGEGNERIA ELETTRONICA', 'misure elettroniche', 19);

-- 100008, INGEGNERIA BIOMEDICA
SELECT pg_temp.passed('100008', 'INGEGNERIA BIOMEDICA', 'analisi matematica 1', 160, 25, false);
SELECT pg_temp.passed('100008', 'INGEGNERIA BIOMEDICA', 'biologia cellulare e molecolare', 125, 30, true);
SELECT pg_temp.passed('100008', 'INGEGNERIA BIOMEDICA', 'fondamenti di informatica', 90, 27, false);
SELECT pg_temp.passed('100008', 'INGEGNERIA BIOMEDICA', 'inglese tecnico', 55, 29, false);
SELECT pg_temp.passed('100008', 'INGEGNERIA BIOMEDICA', 'laboratorio di matlab', 20, 28, false);
SELECT pg_temp.awaiting_decision('100008', 'INGEGNERIA BIOMEDICA', 'chimica generale', 4, 22, false);
SELECT pg_temp.awaiting_decision('100008', 'INGEGNERIA BIOMEDICA', 'geometria e algebra lineare', 2, 19, false);
SELECT pg_temp.awaiting_grade('100008', 'INGEGNERIA BIOMEDICA', 'fisica generale', 2);
SELECT pg_temp.booked('100008', 'INGEGNERIA BIOMEDICA', 'anatomia umana', 6);
SELECT pg_temp.open_appeal('INGEGNERIA BIOMEDICA', 'chimica organica e biochimica', 15);

-- 100009, INGEGNERIA INFORMATICA MAGISTRALE
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'analisi dei sistemi dinamici', 265, 27, false);
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'basi di dati avanzate', 230, 29, false);
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'cloud e edge computing', 195, 28, false);
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'cybersecurity avanzata', 160, 30, true);
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'internet of things avanzato', 125, 26, false);
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'machine learning e deep learning', 90, 30, false);
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'sistemi informativi distribuiti', 55, 28, false);
SELECT pg_temp.passed('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'algoritmi avanzati', 20, 27, false);
SELECT pg_temp.awaiting_decision('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'compilatori e linguaggi', 3, 27, false);
SELECT pg_temp.awaiting_grade('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'big data e data engineering', 1);
SELECT pg_temp.booked('100009', 'INGEGNERIA INFORMATICA MAGISTRALE', 'blockchain e sistemi distribuiti', 10);
SELECT pg_temp.open_appeal('INGEGNERIA INFORMATICA MAGISTRALE', 'vision e robotica', 17);
SELECT pg_temp.open_appeal('INGEGNERIA INFORMATICA MAGISTRALE', 'elaborazione del linguaggio naturale', 24);

-- 100010, INGEGNERIA GESTIONALE MAGISTRALE
SELECT pg_temp.passed('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'analisi dei sistemi dinamici', 90, 28, false);
SELECT pg_temp.passed('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'sistemi informativi aziendali', 55, 26, false);
SELECT pg_temp.passed('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'strategia e innovazione', 20, 29, false);
SELECT pg_temp.awaiting_decision('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'supply chain management avanzato', 4, 25, false);
SELECT pg_temp.awaiting_grade('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'big data analytics', 1);
SELECT pg_temp.booked('100010', 'INGEGNERIA GESTIONALE MAGISTRALE', 'industria 4.0 e fabbrica digitale', 8);
SELECT pg_temp.open_appeal('INGEGNERIA GESTIONALE MAGISTRALE', 'internet of things', 14);
