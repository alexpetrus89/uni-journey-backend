-- ============================================================
-- V40: the modules of an integrated exam are recognised one by one
--
-- An exam of 12 CFU made of two modules can count for two courses of 6, each module with its own grade, and one of 12 CFU without modules
-- too. So an exam may have more rows, one for each module (module_result_id, null for a whole exam) and course. That no CFU counts
-- twice depends on the CFU of all the rows together: the domain checks it (RecognitionRules).
-- ============================================================

ALTER TABLE academic.degree_change_recognitions
    ADD COLUMN module_result_id uuid
        CONSTRAINT fk_degree_change_recognitions_module REFERENCES academic.module_results (id) ON DELETE CASCADE;
-- contract: the previous version writes one row for each exam, which the wider constraint accepts, and reads the exam without its module
ALTER TABLE academic.degree_change_recognitions
    DROP CONSTRAINT degree_change_recognitions_pkey,
    ADD CONSTRAINT uk_degree_change_recognitions UNIQUE NULLS NOT DISTINCT (request_id, examination_id, module_result_id, course_id);
CREATE INDEX ix_degree_change_recognitions_module ON academic.degree_change_recognitions (module_result_id);

ALTER TABLE academic.credit_recognition_exams
    ADD COLUMN module_result_id uuid
        CONSTRAINT fk_credit_recognition_exams_module REFERENCES academic.module_results (id) ON DELETE CASCADE;
-- contract: the previous version writes one row for each exam, which the wider constraint accepts, and reads the exam without its module
ALTER TABLE academic.credit_recognition_exams
    DROP CONSTRAINT credit_recognition_exams_pkey,
    ADD CONSTRAINT uk_credit_recognition_exams UNIQUE NULLS NOT DISTINCT (recognition_id, examination_id, module_result_id, course_id);
CREATE INDEX ix_credit_recognition_exams_module ON academic.credit_recognition_exams (module_result_id);
