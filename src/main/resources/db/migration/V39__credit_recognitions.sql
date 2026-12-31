-- ============================================================
-- V39: the credits already earned by who enrols in a second master
--
-- A file for each new career whose study plan has exams passed in another master: the enrollment opens it, a professor with the duty
-- CREDIT_RECOGNITIONS (V38) answers once. For each exam that counts, the course it counts for: the primary key says that an exam is used
-- once. The grades are not copied: they come from the booklet, which keeps the careers before.
-- ============================================================

CREATE TABLE academic.credit_recognitions (
    id               uuid        NOT NULL,
    account_id       uuid        NOT NULL,
    register         varchar(6)  NOT NULL,          -- of the new career
    degree_course_id uuid        NOT NULL,
    status           varchar(20) NOT NULL,
    opened_at        timestamptz NOT NULL,
    evaluated_at     timestamptz,
    evaluated_by     uuid,
    evaluation_note  varchar(2000),
    CONSTRAINT credit_recognitions_pkey PRIMARY KEY (id),
    CONSTRAINT uk_credit_recognitions_register UNIQUE (register),
    CONSTRAINT fk_credit_recognitions_account FOREIGN KEY (account_id) REFERENCES auth.users (id),
    CONSTRAINT fk_credit_recognitions_degree_course FOREIGN KEY (degree_course_id) REFERENCES academic.degree_courses (id),
    CONSTRAINT fk_credit_recognitions_evaluator FOREIGN KEY (evaluated_by) REFERENCES auth.users (id),
    CONSTRAINT ck_credit_recognitions_status CHECK (status IN ('OPEN', 'RECOGNIZED', 'REJECTED')),
    CONSTRAINT ck_credit_recognitions_evaluated CHECK (
        (status = 'OPEN') = (evaluated_at IS NULL) AND (evaluated_at IS NULL) = (evaluated_by IS NULL)),
    CONSTRAINT ck_credit_recognitions_reasons CHECK (status <> 'REJECTED' OR evaluation_note IS NOT NULL)
);
CREATE INDEX ix_credit_recognitions_account ON academic.credit_recognitions (account_id);
CREATE INDEX ix_credit_recognitions_degree_course ON academic.credit_recognitions (degree_course_id, status);

CREATE TABLE academic.credit_recognition_exams (
    recognition_id uuid NOT NULL,
    examination_id uuid NOT NULL,
    course_id      uuid NOT NULL,
    CONSTRAINT credit_recognition_exams_pkey PRIMARY KEY (recognition_id, examination_id),
    CONSTRAINT fk_credit_recognition_exams_recognition FOREIGN KEY (recognition_id)
        REFERENCES academic.credit_recognitions (id) ON DELETE CASCADE,
    CONSTRAINT fk_credit_recognition_exams_examination FOREIGN KEY (examination_id)
        REFERENCES academic.examinations (id) ON DELETE CASCADE,
    CONSTRAINT fk_credit_recognition_exams_course FOREIGN KEY (course_id)
        REFERENCES academic.courses (id) ON DELETE CASCADE
);
CREATE INDEX ix_credit_recognition_exams_examination ON academic.credit_recognition_exams (examination_id);
CREATE INDEX ix_credit_recognition_exams_course ON academic.credit_recognition_exams (course_id);
