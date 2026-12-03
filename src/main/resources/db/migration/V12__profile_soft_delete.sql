-- ============================================================================
-- V12: profiles are removed independently of their account
--
-- A profile (student, professor, admin) can be removed while its account
-- keeps living with its other profiles. Profile rows cannot be deleted
-- physically: registers and professor codes are referenced by appeals,
-- outcomes and courses (V2). Like the accounts, profiles are soft deleted:
-- deleted = true hides the row (JPA @SQLRestriction("deleted = false")).
-- Adding the same profile again revives the row (same register / code).
--
-- Backfill: the profiles of accounts already soft deleted are deleted too.
-- Seeds inserting profiles get the default (false).
-- ============================================================================

ALTER TABLE people.students   ADD COLUMN deleted boolean NOT NULL DEFAULT false;
ALTER TABLE people.professors ADD COLUMN deleted boolean NOT NULL DEFAULT false;
ALTER TABLE people.admins     ADD COLUMN deleted boolean NOT NULL DEFAULT false;

UPDATE people.students s   SET deleted = true FROM auth.users u WHERE u.id = s.id AND u.deleted = true;
UPDATE people.professors p SET deleted = true FROM auth.users u WHERE u.id = p.id AND u.deleted = true;
UPDATE people.admins a     SET deleted = true FROM auth.users u WHERE u.id = a.id AND u.deleted = true;
