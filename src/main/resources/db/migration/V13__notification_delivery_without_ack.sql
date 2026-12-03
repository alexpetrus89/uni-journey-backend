-- WebSocket deliveries no longer wait for a browser acknowledgement: nothing ever sent one, so
-- they stayed AWAITING_ACK forever. A push handed to the STOMP broker is ACCEPTED, like an e-mail
-- handed to the SMTP server; a push to an offline user is SKIPPED (the notification itself stays
-- in communication.notifications and is listed at the next sign-in).

UPDATE communication.notification_delivery
SET status      = 'ACCEPTED',
    accepted_at = COALESCE(received_at, last_attempt_at, created_at)
WHERE status IN ('AWAITING_ACK', 'RECEIVED');

DROP INDEX IF EXISTS communication.ix_notification_delivery_awaiting_ack;

ALTER TABLE communication.notification_delivery
    DROP CONSTRAINT ck_notification_delivery_received_at,
    DROP CONSTRAINT ck_notification_delivery_channel_status,
    DROP CONSTRAINT ck_notification_delivery_status;

ALTER TABLE communication.notification_delivery
    DROP COLUMN received_at;

ALTER TABLE communication.notification_delivery
    ADD CONSTRAINT ck_notification_delivery_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'ACCEPTED', 'SKIPPED', 'FAILED')),
    ADD CONSTRAINT ck_notification_delivery_channel_status
        CHECK (channel = 'WEB_SOCKET' OR status <> 'SKIPPED');
