-- ============================================================
-- V37: the evaluation of a request to change degree course
--
-- The professor's answer, and for an accepted request the year it starts from and the exams that are recognised: one row
-- for each exam of the career to leave, with the course of the new study plan it counts for. The primary key
-- says that an exam is used once. Grades are not copied: they come from the booklet, which keeps the old career.
-- ============================================================

ALTER TABLE academic.degree_change_requests
    ADD COLUMN evaluated_at    timestamptz,
    ADD COLUMN evaluated_by    uuid,
    ADD COLUMN evaluation_note varchar(2000),
    ADD COLUMN entry_year      integer;

-- contract: the previous version never writes the states of an evaluation, so none of its rows can break these
ALTER TABLE academic.degree_change_requests
    ADD CONSTRAINT fk_degree_change_requests_evaluator FOREIGN KEY (evaluated_by) REFERENCES auth.users (id),
    ADD CONSTRAINT ck_degree_change_requests_evaluated CHECK (
        (evaluated_at IS NULL) = (evaluated_by IS NULL)
        AND (status NOT IN ('ACCEPTED', 'REJECTED', 'CONFIRMED', 'EXPIRED') OR evaluated_at IS NOT NULL)
        AND (status NOT IN ('DRAFT', 'SUBMITTED') OR evaluated_at IS NULL)),
    ADD CONSTRAINT ck_degree_change_requests_answer CHECK (
        (status <> 'REJECTED' OR evaluation_note IS NOT NULL)
        AND (status NOT IN ('ACCEPTED', 'CONFIRMED', 'EXPIRED') OR entry_year IS NOT NULL)),
    ADD CONSTRAINT ck_degree_change_requests_entry_year CHECK (entry_year BETWEEN 1 AND 6);

CREATE TABLE academic.degree_change_recognitions (
    request_id     uuid NOT NULL,
    examination_id uuid NOT NULL,
    course_id      uuid NOT NULL,
    CONSTRAINT degree_change_recognitions_pkey PRIMARY KEY (request_id, examination_id),
    CONSTRAINT fk_degree_change_recognitions_request FOREIGN KEY (request_id)
        REFERENCES academic.degree_change_requests (id) ON DELETE CASCADE,
    CONSTRAINT fk_degree_change_recognitions_examination FOREIGN KEY (examination_id)
        REFERENCES academic.examinations (id) ON DELETE CASCADE,
    CONSTRAINT fk_degree_change_recognitions_course FOREIGN KEY (course_id)
        REFERENCES academic.courses (id) ON DELETE CASCADE
);
CREATE INDEX ix_degree_change_recognitions_examination ON academic.degree_change_recognitions (examination_id);
CREATE INDEX ix_degree_change_recognitions_course ON academic.degree_change_recognitions (course_id);
