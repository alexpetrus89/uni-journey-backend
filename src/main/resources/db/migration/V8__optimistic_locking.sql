-- ============================================================================
-- V8: optimistic locking (@Version) on every mutable entity
--
-- 1) Existing version columns (mapped by VersionedJpaEntity) become
--    NOT NULL DEFAULT 0: with a NULL version Hibernate cannot check for
--    concurrent updates and Spring Data mistakes the entity for a new one.
-- 2) Adds version to the entities that had none. Existing rows start at 0.
-- ============================================================================

-- 1) existing columns
UPDATE auth.users                 SET version = 0 WHERE version IS NULL;
UPDATE auth.password_history      SET version = 0 WHERE version IS NULL;
UPDATE study.study_plans          SET version = 0 WHERE version IS NULL;
UPDATE people.professor_invitations SET version = 0 WHERE version IS NULL;

ALTER TABLE auth.users                   ALTER COLUMN version SET DEFAULT 0, ALTER COLUMN version SET NOT NULL;
ALTER TABLE auth.password_history        ALTER COLUMN version SET DEFAULT 0, ALTER COLUMN version SET NOT NULL;
ALTER TABLE study.study_plans            ALTER COLUMN version SET DEFAULT 0, ALTER COLUMN version SET NOT NULL;
ALTER TABLE people.professor_invitations ALTER COLUMN version SET DEFAULT 0, ALTER COLUMN version SET NOT NULL;

-- 2) new columns
ALTER TABLE academic.degree_courses       ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE academic.courses              ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE academic.examinations         ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE academic.examination_appeals  ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE academic.examination_outcomes ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE communication.notifications   ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE auth.password_reset_tokens    ADD COLUMN version bigint NOT NULL DEFAULT 0;
