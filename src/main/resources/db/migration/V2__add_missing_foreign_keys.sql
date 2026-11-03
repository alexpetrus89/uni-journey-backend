-- ============================================================================
-- V2__add_missing_foreign_keys.sql
-- Add the foreign keys absent from the original database schema.
-- All constraints use PostgreSQL's default ON UPDATE/DELETE NO ACTION.
-- ============================================================================

ALTER TABLE academic.courses
    ADD CONSTRAINT fk_courses_degree_course
    FOREIGN KEY (degree_course_id)
    REFERENCES academic.degree_courses (id);

ALTER TABLE academic.courses
    ADD CONSTRAINT fk_courses_professor
    FOREIGN KEY (professor_code)
    REFERENCES people.professors (professor_code);

ALTER TABLE study.study_plan_courses
    ADD CONSTRAINT fk_study_plan_courses_course
    FOREIGN KEY (course_id)
    REFERENCES academic.courses (id);

ALTER TABLE academic.examinations
    ADD CONSTRAINT fk_examinations_course
    FOREIGN KEY (course_id)
    REFERENCES academic.courses (id);

ALTER TABLE academic.examination_appeals
    ADD CONSTRAINT fk_examination_appeals_course
    FOREIGN KEY (course_id)
    REFERENCES academic.courses (id);

ALTER TABLE academic.examination_appeals
    ADD CONSTRAINT fk_examination_appeals_professor
    FOREIGN KEY (professor_unique_code)
    REFERENCES people.professors (professor_code);

ALTER TABLE academic.examination_appeal_registers
    ADD CONSTRAINT fk_appeal_registers_student
    FOREIGN KEY (register)
    REFERENCES people.students (register);

-- The composite FK ensures that the register is associated with this appeal.
-- examination_appeal_registers already references examination_appeals.
ALTER TABLE academic.examination_outcomes
    ADD CONSTRAINT fk_examination_outcomes_appeal_register
    FOREIGN KEY (examination_appeal_id, register)
    REFERENCES academic.examination_appeal_registers
        (examination_appeal_id, register);

ALTER TABLE auth.password_reset_tokens
    ADD CONSTRAINT fk_password_reset_tokens_user
    FOREIGN KEY (user_id)
    REFERENCES auth.users (id);

ALTER TABLE communication.notifications
    ADD CONSTRAINT fk_notifications_user
    FOREIGN KEY (user_id)
    REFERENCES auth.users (id);

ALTER TABLE people.students
    ADD CONSTRAINT fk_students_degree_course
    FOREIGN KEY (degree_course_id)
    REFERENCES academic.degree_courses (id);
