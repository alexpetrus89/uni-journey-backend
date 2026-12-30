-- ============================================================
-- V35: curricula written in the application, by the professor who looks after the degree course (V33)
--
-- A draft is kept apart from what is offered: it may be incomplete, and the enrollment never sees it. Publishing
-- writes it into academic.curricula, which stays the only source of who enrolls. The draft has the id
-- of the curriculum it will be, or already is.
-- ============================================================

-- what a course is for the rules of a curriculum; so far only its name told
ALTER TABLE academic.courses
    ADD COLUMN activity varchar(20) NOT NULL DEFAULT 'TAUGHT';

-- contract: the previous version does not know the column, and the courses it writes get the default
ALTER TABLE academic.courses
    ADD CONSTRAINT ck_courses_activity CHECK (activity IN ('TAUGHT', 'INTERNSHIP', 'FINAL_EXAM'));

-- withdrawn: no longer offered. The row stays, for the registrations that wait for their e-mail and hold its name
ALTER TABLE academic.curricula ADD COLUMN withdrawn_at timestamptz;

CREATE TABLE academic.curriculum_drafts (
    id               uuid         NOT NULL,
    degree_course_id uuid         NOT NULL,
    name             varchar(100) NOT NULL,
    description      varchar(500),
    -- {"courses": [{"course", "year"}], "slots": [{"year", "semester", "cfu", "options"}]}: written and read whole, and
    -- allowed to break the rules until it is published. No key protects the courses in it: publishing checks them.
    content          jsonb        NOT NULL,
    version          bigint       NOT NULL DEFAULT 0,
    updated_at       timestamptz  NOT NULL,
    CONSTRAINT curriculum_drafts_pkey PRIMARY KEY (id),
    CONSTRAINT uq_curriculum_drafts_name UNIQUE (degree_course_id, name),
    CONSTRAINT fk_curriculum_drafts_degree_course FOREIGN KEY (degree_course_id) REFERENCES academic.degree_courses (id) ON DELETE CASCADE
);
