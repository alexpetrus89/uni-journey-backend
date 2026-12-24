#!/bin/sh
# Runs in the pgbackrest sidecar, as the postgres user.
#
#   pgbackrest.sh schedule   the container's command: stanza-create + check at start, then every
#                            BACKUP_CHECK_SECONDS decide from the repository itself whether a backup
#                            is due (a laptop is off at night: a fixed hour would be missed)
#   pgbackrest.sh <args>     any pgbackrest command, for `docker exec unijourney-pgbackrest ...`
#
# pgBackRest reaches Postgres over the shared Unix socket as the bootstrap superuser, whose name
# Vault renders into /run/secrets/postgres (the official image creates no "postgres" role when
# POSTGRES_USER is set).
set -eu

STANZA="${PGBACKREST_STANZA:-uni_journey}"
export PGBACKREST_STANZA="$STANZA"
export PGBACKREST_PG1_USER="$(cat /run/secrets/postgres/username)"
export PGBACKREST_PG1_DATABASE="${POSTGRES_DB:-uni_journey}"

if [ "${1:-}" != "schedule" ]; then
    exec pgbackrest "$@"
fi

CHECK="${BACKUP_CHECK_SECONDS:-3600}"
FULL_DAYS="${BACKUP_FULL_EVERY_DAYS:-7}"
DIFF_HOURS="${BACKUP_DIFF_EVERY_HOURS:-24}"
MARKER=/var/spool/pgbackrest/last-success

# newest stop time (epoch seconds) of the backups of one type, 0 if none. `info --output=json`
# lists each backup as ..."timestamp":{"start":N,"stop":N},"type":"full|diff|incr"...
newest() {
    pgbackrest info --output=json \
        | grep -o '"timestamp":{"start":[0-9]*,"stop":[0-9]*},"type":"[a-z]*"' \
        | { if [ "$1" = any ]; then cat; else grep "\"type\":\"$1\""; fi; } \
        | sed 's/.*"stop":\([0-9]*\).*/\1/' | sort -n | tail -1 | grep . || echo 0
}

run_backup() {
    echo "pgbackrest: starting a $1 backup ($2)"
    if pgbackrest --type="$1" backup; then
        pgbackrest info | sed 's/^/pgbackrest: /'
        touch "$MARKER"
        echo "pgbackrest: done ($1)"
    else
        echo "pgbackrest: FAILED ($1 backup)" >&2
    fi
}

until pg_isready --quiet --host=/var/run/postgresql; do sleep 5; done

# idempotent: creates the stanza on the first start, only checks it afterwards
pgbackrest stanza-create || echo "pgbackrest: FAILED (stanza-create)" >&2
# forces a WAL switch and waits until that segment is in the repository: archive_command works
pgbackrest check || echo "pgbackrest: FAILED (check: WAL archiving does not reach the repository)" >&2

while true; do
    now=$(date +%s)
    full=$(newest full)
    any=$(newest any)
    if [ "$full" -eq 0 ]; then
        run_backup full "no full backup yet"
    elif [ $(( now - full )) -ge $(( FULL_DAYS * 86400 )) ]; then
        run_backup full "last full $(( (now - full) / 86400 )) days ago"
    elif [ $(( now - any )) -ge $(( DIFF_HOURS * 3600 )) ]; then
        run_backup diff "last backup $(( (now - any) / 3600 )) hours ago"
    else
        touch "$MARKER"
        echo "pgbackrest: nothing due (last backup $(( (now - any) / 3600 )) hours ago, last full $(( (now - full) / 86400 )) days ago)"
    fi
    sleep "$CHECK"
done
