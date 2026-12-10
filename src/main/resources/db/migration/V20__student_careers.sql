-- ============================================================================
-- V20: student careers
--
-- A person who graduates from a bachelor degree can enroll in a master degree
-- with the same account. Each enrollment is a career with its own register,
-- degree course, study plan and booklet (the booklet, the appeals and the
-- outcomes are keyed by register), so people.students becomes one row per
-- career instead of one row per account:
--   * id stays the primary key, now the career id (existing rows keep the
--     account id as career id, so nothing that stored it changes);
--   * account_id references the account (it was the primary key);
--   * status: ACTIVE, or GRADUATED with date, final grade and honours;
--   * is_current marks the career the account works with: the active one, or
--     the last closed one until the next enrollment.
-- An account has at most one current and at most one active career.
-- ============================================================================

ALTER TABLE people.students
    ADD COLUMN account_id   uuid,
    ADD COLUMN status       varchar(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN is_current   boolean     NOT NULL DEFAULT true,
    ADD COLUMN enrolled_on  date,
    ADD COLUMN graduated_on date,
    ADD COLUMN final_grade  integer,
    ADD COLUMN final_honors boolean     NOT NULL DEFAULT false;

UPDATE people.students s
SET account_id  = s.id,
    enrolled_on = COALESCE(u.created_at::date, CURRENT_DATE)
FROM auth.users u
WHERE u.id = s.id;

UPDATE people.students SET account_id = id, enrolled_on = CURRENT_DATE WHERE account_id IS NULL;

ALTER TABLE people.students
    ALTER COLUMN account_id  SET NOT NULL,
    ALTER COLUMN enrolled_on SET NOT NULL,
    ALTER COLUMN enrolled_on SET DEFAULT CURRENT_DATE,
    DROP CONSTRAINT fk_students_user,
    ADD CONSTRAINT fk_students_account FOREIGN KEY (account_id) REFERENCES auth.users (id),
    ADD CONSTRAINT ck_students_status CHECK (status IN ('ACTIVE', 'GRADUATED')),
    ADD CONSTRAINT ck_students_graduation CHECK (
        (status = 'GRADUATED') = (graduated_on IS NOT NULL AND final_grade IS NOT NULL)
    ),
    ADD CONSTRAINT ck_students_final_grade CHECK (final_grade IS NULL OR final_grade BETWEEN 66 AND 110),
    ADD CONSTRAINT ck_students_final_honors CHECK (NOT final_honors OR final_grade = 110),
    -- the current career is the active one when there is one
    ADD CONSTRAINT ck_students_active_is_current CHECK (status <> 'ACTIVE' OR is_current);

CREATE INDEX ix_students_account ON people.students (account_id);

CREATE UNIQUE INDEX uq_students_current_career
    ON people.students (account_id) WHERE is_current AND NOT deleted;

CREATE UNIQUE INDEX uq_students_active_career
    ON people.students (account_id) WHERE status = 'ACTIVE' AND NOT deleted;

-- The dev seeds (db/seed, V1000+) insert careers without account_id: on a fresh
-- database they run after this migration, and their id is the account id.
CREATE FUNCTION people.default_student_account() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.account_id := COALESCE(NEW.account_id, NEW.id);
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_students_default_account
    BEFORE INSERT ON people.students
    FOR EACH ROW WHEN (NEW.account_id IS NULL)
    EXECUTE FUNCTION people.default_student_account();
