-- ============================================================================
-- V23: integrity constraints enforced by the database too
--
-- The domain stays the primary source of these rules (Examination,
-- ExaminationOutcome, Course): the database repeats only the stable integrity
-- invariants, as a safety net for writes that bypass the aggregates (seeds,
-- manual SQL, bugs in an adapter). A violation here is a bug, not a user error.
--
--   1. grades and honours: CHECK constraints (one row);
--   2. an appeal or a module result of an integrated course names a module of
--      that same course: composite foreign keys (two tables);
--   3. the modules of an integrated course are at least two and their CFU add
--      up to the course's: a deferred constraint trigger, the usual emulation
--      of an SQL ASSERTION, which PostgreSQL does not implement.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Grades (Examination.validateGrade, ExaminationOutcome)
-- ----------------------------------------------------------------------------

-- The booklet entry always has a grade: the JPA entity maps it to primitives.
ALTER TABLE academic.examinations
    ALTER COLUMN grade       SET NOT NULL,
    ALTER COLUMN with_honors SET NOT NULL,
    ADD CONSTRAINT ck_examinations_grade  CHECK (grade BETWEEN 18 AND 30),
    ADD CONSTRAINT ck_examinations_honors CHECK (NOT with_honors OR grade = 30);

-- An outcome may be a fail or an absence: 0 is allowed, 18 is not required.
ALTER TABLE academic.examination_outcomes
    ADD CONSTRAINT ck_examination_outcomes_grade  CHECK (grade BETWEEN 0 AND 30),
    ADD CONSTRAINT ck_examination_outcomes_honors CHECK (NOT with_honors OR grade = 30);

-- ----------------------------------------------------------------------------
-- 2. The module belongs to the course (inclusion dependency on two columns)
--
-- A foreign key must reference a key: (id, course_id) is a redundant superkey
-- (id alone is unique), declared only to be the target of the composite keys.
-- MATCH SIMPLE (the default) skips the check when module_id is NULL, i.e. for
-- the appeals of ordinary courses.
-- ----------------------------------------------------------------------------

ALTER TABLE academic.course_modules
    ADD CONSTRAINT uq_course_modules_id_course UNIQUE (id, course_id);

ALTER TABLE academic.examination_appeals
    DROP CONSTRAINT fk_examination_appeals_module,
    ADD CONSTRAINT fk_examination_appeals_module FOREIGN KEY (module_id, course_id)
        REFERENCES academic.course_modules (id, course_id);

ALTER TABLE academic.module_results
    DROP CONSTRAINT fk_module_results_module,
    ADD CONSTRAINT fk_module_results_module FOREIGN KEY (module_id, course_id)
        REFERENCES academic.course_modules (id, course_id) ON DELETE CASCADE;

-- ----------------------------------------------------------------------------
-- 3. Assertion: for every course c with modules M(c),
--        |M(c)| >= 2  AND  sum of cfu(m) over M(c) = cfu(c)
--
-- Deferred to COMMIT: a course and its modules are written by several
-- statements (course first, then one module at a time, or a new CFU split),
-- so the intermediate states are illegal by construction.
--
-- Write skew: two transactions changing different modules of the same course
-- could each check against a snapshot that does not hold the other's change.
-- The check therefore locks the course row first (FOR NO KEY UPDATE: it waits
-- for any other check or update of that course, but not for the FOR KEY SHARE
-- locks foreign keys take), then reads the modules in a new statement, which
-- under READ COMMITTED (the application's level) sees what the other
-- transaction committed. The application already serializes these writes:
-- the modules belong to the Course aggregate, whose version every change bumps.
-- ----------------------------------------------------------------------------

CREATE FUNCTION academic.assert_course_modules_add_up(p_course_id uuid) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    v_course_cfu   integer;
    v_module_count integer;
    v_module_cfu   integer;
BEGIN
    SELECT cfu INTO v_course_cfu
    FROM academic.courses
    WHERE id = p_course_id
    FOR NO KEY UPDATE;

    IF NOT FOUND THEN
        RETURN; -- the course was deleted, its modules with it
    END IF;

    SELECT count(*), coalesce(sum(cfu), 0) INTO v_module_count, v_module_cfu
    FROM academic.course_modules
    WHERE course_id = p_course_id;

    IF v_module_count = 0 THEN
        RETURN; -- an ordinary course
    END IF;

    IF v_module_count < 2 OR v_module_cfu <> v_course_cfu THEN
        RAISE EXCEPTION 'integrated course % has % module(s) for % CFU, the course has % CFU',
                p_course_id, v_module_count, v_module_cfu, v_course_cfu
            USING ERRCODE    = 'check_violation',
                  SCHEMA     = 'academic',
                  TABLE      = 'course_modules',
                  CONSTRAINT = 'ck_course_modules_add_up',
                  HINT       = 'an integrated course needs at least two modules whose CFU add up to the course''s';
    END IF;
END;
$$;

CREATE FUNCTION academic.check_course_modules_add_up() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_TABLE_NAME = 'courses' THEN
        PERFORM academic.assert_course_modules_add_up(NEW.id);
    ELSE
        IF TG_OP IN ('UPDATE', 'DELETE') THEN
            PERFORM academic.assert_course_modules_add_up(OLD.course_id);
        END IF;
        -- a module moved to another course changes two courses
        IF TG_OP = 'INSERT' OR (TG_OP = 'UPDATE' AND NEW.course_id IS DISTINCT FROM OLD.course_id) THEN
            PERFORM academic.assert_course_modules_add_up(NEW.course_id);
        END IF;
    END IF;
    RETURN NULL; -- AFTER trigger: the result is ignored
END;
$$;

-- Every operation that can make the assertion false, and only those.
-- Inserting a course cannot (no modules yet); deleting one cascades to its modules.
CREATE CONSTRAINT TRIGGER ck_course_modules_add_up
    AFTER INSERT OR UPDATE OF course_id, cfu OR DELETE ON academic.course_modules
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION academic.check_course_modules_add_up();

CREATE CONSTRAINT TRIGGER ck_courses_cfu_matches_modules
    AFTER UPDATE OF cfu ON academic.courses
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW
    WHEN (OLD.cfu IS DISTINCT FROM NEW.cfu)
    EXECUTE FUNCTION academic.check_course_modules_add_up();
