-- ============================================================
-- V36: requests to change degree course, with their attachments
--
-- A request belongs to an account and names the career it would leave (register). The states that only a later release
-- writes (ACCEPTED, REJECTED, CONFIRMED, EXPIRED) are allowed already: adding them there would mean changing the check
-- under a version that is still running. One open request per account: the application asks first, the index answers
-- two requests at the same moment.
-- ============================================================

CREATE TABLE academic.degree_change_requests (
    id             uuid        NOT NULL,
    account_id     uuid        NOT NULL,
    register       varchar(6)  NOT NULL,
    origin_id      uuid        NOT NULL,
    destination_id uuid        NOT NULL,
    curriculum     varchar(100),            -- its name, as in the study plan
    motivation     varchar(2000),
    notes          varchar(2000),
    status         varchar(20) NOT NULL,
    created_at     timestamptz NOT NULL,
    updated_at     timestamptz NOT NULL,
    submitted_at   timestamptz,
    closed_at      timestamptz,
    CONSTRAINT degree_change_requests_pkey PRIMARY KEY (id),
    CONSTRAINT fk_degree_change_requests_account FOREIGN KEY (account_id) REFERENCES auth.users (id),
    CONSTRAINT fk_degree_change_requests_origin FOREIGN KEY (origin_id) REFERENCES academic.degree_courses (id),
    CONSTRAINT fk_degree_change_requests_destination FOREIGN KEY (destination_id) REFERENCES academic.degree_courses (id),
    CONSTRAINT ck_degree_change_requests_destination CHECK (destination_id <> origin_id),
    CONSTRAINT ck_degree_change_requests_status CHECK (
        status IN ('DRAFT', 'SUBMITTED', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'CONFIRMED', 'EXPIRED')),
    CONSTRAINT ck_degree_change_requests_submitted CHECK (
        (status = 'DRAFT') = (submitted_at IS NULL) AND (status = 'DRAFT' OR motivation IS NOT NULL)),
    CONSTRAINT ck_degree_change_requests_closed CHECK (
        (status IN ('REJECTED', 'WITHDRAWN', 'CONFIRMED', 'EXPIRED')) = (closed_at IS NOT NULL))
);
CREATE INDEX ix_degree_change_requests_account ON academic.degree_change_requests (account_id);
CREATE INDEX ix_degree_change_requests_destination ON academic.degree_change_requests (destination_id, status);
-- contract: the table is born here, so the previous version writes no rows that this index could refuse
CREATE UNIQUE INDEX ux_degree_change_requests_open ON academic.degree_change_requests (account_id)
    WHERE status IN ('DRAFT', 'SUBMITTED', 'ACCEPTED');

CREATE TABLE academic.degree_change_attachments (
    id          uuid         NOT NULL,
    request_id  uuid         NOT NULL,
    file_name   varchar(150) NOT NULL,
    type        varchar(10)  NOT NULL,
    size        integer      NOT NULL,
    uploaded_at timestamptz  NOT NULL,
    content     bytea        NOT NULL,
    CONSTRAINT degree_change_attachments_pkey PRIMARY KEY (id),
    CONSTRAINT fk_degree_change_attachments_request FOREIGN KEY (request_id)
        REFERENCES academic.degree_change_requests (id) ON DELETE CASCADE,
    CONSTRAINT ck_degree_change_attachments_type CHECK (type IN ('PDF', 'JPEG', 'PNG')),
    CONSTRAINT ck_degree_change_attachments_size CHECK (size = octet_length(content) AND size BETWEEN 1 AND 5242880)
);
CREATE INDEX ix_degree_change_attachments_request ON academic.degree_change_attachments (request_id);

-- PDF, JPEG and PNG are compressed already: kept out of the row as they are, without trying again
ALTER TABLE academic.degree_change_attachments ALTER COLUMN content SET STORAGE EXTERNAL;
