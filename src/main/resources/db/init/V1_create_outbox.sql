CREATE SCHEMA IF NOT EXISTS events;

CREATE TABLE IF NOT EXISTS events.outbox_message (
    id               uuid                        PRIMARY KEY,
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
    CONSTRAINT uq_outbox_event_key UNIQUE (event_key),
    CONSTRAINT ck_outbox_status CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED'))
);

-- il relay cerca solo messaggi aperti: un indice parziale resta piccolo anche con milioni di righe SENT
CREATE INDEX IF NOT EXISTS ix_outbox_open
    ON events.outbox_message (created_at)
    WHERE status IN ('PENDING', 'PROCESSING');