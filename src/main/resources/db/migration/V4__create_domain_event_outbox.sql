
-- ============================================================
-- DOMAIN EVENT OUTBOX
-- ============================================================

CREATE SCHEMA IF NOT EXISTS events;

CREATE TABLE events.outbox_message
(
    id               UUID                        NOT NULL,
    event_type       VARCHAR(255)                NOT NULL,
    payload          TEXT                        NOT NULL,
    event_id         UUID                        NOT NULL,
    status           VARCHAR(255)                NOT NULL,
    retry_count      INTEGER                     NOT NULL,
    created_at       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    last_attempt_at  TIMESTAMP(6) WITH TIME ZONE,
    next_attempt_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    error_message    TEXT,
    claim_token      UUID,
    version          BIGINT                      NOT NULL,

    CONSTRAINT pk_outbox_message
        PRIMARY KEY (id),

    CONSTRAINT uq_outbox_event_id
        UNIQUE (event_id),

    CONSTRAINT ck_outbox_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),

    CONSTRAINT ck_outbox_retry_count
        CHECK (retry_count >= 0)
);

-- Indice parziale per i messaggi ancora da elaborare
CREATE INDEX ix_outbox_open
    ON events.outbox_message (created_at, id)
    WHERE status IN ('PENDING', 'PROCESSING');

-- Indice parziale per i messaggi già elaborati
CREATE INDEX ix_outbox_closed
    ON events.outbox_message (next_attempt_at, id)
    WHERE status IN ('SENT', 'FAILED');



-- ============================================================
-- CONSUMER INBOX
-- ============================================================

CREATE TABLE events.consumed_event
(
    event_id       UUID                     NOT NULL,
    consumer_name  VARCHAR(200)             NOT NULL,
    consumed_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_consumed_event
        PRIMARY KEY (event_id, consumer_name),

    CONSTRAINT ck_consumed_event_consumer_name
        CHECK (length(trim(consumer_name)) > 0)
);