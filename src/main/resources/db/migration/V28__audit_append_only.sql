-- The audit trail can only grow, also for the role that writes it.
--
-- V15's trigger works row by row, so it does not see TRUNCATE, and the owner of a table can switch
-- its triggers off anyway. Ownership therefore goes to a role of its own (docker/postgres/init/
-- 02-audit-owner.sql, which explains it); the backend may add and read records, and delete the old ones
-- only through the function below.

CREATE FUNCTION audit.refuse_truncate() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'audit.audit_event is append-only';
END
$$;

CREATE TRIGGER trg_audit_event_no_truncate
    BEFORE TRUNCATE ON audit.audit_event
    FOR EACH STATEMENT EXECUTE FUNCTION audit.refuse_truncate();

-- Runs with the rights of its owner: the caller needs no DELETE. The one-year floor is here, not
-- in the caller's hands; V15's trigger checks it again.
CREATE FUNCTION audit.purge_audit_event(cutoff timestamptz) RETURNS integer
    LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog, pg_temp AS
$$
DECLARE
    deleted integer;
BEGIN
    DELETE FROM audit.audit_event WHERE occurred_at < least(cutoff, now() - INTERVAL '1 year');
    GET DIAGNOSTICS deleted = ROW_COUNT;
    RETURN deleted;
END
$$;

REVOKE ALL ON FUNCTION audit.purge_audit_event(timestamptz) FROM PUBLIC;

-- Databases without the roles of docker/postgres/init (tests, throwaway stacks) stay as they are.
DO $$
BEGIN
    IF to_regprocedure('db_admin.seal_audit()') IS NOT NULL THEN
        PERFORM db_admin.seal_audit();
    ELSE
        RAISE NOTICE 'db_admin.seal_audit() is missing: audit.* stays with the role that runs the migrations';
    END IF;
END
$$;
