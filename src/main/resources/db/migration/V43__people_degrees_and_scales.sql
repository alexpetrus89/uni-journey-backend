-- ============================================================
-- V43: what an Italian bachelor's student with an Italian tax code did not need
-- ============================================================

-- People without an Italian tax code: kind, country and number of a foreign document. tax_code then holds a placeholder made
-- from the document (EXT_ and part of its hash): its unique index still tells the people apart, and the previous version, which
-- does not know these columns, still loads the account.
ALTER TABLE auth.users ADD COLUMN document_kind    varchar(20);
ALTER TABLE auth.users ADD COLUMN document_country varchar(2);
ALTER TABLE auth.users ADD COLUMN document_number  varchar(20);

-- A postcode that is not five digits. zip_code is then 00000, which the previous version accepts.
ALTER TABLE auth.users ADD COLUMN postal_code varchar(10);

-- contract: the previous version does not know the columns, and with all of them null the check passes
ALTER TABLE auth.users ADD CONSTRAINT ck_users_document CHECK (
    num_nulls(document_kind, document_country, document_number) = 3
    OR (num_nulls(document_kind, document_country, document_number) = 0
        AND document_kind IN ('PASSPORT', 'NATIONAL_ID') AND document_country ~ '^[A-Z]{2}$' AND document_country <> 'IT'
        AND document_number ~ '^[A-Z0-9]{4,20}$'));

-- A third kind of degree course: the five-year master's degree, entered with a school diploma.
ALTER TABLE academic.degree_courses DROP CONSTRAINT degree_courses_graduation_class_check;

-- contract: one more kind is allowed and none is taken away. The previous version cannot read a degree course of the new kind, so none
-- is written here: the first one goes in after this release
ALTER TABLE academic.degree_courses
    ADD CONSTRAINT degree_courses_graduation_class_check CHECK (graduation_class IN ('BACHELOR', 'MASTER', 'SINGLE_CYCLE', 'PHD'));

-- Its limits in the regulation: the defaults are those of the law (D.M. 1649/2023, art. 3 and 4)
ALTER TABLE academic.regulations ADD COLUMN single_cycle_free_choice_cfu integer NOT NULL DEFAULT 8;
ALTER TABLE academic.regulations ADD COLUMN single_cycle_max_exams       integer NOT NULL DEFAULT 30;

-- contract: the previous version does not know the columns, and the defaults pass the check
ALTER TABLE academic.regulations ADD CONSTRAINT ck_regulations_single_cycle
    CHECK (single_cycle_free_choice_cfu BETWEEN 8 AND 60 AND single_cycle_max_exams BETWEEN 1 AND 30);

-- The bachelor's degree of another university, declared by who enrols in a master's degree course. One for each person: it is a
-- fact about them and not about a career. Until it is VERIFIED the student books no exam.
CREATE TABLE people.external_degrees (
    account_id  uuid          NOT NULL,
    university  varchar(150)  NOT NULL,
    title       varchar(150)  NOT NULL,
    country     varchar(2)    NOT NULL,
    awarded_on  date          NOT NULL,
    grade       varchar(20),
    status      varchar(20)   NOT NULL,
    reasons     varchar(1000),
    declared_at timestamptz   NOT NULL,
    decided_at  timestamptz,
    version     bigint        NOT NULL DEFAULT 0,
    CONSTRAINT external_degrees_pkey PRIMARY KEY (account_id),
    CONSTRAINT fk_external_degrees_account FOREIGN KEY (account_id) REFERENCES auth.users (id),
    CONSTRAINT ck_external_degrees_country CHECK (country ~ '^[A-Z]{2}$'),
    CONSTRAINT ck_external_degrees_status CHECK (status IN ('DECLARED', 'VERIFIED', 'REJECTED')),
    CONSTRAINT ck_external_degrees_decision CHECK ((status = 'DECLARED') = (decided_at IS NULL)),
    CONSTRAINT ck_external_degrees_reasons CHECK ((status = 'REJECTED') = (reasons IS NOT NULL))
);
