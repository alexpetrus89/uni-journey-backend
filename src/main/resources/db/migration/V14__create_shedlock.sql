-- ShedLock: one row per scheduled job; the instance holding the lock runs the job, the others skip
-- it. Polling jobs (outbox relay, notification delivery) don't use it: they already split the work
-- with SELECT ... FOR UPDATE SKIP LOCKED.
CREATE TABLE public.shedlock (
    name       VARCHAR(64)  NOT NULL,
    lock_until TIMESTAMPTZ  NOT NULL,
    locked_at  TIMESTAMPTZ  NOT NULL,
    locked_by  VARCHAR(255) NOT NULL,
    CONSTRAINT pk_shedlock PRIMARY KEY (name)
);
