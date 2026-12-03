-- ============================================================================
-- V11: one account, many roles
--
-- An account (auth.users) can hold any combination of the roles ADMIN,
-- STUDENT and PROFESSOR: the roles move from the single auth.users.role column
-- to auth.user_roles, one row per role. The backend no longer maps
-- auth.users.role.
--
-- Why auth.users.role is not dropped here (yet):
-- the dev seeds (db/seed, V1001+) insert into auth.users INCLUDING the role
-- column. On a fresh database Flyway runs V1..V11 BEFORE the seeds, so
-- dropping the column would break them; seeds already applied in the dev
-- database must not be edited either. The column is therefore kept as a
-- legacy, write-only input:
--   * it becomes nullable (Hibernate no longer writes it);
--   * every existing value is copied into auth.user_roles, then cleared;
--   * a trigger copies any value written later (the seed inserts on a fresh
--     database) into auth.user_roles and clears it again.
-- This works both for a fresh database (schema, then seeds) and for the dev
-- database (seeds already applied, this migration applied out-of-order).
-- The column, its check constraint and the trigger can be dropped by a later
-- migration once no seed writes auth.users.role any more.
-- ============================================================================

CREATE TABLE auth.user_roles (
    user_id uuid        NOT NULL,
    role    varchar(20) NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES auth.users (id),
    CONSTRAINT ck_user_roles_role CHECK (role IN ('ADMIN', 'STUDENT', 'PROFESSOR'))
);

-- backfill: one row per existing account (soft-deleted ones included)
INSERT INTO auth.user_roles (user_id, role)
SELECT id, role FROM auth.users WHERE role IS NOT NULL
ON CONFLICT DO NOTHING;

ALTER TABLE auth.users ALTER COLUMN role DROP NOT NULL;
UPDATE auth.users SET role = NULL WHERE role IS NOT NULL;

-- legacy writers (dev seeds): auth.users.role -> auth.user_roles
CREATE FUNCTION auth.copy_legacy_user_role() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO auth.user_roles (user_id, role) VALUES (NEW.id, NEW.role)
    ON CONFLICT DO NOTHING;
    UPDATE auth.users SET role = NULL WHERE id = NEW.id;
    RETURN NULL;
END;
$$;

CREATE TRIGGER trg_users_copy_legacy_role
    AFTER INSERT OR UPDATE OF role ON auth.users
    FOR EACH ROW
    WHEN (NEW.role IS NOT NULL)
    EXECUTE FUNCTION auth.copy_legacy_user_role();
