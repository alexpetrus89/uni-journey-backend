-- ============================================================================
-- V3__remove_duplicate_unique_constraints.sql
-- Remove Hibernate-generated UNIQUE constraints duplicated by named ones.
-- IF EXISTS makes this migration compatible with both the legacy schema
-- (where duplicates exist) and the clean V1 schema (where they do not).
-- ============================================================================

ALTER TABLE people.admins
    DROP CONSTRAINT IF EXISTS ukhuj3mnt7e1f1dwghu6g9nktfe;

ALTER TABLE people.professors
    DROP CONSTRAINT IF EXISTS ukr8qnumepdpy6dtfffgxd6m552;

ALTER TABLE people.students
    DROP CONSTRAINT IF EXISTS ukf1hlbib52slp13o3j28a8gbpv;
