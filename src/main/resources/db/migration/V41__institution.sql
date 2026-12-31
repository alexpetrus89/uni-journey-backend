-- ============================================================
-- V41: the university this installation serves
--
-- One installation is one university: its profile is a table that can hold one row only (the key admits a single value),
-- and no other table refers to it. A column with the university in every table would repeat the same value everywhere.
-- The logo stays in the database, as the attachments do: it is copied and restored with the rest.
-- ============================================================

CREATE TABLE academic.institution (
    only_row     boolean      NOT NULL DEFAULT true,
    name         varchar(120) NOT NULL,
    english_name varchar(120),
    short_name   varchar(30)  NOT NULL,
    color        varchar(7)   NOT NULL,
    address      varchar(200),
    phone        varchar(30),
    email        varchar(120),
    website      varchar(200),
    language     varchar(2)   NOT NULL,
    logo         bytea,
    logo_type    varchar(20),
    logo_version varchar(36),
    version      bigint       NOT NULL DEFAULT 0,
    CONSTRAINT institution_pkey PRIMARY KEY (only_row),
    CONSTRAINT ck_institution_only_row CHECK (only_row),
    CONSTRAINT ck_institution_color CHECK (color ~ '^#[0-9a-f]{6}$'),
    CONSTRAINT ck_institution_language CHECK (language IN ('IT', 'EN')),
    CONSTRAINT ck_institution_logo CHECK (num_nulls(logo, logo_type, logo_version) IN (0, 3)),
    CONSTRAINT ck_institution_logo_type CHECK (logo_type IN ('image/png', 'image/jpeg')),
    CONSTRAINT ck_institution_logo_size CHECK (octet_length(logo) BETWEEN 1 AND 262144)
);

-- What the application showed until now, without the contacts, which nobody had written anywhere
INSERT INTO academic.institution (name, english_name, short_name, color, language)
VALUES ('Università UniJourney', 'UniJourney University', 'Uni Journey', '#0e5e67', 'EN');

CREATE TABLE academic.institution_notices (
    id        uuid         NOT NULL,
    level     varchar(10)  NOT NULL,
    text_it   varchar(300) NOT NULL,
    text_en   varchar(300) NOT NULL,
    starts_on date         NOT NULL,
    ends_on   date         NOT NULL,
    CONSTRAINT institution_notices_pkey PRIMARY KEY (id),
    CONSTRAINT ck_institution_notices_level CHECK (level IN ('INFO', 'WARNING')),
    CONSTRAINT ck_institution_notices_days CHECK (starts_on <= ends_on)
);

ALTER TABLE people.admin_permissions DROP CONSTRAINT ck_admin_permissions_permission;

-- contract: one more panel is allowed and none is taken away, so what the previous version writes is still accepted
ALTER TABLE people.admin_permissions
    ADD CONSTRAINT ck_admin_permissions_permission CHECK (permission IN (
        'STUDENTS', 'PROFESSORS', 'PREREQUISITES', 'INSTITUTION', 'ACCOUNT_CREATION', 'ACCOUNTS', 'BLOCKED_IPS',
        'AUDIT_LOG', 'MONITORING', 'MESSAGE_BROKER', 'SERVER'));
