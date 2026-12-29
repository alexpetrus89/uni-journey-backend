-- The audit trail belongs to nobody who writes it.
--
-- The backend acts as uni_journey_owner, and in PostgreSQL the owner of a table can always empty it,
-- switch its triggers off or drop it: no trigger or REVOKE stops an owner. So audit.* is handed to
-- uni_journey_audit, a role nobody logs in as and nobody is a member of, and the backend keeps only
-- what a writer needs: add a record, read them, and call audit.purge_audit_event, which deletes records
-- past the retention and never one younger than a year.
--
-- db_admin.seal_audit() makes the handover. It needs the superuser's rights, which Flyway does not
-- have: hence SECURITY DEFINER, no parameters, a fixed search_path, names written out in full. Calling
-- it again can only take rights away. Who calls it: migration V28 on a new database, and the end of this
-- script on an existing one.
--
-- Runs automatically on a fresh Postgres volume and is idempotent: start.ps1 applies it at every start.
-- A later migration that must change audit.* does it through this file, not as uni_journey_owner.

SET client_min_messages = warning;   -- a second run would announce what already exists

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'uni_journey_audit') THEN
        CREATE ROLE uni_journey_audit NOLOGIN;
    END IF;
END
$$;

CREATE SCHEMA IF NOT EXISTS db_admin;
GRANT USAGE ON SCHEMA db_admin TO uni_journey_owner;

CREATE OR REPLACE FUNCTION db_admin.seal_audit() RETURNS void
    LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog, pg_temp AS
$$
BEGIN
    ALTER SCHEMA audit OWNER TO uni_journey_audit;
    ALTER TABLE audit.audit_event OWNER TO uni_journey_audit;
    ALTER FUNCTION audit.protect_audit_event() OWNER TO uni_journey_audit;
    ALTER FUNCTION audit.refuse_truncate() OWNER TO uni_journey_audit;
    ALTER FUNCTION audit.purge_audit_event(timestamptz) OWNER TO uni_journey_audit;

    REVOKE ALL ON SCHEMA audit FROM PUBLIC, uni_journey_owner;
    REVOKE ALL ON audit.audit_event FROM PUBLIC, uni_journey_owner;
    REVOKE ALL ON FUNCTION audit.purge_audit_event(timestamptz) FROM PUBLIC, uni_journey_owner;

    GRANT USAGE ON SCHEMA audit TO uni_journey_owner;
    GRANT SELECT, INSERT ON audit.audit_event TO uni_journey_owner;
    GRANT EXECUTE ON FUNCTION audit.purge_audit_event(timestamptz) TO uni_journey_owner;
END
$$;

REVOKE ALL ON FUNCTION db_admin.seal_audit() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION db_admin.seal_audit() TO uni_journey_owner;

-- An existing database whose V28 ran before this script.
DO $$
BEGIN
    IF to_regprocedure('audit.purge_audit_event(timestamptz)') IS NOT NULL THEN
        PERFORM db_admin.seal_audit();
    END IF;
END
$$;
