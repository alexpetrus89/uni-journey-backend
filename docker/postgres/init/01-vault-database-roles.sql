-- Roles for the Vault database secrets engine.
--
-- * uni_journey_owner : NOLOGIN, owns the database, its schemas and every object in them.
-- * vault_admin       : the user Vault connects with to create/drop the dynamic users.
--                       Not a superuser. LOGIN + password are set by
--                       docker/vault/setup-database-engine.ps1, then rotated by Vault.
-- * v-...             : dynamic users created by Vault for the backend. They log in with
--                       `role = uni_journey_owner` preset, so whatever they create
--                       (Flyway, Hibernate ddl-auto) is owned by uni_journey_owner and
--                       survives the user being dropped when its lease ends.
--
-- Runs automatically on a fresh Postgres volume (/docker-entrypoint-initdb.d) and is
-- idempotent, so setup-database-engine.ps1 also applies it to an existing database.

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'uni_journey_owner') THEN
        CREATE ROLE uni_journey_owner NOLOGIN;
    END IF;

    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'vault_admin') THEN
        CREATE ROLE vault_admin NOLOGIN CREATEROLE;
    END IF;
END
$$;

-- vault_admin hands out membership of uni_journey_owner and, through
-- createrole_self_grant, keeps the privileges of the users it creates so that
-- REASSIGN OWNED / DROP OWNED work in the revocation statements.
GRANT uni_journey_owner TO vault_admin WITH ADMIN OPTION;
ALTER ROLE vault_admin SET createrole_self_grant = 'set, inherit';

-- Hand the existing objects (created so far by the bootstrap superuser) over to uni_journey_owner.
-- Not what 02-audit-owner.sql gave to uni_journey_audit: giving the audit trail back to the role that
-- writes it would undo its protection.
DO $$
DECLARE
    obj record;
BEGIN
    EXECUTE format('ALTER DATABASE %I OWNER TO uni_journey_owner', current_database());

    -- `public` is owned by pg_database_owner, i.e. by uni_journey_owner from now on.
    FOR obj IN
        SELECT nspname
        FROM pg_namespace
        WHERE nspname NOT LIKE 'pg\_%'
          AND nspname NOT IN ('information_schema', 'public', 'db_admin')
          AND pg_get_userbyid(nspowner) NOT IN ('uni_journey_owner', 'uni_journey_audit')
    LOOP
        EXECUTE format('ALTER SCHEMA %I OWNER TO uni_journey_owner', obj.nspname);
    END LOOP;

    -- Tables, views, materialized views, foreign tables. Sequences owned by a column
    -- (serial / identity) follow their table. Extension members (pgcrypto) are skipped.
    FOR obj IN
        SELECT c.oid::regclass AS name,
               CASE c.relkind
                   WHEN 'v' THEN 'VIEW'
                   WHEN 'm' THEN 'MATERIALIZED VIEW'
                   WHEN 'f' THEN 'FOREIGN TABLE'
                   ELSE 'TABLE'
               END AS kind
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname NOT LIKE 'pg\_%'
          AND n.nspname NOT IN ('information_schema', 'db_admin')
          AND c.relkind IN ('r', 'p', 'v', 'm', 'f')
          AND pg_get_userbyid(c.relowner) NOT IN ('uni_journey_owner', 'uni_journey_audit')
          AND NOT EXISTS (SELECT 1 FROM pg_depend d
                          WHERE d.classid = 'pg_class'::regclass AND d.objid = c.oid AND d.deptype = 'e')
    LOOP
        EXECUTE format('ALTER %s %s OWNER TO uni_journey_owner', obj.kind, obj.name);
    END LOOP;

    -- Standalone sequences.
    FOR obj IN
        SELECT c.oid::regclass AS name
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname NOT LIKE 'pg\_%'
          AND n.nspname NOT IN ('information_schema', 'db_admin')
          AND c.relkind = 'S'
          AND pg_get_userbyid(c.relowner) NOT IN ('uni_journey_owner', 'uni_journey_audit')
          AND NOT EXISTS (SELECT 1 FROM pg_depend d
                          WHERE d.classid = 'pg_class'::regclass AND d.objid = c.oid AND d.deptype IN ('a', 'i', 'e'))
    LOOP
        EXECUTE format('ALTER SEQUENCE %s OWNER TO uni_journey_owner', obj.name);
    END LOOP;

    -- Functions and procedures outside extensions.
    FOR obj IN
        SELECT p.oid::regprocedure AS name, CASE p.prokind WHEN 'p' THEN 'PROCEDURE' ELSE 'FUNCTION' END AS kind
        FROM pg_proc p
        JOIN pg_namespace n ON n.oid = p.pronamespace
        WHERE n.nspname NOT LIKE 'pg\_%'
          AND n.nspname NOT IN ('information_schema', 'db_admin')
          AND p.prokind IN ('f', 'p')
          AND pg_get_userbyid(p.proowner) NOT IN ('uni_journey_owner', 'uni_journey_audit')
          AND NOT EXISTS (SELECT 1 FROM pg_depend d
                          WHERE d.classid = 'pg_proc'::regclass AND d.objid = p.oid AND d.deptype = 'e')
    LOOP
        EXECUTE format('ALTER %s %s OWNER TO uni_journey_owner', obj.kind, obj.name);
    END LOOP;
END
$$;
