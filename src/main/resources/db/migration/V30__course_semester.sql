-- ============================================================
-- V30: semester of the lectures
--
-- A student sits an exam only after the lectures of its semester, in the year the course has in the student's
-- plan. The modules of an integrated course may be taught in different semesters; a module without
-- its own follows the course. Unknown (null) counts as the second semester.
-- ============================================================

ALTER TABLE academic.courses
    ADD COLUMN semester integer CONSTRAINT ck_courses_semester CHECK (semester IN (1, 2));

ALTER TABLE academic.course_modules
    ADD COLUMN semester integer CONSTRAINT ck_course_modules_semester CHECK (semester IN (1, 2));
