#!/bin/sh
# Postgres refuses a private key that group or others can read, and a Windows bind mount cannot
# carry owner and mode: copy the key and certificate with the right ones, then hand over to the
# image's entrypoint, which drops to the postgres user.
set -eu
install -d -o postgres -g postgres -m 700 /run/postgresql-tls
install -o postgres -g postgres -m 600 /tls/postgres.key /run/postgresql-tls/postgres.key
install -o postgres -g postgres -m 644 /tls/postgres.crt /run/postgresql-tls/postgres.crt
exec docker-entrypoint.sh "$@"
