-- ============================================================================
-- V10: year a swapped-in course takes in the study plan
--
-- A course chosen from another degree course replaces an elective of a given
-- year: it must stay in that year of the student's plan, not in the year it
-- has in its own degree course. Only swapped-in courses have a row here; the
-- others use their own year of study.
-- ============================================================================

CREATE TABLE study.study_plan_placements (
    study_plan_id uuid     NOT NULL,
    course_id     uuid     NOT NULL,
    year_of_study integer  NOT NULL,
    CONSTRAINT pk_study_plan_placements PRIMARY KEY (study_plan_id, course_id),
    -- no FK to study_plan_courses: Hibernate flushes the two collections independently,
    -- the StudyPlan aggregate keeps them consistent
    CONSTRAINT fk_study_plan_placements_study_plan
        FOREIGN KEY (study_plan_id) REFERENCES study.study_plans (study_plan_id),
    CONSTRAINT ck_study_plan_placements_year CHECK (year_of_study BETWEEN 1 AND 6)
);
