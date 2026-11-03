-- ============================================================
-- DOMAIN EVENT OUTBOX
-- ============================================================

CREATE SCHEMA events;

CREATE TABLE events.outbox_message
(
    id               uuid                        NOT NULL,
    event_type       varchar(255)                NOT NULL,
    payload          text                        NOT NULL,
    event_key        varchar(255)                NOT NULL,
    status           varchar(255)                NOT NULL,
    retry_count      integer                     NOT NULL,
    created_at       timestamp(6) with time zone NOT NULL,
    last_attempt_at  timestamp(6) with time zone,
    next_attempt_at  timestamp(6) with time zone NOT NULL,
    error_message    text,
    version          bigint                      NOT NULL,

    CONSTRAINT pk_outbox_message
        PRIMARY KEY (id),

    CONSTRAINT uq_outbox_event_key
        UNIQUE (event_key),

    CONSTRAINT ck_outbox_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED'))
);

-- Indice parziale per i messaggi ancora da elaborare
CREATE INDEX ix_outbox_open
    ON events.outbox_message (created_at)
    WHERE status IN ('PENDING', 'PROCESSING');