-- ============================================================
-- V38: the duty to evaluate the credits already earned
--
-- CREDIT_RECOGNITIONS: which exams passed before count in the degree course, for who enrols in it as a second master. The files to
-- evaluate come in a later release: going back from there, this version still knows the duty.
-- ============================================================

ALTER TABLE people.professor_duties DROP CONSTRAINT ck_professor_duties_duty;

-- contract: the duties the previous version writes stay valid
ALTER TABLE people.professor_duties
    ADD CONSTRAINT ck_professor_duties_duty CHECK (duty IN ('CURRICULA', 'DEGREE_CHANGES', 'CREDIT_RECOGNITIONS'));
