-- ============================================================================
-- V21: integrated courses made of modules
--
-- An integrated course (e.g. "Tecnologia Meccanica e dei Materiali", 12 CFU) is
-- one course of the study plan and one entry of the booklet, but it is taught
-- and examined in modules, each with its own professor:
--   * academic.course_modules: the modules of a course (CFU add up to the
--     course's CFU, checked by the application);
--   * examination_appeals.module_id: the appeals of an integrated course are
--     held per module, by the module's professor;
--   * academic.module_results: a module passed and accepted by the student.
--     It is not a booklet entry: once every module of the course is passed in
--     the same academic year (1 September - 31 August) the course is recorded
--     in academic.examinations and the results point to that entry. A result
--     still pending at the end of its academic year has lapsed.
-- ============================================================================

CREATE TABLE academic.course_modules (
    id              uuid         NOT NULL,
    course_id       uuid         NOT NULL,
    position        integer      NOT NULL,
    name            varchar(100) NOT NULL,
    cfu             integer      NOT NULL,
    professor_code  varchar(8),
    CONSTRAINT course_modules_pkey PRIMARY KEY (id),
    CONSTRAINT fk_course_modules_course FOREIGN KEY (course_id)
        REFERENCES academic.courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_course_modules_professor FOREIGN KEY (professor_code)
        REFERENCES people.professors (professor_code),
    CONSTRAINT ck_course_modules_cfu CHECK (cfu > 0),
    CONSTRAINT ck_course_modules_position CHECK (position > 0),
    CONSTRAINT uq_course_modules_position UNIQUE (course_id, position),
    CONSTRAINT uq_course_modules_name UNIQUE (course_id, name)
);

CREATE INDEX ix_course_modules_professor ON academic.course_modules (professor_code);

ALTER TABLE academic.examination_appeals
    ADD COLUMN module_id uuid,
    ADD CONSTRAINT fk_examination_appeals_module FOREIGN KEY (module_id)
        REFERENCES academic.course_modules (id);

CREATE INDEX ix_examination_appeals_module ON academic.examination_appeals (module_id);

CREATE TABLE academic.module_results (
    id                    uuid         NOT NULL,
    register              varchar(20)  NOT NULL,
    course_id             uuid         NOT NULL,
    module_id             uuid         NOT NULL,
    module_name_snapshot  varchar(255) NOT NULL,
    cfu                   integer      NOT NULL,
    grade                 integer      NOT NULL,
    with_honors           boolean      NOT NULL,
    result_date           date         NOT NULL,
    academic_year         integer      NOT NULL,
    examination_id        uuid,
    version               bigint       NOT NULL DEFAULT 0,
    CONSTRAINT module_results_pkey PRIMARY KEY (id),
    CONSTRAINT fk_module_results_course FOREIGN KEY (course_id)
        REFERENCES academic.courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_module_results_module FOREIGN KEY (module_id)
        REFERENCES academic.course_modules (id) ON DELETE CASCADE,
    CONSTRAINT fk_module_results_examination FOREIGN KEY (examination_id)
        REFERENCES academic.examinations (id) ON DELETE SET NULL,
    CONSTRAINT ck_module_results_grade CHECK (grade BETWEEN 18 AND 30),
    CONSTRAINT ck_module_results_honors CHECK (NOT with_honors OR grade = 30),
    CONSTRAINT ck_module_results_cfu CHECK (cfu > 0),
    -- a module is passed at most once per academic year
    CONSTRAINT uq_module_results_year UNIQUE (register, module_id, academic_year)
);

CREATE INDEX ix_module_results_register_course ON academic.module_results (register, course_id);
