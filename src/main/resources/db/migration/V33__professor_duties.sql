-- ============================================================
-- V33: duties entrusted by the administrators to a professor, each for one degree course
--
-- CURRICULA: builds the curricula. DEGREE_CHANGES: evaluates the requests to move to that degree course.
-- One row, one duty of one professor: who gave it and when is in the audit trail. A professor whose
-- profile is removed loses the rows (the application), and does not count meanwhile (the queries).
-- ============================================================

CREATE TABLE people.professor_duties (
    degree_course_id uuid        NOT NULL,
    duty             varchar(30) NOT NULL,
    professor_id     uuid        NOT NULL,
    CONSTRAINT professor_duties_pkey PRIMARY KEY (degree_course_id, duty, professor_id),
    CONSTRAINT ck_professor_duties_duty CHECK (duty IN ('CURRICULA', 'DEGREE_CHANGES')),
    CONSTRAINT fk_professor_duties_degree_course FOREIGN KEY (degree_course_id)
        REFERENCES academic.degree_courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_professor_duties_professor FOREIGN KEY (professor_id)
        REFERENCES people.professors (id) ON DELETE CASCADE
);

CREATE INDEX ix_professor_duties_professor ON people.professor_duties (professor_id);
