
-- ============================================================
-- NOTIFICATION DELIVERY
-- ============================================================

CREATE TABLE communication.notification_delivery
(
    id                  UUID                        NOT NULL,
    notification_id     BIGINT,
    event_id            UUID                        NOT NULL,

    channel             VARCHAR(30)                 NOT NULL,

    recipient_user_id   UUID,
    recipient_email     VARCHAR(320),
    recipient_key       VARCHAR(320)                NOT NULL,

    subject             VARCHAR(255)                NOT NULL,
    message             TEXT                        NOT NULL,

    status              VARCHAR(30)                 NOT NULL,

    created_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    next_attempt_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    last_attempt_at     TIMESTAMP(6) WITH TIME ZONE,

    accepted_at         TIMESTAMP(6) WITH TIME ZONE,
    received_at         TIMESTAMP(6) WITH TIME ZONE,

    last_error          TEXT,

    version             BIGINT                      NOT NULL DEFAULT 0,

    CONSTRAINT pk_notification_delivery
        PRIMARY KEY (id),

    CONSTRAINT fk_notification_delivery_notification
        FOREIGN KEY (notification_id)
        REFERENCES communication.notifications (id)
        ON DELETE SET NULL,

    CONSTRAINT uq_notification_delivery_event_recipient_channel
        UNIQUE (event_id, recipient_key, channel),

    CONSTRAINT ck_notification_delivery_channel
        CHECK (channel IN ('EMAIL', 'WEB_SOCKET')),

    CONSTRAINT ck_notification_delivery_status
        CHECK (
            status IN (
                'PENDING',
                'PROCESSING',
                'AWAITING_ACK',
                'ACCEPTED',
                'RECEIVED',
                'FAILED'
            )
        ),

    CONSTRAINT ck_notification_delivery_channel_status
        CHECK (
            (
                channel = 'EMAIL'
                AND status IN (
                    'PENDING',
                    'PROCESSING',
                    'ACCEPTED',
                    'FAILED'
                )
            )
            OR
            (
                channel = 'WEB_SOCKET'
                AND status IN (
                    'PENDING',
                    'PROCESSING',
                    'AWAITING_ACK',
                    'RECEIVED',
                    'FAILED'
                )
            )
        ),

    CONSTRAINT ck_notification_delivery_recipient
        CHECK (
            (
                channel = 'EMAIL'
                AND recipient_email IS NOT NULL
                AND length(trim(recipient_email)) > 0
                AND recipient_key = lower(trim(recipient_email))
            )
            OR
            (
                channel = 'WEB_SOCKET'
                AND recipient_user_id IS NOT NULL
                AND recipient_email IS NULL
                AND recipient_key = recipient_user_id::VARCHAR
            )
        ),

    CONSTRAINT ck_notification_delivery_accepted_at
        CHECK (
            (status = 'ACCEPTED') = (accepted_at IS NOT NULL)
        ),

    CONSTRAINT ck_notification_delivery_received_at
        CHECK (
            (status = 'RECEIVED') = (received_at IS NOT NULL)
        ),

    CONSTRAINT ck_notification_delivery_version
        CHECK (version >= 0)
);


-- ============================================================
-- NOTIFICATION DELIVERY INDEXES
-- ============================================================

-- Consegne da elaborare o da recuperare
CREATE INDEX ix_notification_delivery_pending
    ON communication.notification_delivery
        (next_attempt_at, created_at, id)
    WHERE status IN ('PENDING', 'PROCESSING');

-- Consegne WebSocket in attesa di ACK
CREATE INDEX ix_notification_delivery_awaiting_ack
    ON communication.notification_delivery
        (next_attempt_at, id)
    WHERE status = 'AWAITING_ACK';

-- Ricerca delle consegne appartenenti a una notifica
CREATE INDEX ix_notification_delivery_notification
    ON communication.notification_delivery (notification_id)
    WHERE notification_id IS NOT NULL;

-- Ricerca dello storico delle consegne di un utente
CREATE INDEX ix_notification_delivery_user
    ON communication.notification_delivery
        (recipient_user_id, created_at DESC)
    WHERE recipient_user_id IS NOT NULL;


-- ============================================================
-- NOTIFICATION DELIVERY ATTEMPT
-- ============================================================

CREATE TABLE communication.notification_delivery_attempt
(
    id                  UUID                        NOT NULL,
    delivery_id         UUID                        NOT NULL,
    attempt_number      INTEGER                     NOT NULL,

    started_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    completed_at        TIMESTAMP(6) WITH TIME ZONE,

    status              VARCHAR(30)                 NOT NULL,

    transport_reference VARCHAR(255),

    error_code          VARCHAR(100),
    error_message       TEXT,

    CONSTRAINT pk_notification_delivery_attempt
        PRIMARY KEY (id),

    CONSTRAINT fk_notification_delivery_attempt_delivery
        FOREIGN KEY (delivery_id)
        REFERENCES communication.notification_delivery (id)
        ON DELETE CASCADE,

    CONSTRAINT uq_notification_delivery_attempt_number
        UNIQUE (delivery_id, attempt_number),

    CONSTRAINT ck_notification_delivery_attempt_number
        CHECK (attempt_number > 0),

    CONSTRAINT ck_notification_delivery_attempt_status
        CHECK (
            status IN (
                'IN_PROGRESS',
                'SUCCEEDED',
                'FAILED',
                'TIMED_OUT'
            )
        ),

    CONSTRAINT ck_notification_delivery_attempt_completion
        CHECK (
            (status = 'IN_PROGRESS' AND completed_at IS NULL)
            OR
            (status <> 'IN_PROGRESS' AND completed_at IS NOT NULL)
        )
);


-- ============================================================
-- NOTIFICATION DELIVERY ATTEMPT INDEXES
-- ============================================================

CREATE INDEX ix_notification_delivery_attempt_delivery
    ON communication.notification_delivery_attempt
        (delivery_id, attempt_number DESC);
