-- ============================================================
-- V42: the university's teaching regulations, each valid from an academic year on
--
-- What was written in the code (thresholds, tolerances, last days of the lectures) becomes a row. A row holds from its
-- first year until the next row begins: one key, no last day, so two regulations can neither overlap nor leave a gap.
-- The limits of the law (D.M. 1648 and 1649 of 2023) are CHECKs: no university may loosen them.
-- ============================================================

CREATE TABLE academic.regulations (
    first_year                integer    NOT NULL,
    first_semester_end        varchar(5) NOT NULL,
    second_semester_end       varchar(5) NOT NULL,
    second_year_entry_cfu     integer    NOT NULL,
    third_year_entry_cfu      integer    NOT NULL,
    year_cfu_tolerance        integer    NOT NULL,
    bachelor_free_choice_cfu  integer    NOT NULL,
    master_free_choice_cfu    integer    NOT NULL,
    bachelor_max_exams        integer    NOT NULL,
    master_max_exams          integer    NOT NULL,
    internship_required       boolean    NOT NULL,
    module_validity_years     integer    NOT NULL,
    version                   bigint     NOT NULL DEFAULT 0,
    CONSTRAINT regulations_pkey PRIMARY KEY (first_year),
    CONSTRAINT ck_regulations_first_year CHECK (first_year BETWEEN 1900 AND 2200),
    CONSTRAINT ck_regulations_days CHECK (first_semester_end ~ '^[01][0-9]-[0-3][0-9]$' AND second_semester_end ~ '^[01][0-9]-[0-3][0-9]$'),
    CONSTRAINT ck_regulations_entry CHECK (second_year_entry_cfu BETWEEN 1 AND 60 AND third_year_entry_cfu BETWEEN second_year_entry_cfu + 1 AND 120),
    CONSTRAINT ck_regulations_tolerance CHECK (year_cfu_tolerance BETWEEN 0 AND 30),
    CONSTRAINT ck_regulations_free_choice CHECK (bachelor_free_choice_cfu BETWEEN 12 AND 60 AND master_free_choice_cfu BETWEEN 8 AND 60),
    CONSTRAINT ck_regulations_exams CHECK (bachelor_max_exams BETWEEN 1 AND 20 AND master_max_exams BETWEEN 1 AND 12),
    CONSTRAINT ck_regulations_validity CHECK (module_validity_years BETWEEN 1 AND 5)
);

-- The rules the code had until now: nothing changes for who is already enrolled
INSERT INTO academic.regulations
VALUES (2000, '01-08', '06-11', 18, 42, 6, 12, 8, 20, 12, true, 1, 0);

-- The last academic year in which a passed module counts. The regulation of the student decides it once, when the grade is
-- accepted. Null (what the previous version writes): the year in which it was passed
ALTER TABLE academic.module_results ADD COLUMN valid_through integer;

-- contract: the previous version does not know the column, and a null passes the check
ALTER TABLE academic.module_results
    ADD CONSTRAINT ck_module_results_valid_through CHECK (valid_through >= academic_year);

ALTER TABLE people.admin_permissions DROP CONSTRAINT ck_admin_permissions_permission;

-- contract: one more panel is allowed and none is taken away, so what the previous version writes is still accepted
ALTER TABLE people.admin_permissions
    ADD CONSTRAINT ck_admin_permissions_permission CHECK (permission IN (
        'STUDENTS', 'PROFESSORS', 'PREREQUISITES', 'INSTITUTION', 'REGULATIONS', 'ACCOUNT_CREATION', 'ACCOUNTS', 'BLOCKED_IPS',
        'AUDIT_LOG', 'MONITORING', 'MESSAGE_BROKER', 'SERVER'));
