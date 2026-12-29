#!/bin/sh
# First start only, after the roles exist: the password Vault signs in with to create the backend's
# short-lived users. deploy/platform/vault.ps1 generated it and gave it to Vault's database engine too.
psql -q -v ON_ERROR_STOP=1 -v pw="$(cat /run/secrets/postgres/vault_admin_password)" -U "$(cat /run/secrets/postgres/username)" -d "$POSTGRES_DB" \
    <<'SQL'
ALTER ROLE vault_admin WITH LOGIN PASSWORD :'pw';
SQL
