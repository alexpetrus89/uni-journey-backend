-- One-off reset of the application schemas, keeping roles and the Vault setup intact.
--
-- Use it when the local database was built by Hibernate ddl-auto / schema.sql (or by an older,
-- renumbered set of Flyway migrations): Flyway then refuses to start ("non-empty schema without
-- schema history table" or checksum/version mismatch). After the reset, the next start of the
-- backend recreates everything from db/migration (+ db/seed with the dev profile).
--
--   Get-Content docker\postgres\reset-app-schemas.sql | docker exec -i unijourney-postgres `
--     sh -c 'psql -v ON_ERROR_STOP=1 -U "$(cat /run/secrets/postgres/username)" -d "$POSTGRES_DB"'
--
-- WARNING: deletes every row of the application. Local development only.

DROP SCHEMA IF EXISTS academic      CASCADE;
DROP SCHEMA IF EXISTS audit         CASCADE;
DROP SCHEMA IF EXISTS auth          CASCADE;
DROP SCHEMA IF EXISTS communication CASCADE;
DROP SCHEMA IF EXISTS events        CASCADE;
DROP SCHEMA IF EXISTS people        CASCADE;
DROP SCHEMA IF EXISTS registry      CASCADE;
DROP SCHEMA IF EXISTS study         CASCADE;
DROP TABLE  IF EXISTS public.flyway_schema_history;
