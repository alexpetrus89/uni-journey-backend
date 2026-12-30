-- ============================================================
-- V34: what a change of degree course leaves in the careers and in the booklet
--
-- The career left is closed as TRANSFERRED, on a date. The new one may start from a later year (entry_year), so that
-- the exams of the years before are open at once, and its booklet holds the exams recognised from the career left:
-- recognized_from names them, null for an exam passed here.
-- This version only reads the new state. The one that writes it comes in a later release: going back from
-- there, this version still knows how to read those careers.
-- ============================================================

ALTER TABLE people.students
    ADD COLUMN entry_year     integer NOT NULL DEFAULT 1,
    ADD COLUMN transferred_on date;

ALTER TABLE people.students DROP CONSTRAINT ck_students_status;

-- contract: the states the previous version writes stay valid, and the columns it does not know have a default
ALTER TABLE people.students
    ADD CONSTRAINT ck_students_status CHECK (status IN ('ACTIVE', 'GRADUATED', 'TRANSFERRED')),
    ADD CONSTRAINT ck_students_transfer CHECK ((status = 'TRANSFERRED') = (transferred_on IS NOT NULL)),
    ADD CONSTRAINT ck_students_entry_year CHECK (entry_year BETWEEN 1 AND 6);

ALTER TABLE academic.examinations ADD COLUMN recognized_from varchar(1000);
