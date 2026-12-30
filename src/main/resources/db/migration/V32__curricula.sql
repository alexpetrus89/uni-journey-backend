-- ============================================================
-- V32: curricula of a degree course, and the elective slots of a study plan
--
-- A curriculum is a study plan already filled in: the courses it asks for and, for the choices of the student, slots
-- with a year, a semester and a number of CFU. Enrolling copies it into the student's plan (study.*):
-- a curriculum that changes later does not touch who is already enrolled, so the plan keeps
-- the name of the curriculum and no reference to it. A degree course without curricula works as before.
-- ============================================================

CREATE TABLE academic.curricula (
    id               uuid         NOT NULL,
    degree_course_id uuid         NOT NULL,
    name             varchar(100) NOT NULL,
    description      varchar(500),
    position         integer      NOT NULL,
    CONSTRAINT curricula_pkey PRIMARY KEY (id),
    CONSTRAINT uq_curricula_name UNIQUE (degree_course_id, name),
    CONSTRAINT uq_curricula_position UNIQUE (degree_course_id, position),
    CONSTRAINT uq_curricula_id_degree_course UNIQUE (id, degree_course_id),
    CONSTRAINT fk_curricula_degree_course FOREIGN KEY (degree_course_id) REFERENCES academic.degree_courses (id),
    CONSTRAINT ck_curricula_position CHECK (position > 0)
);

-- the composite keys keep the courses of a curriculum in its degree course (target: V31)
CREATE TABLE academic.curriculum_courses (
    curriculum_id    uuid NOT NULL,
    course_id        uuid NOT NULL,
    degree_course_id uuid NOT NULL,
    year_of_study    integer,   -- null: the year of the course
    CONSTRAINT curriculum_courses_pkey PRIMARY KEY (curriculum_id, course_id),
    CONSTRAINT fk_curriculum_courses_curriculum FOREIGN KEY (curriculum_id, degree_course_id)
        REFERENCES academic.curricula (id, degree_course_id) ON DELETE CASCADE,
    CONSTRAINT fk_curriculum_courses_course FOREIGN KEY (course_id, degree_course_id)
        REFERENCES academic.courses (id, degree_course_id),
    CONSTRAINT ck_curriculum_courses_year CHECK (year_of_study BETWEEN 1 AND 6)
);
CREATE INDEX ix_curriculum_courses_course ON academic.curriculum_courses (course_id);

CREATE TABLE academic.curriculum_slots (
    id            uuid    NOT NULL,
    curriculum_id uuid    NOT NULL,
    position      integer NOT NULL,
    year_of_study integer NOT NULL,
    semester      integer NOT NULL,
    cfu           integer NOT NULL,
    CONSTRAINT curriculum_slots_pkey PRIMARY KEY (id),
    CONSTRAINT uq_curriculum_slots_position UNIQUE (curriculum_id, position),
    CONSTRAINT fk_curriculum_slots_curriculum FOREIGN KEY (curriculum_id) REFERENCES academic.curricula (id) ON DELETE CASCADE,
    CONSTRAINT ck_curriculum_slots_year CHECK (year_of_study BETWEEN 1 AND 6),
    CONSTRAINT ck_curriculum_slots_semester CHECK (semester IN (1, 2)),
    CONSTRAINT ck_curriculum_slots_cfu CHECK (cfu > 0)
);

-- the group a slot is limited to; no row: a free choice
CREATE TABLE academic.curriculum_slot_options (
    slot_id   uuid NOT NULL,
    course_id uuid NOT NULL,
    CONSTRAINT curriculum_slot_options_pkey PRIMARY KEY (slot_id, course_id),
    CONSTRAINT fk_curriculum_slot_options_slot FOREIGN KEY (slot_id) REFERENCES academic.curriculum_slots (id) ON DELETE CASCADE,
    -- no cascade: a group that lost its last course would become a free choice
    CONSTRAINT fk_curriculum_slot_options_course FOREIGN KEY (course_id) REFERENCES academic.courses (id)
);
CREATE INDEX ix_curriculum_slot_options_course ON academic.curriculum_slot_options (course_id);

-- the student's copy
ALTER TABLE study.study_plans ADD COLUMN curriculum varchar(100);   -- null: a plan made without a curriculum

CREATE TABLE study.study_plan_slots (
    id            uuid    NOT NULL,
    study_plan_id uuid    NOT NULL,
    position      integer NOT NULL,
    year_of_study integer NOT NULL,
    semester      integer NOT NULL,
    cfu           integer NOT NULL,
    course_id     uuid,         -- the course chosen; null: still empty
    CONSTRAINT study_plan_slots_pkey PRIMARY KEY (id),
    CONSTRAINT fk_study_plan_slots_study_plan FOREIGN KEY (study_plan_id) REFERENCES study.study_plans (study_plan_id),
    -- The chosen course is a course of the plan. A course that leaves the plan empties its slot, whoever takes it out:
    -- the previous version too, which knows nothing of the slots. Checked at the commit: Hibernate
    -- writes the slot before the course.
    CONSTRAINT fk_study_plan_slots_course FOREIGN KEY (study_plan_id, course_id)
        REFERENCES study.study_plan_courses (study_plan_id, course_id)
        ON DELETE SET NULL (course_id) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT uq_study_plan_slots_course UNIQUE (study_plan_id, course_id),
    CONSTRAINT ck_study_plan_slots_year CHECK (year_of_study BETWEEN 1 AND 6),
    CONSTRAINT ck_study_plan_slots_semester CHECK (semester IN (1, 2)),
    CONSTRAINT ck_study_plan_slots_cfu CHECK (cfu > 0)
);

CREATE TABLE study.study_plan_slot_options (
    slot_id   uuid NOT NULL,
    course_id uuid NOT NULL,
    CONSTRAINT study_plan_slot_options_pkey PRIMARY KEY (slot_id, course_id),
    CONSTRAINT fk_study_plan_slot_options_slot FOREIGN KEY (slot_id) REFERENCES study.study_plan_slots (id) ON DELETE CASCADE,
    CONSTRAINT fk_study_plan_slot_options_course FOREIGN KEY (course_id) REFERENCES academic.courses (id)
);
CREATE INDEX ix_study_plan_slot_options_course ON study.study_plan_slot_options (course_id);
