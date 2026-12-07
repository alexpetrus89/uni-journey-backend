-- Audit trail: who did what, on what, when, from where, with which outcome.
-- Append-only: UPDATE is refused, and DELETE only for rows past the minimum retention (1 year),
-- so neither the application nor a mistaken query can rewrite recent history. The retention job
-- deletes rows older than app.audit.retention (5 years by default).
CREATE SCHEMA IF NOT EXISTS audit;

CREATE TABLE audit.audit_event (
    id          UUID         NOT NULL,
    occurred_at TIMESTAMPTZ  NOT NULL,
    actor       VARCHAR(255),
    actor_role  VARCHAR(32),
    action      VARCHAR(64)  NOT NULL,
    target_type VARCHAR(32),
    target_id   VARCHAR(255),
    outcome     VARCHAR(16)  NOT NULL,
    error_code  VARCHAR(64),
    client_ip   VARCHAR(64),
    details     JSONB,
    CONSTRAINT pk_audit_event PRIMARY KEY (id),
    CONSTRAINT ck_audit_event_outcome CHECK (outcome IN ('SUCCESS', 'FAILURE'))
);

CREATE INDEX ix_audit_event_occurred_at ON audit.audit_event (occurred_at DESC);
CREATE INDEX ix_audit_event_actor ON audit.audit_event (actor, occurred_at DESC);
CREATE INDEX ix_audit_event_target ON audit.audit_event (target_type, target_id, occurred_at DESC);
CREATE INDEX ix_audit_event_action ON audit.audit_event (action, occurred_at DESC);

CREATE FUNCTION audit.protect_audit_event() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_OP = 'UPDATE' THEN
        RAISE EXCEPTION 'audit.audit_event is append-only';
    END IF;
    IF OLD.occurred_at > now() - INTERVAL '1 year' THEN
        RAISE EXCEPTION 'audit records younger than one year cannot be deleted';
    END IF;
    RETURN OLD;
END
$$;

CREATE TRIGGER trg_audit_event_protect
    BEFORE UPDATE OR DELETE ON audit.audit_event
    FOR EACH ROW EXECUTE FUNCTION audit.protect_audit_event();
