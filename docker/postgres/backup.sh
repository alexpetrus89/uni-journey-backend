#!/bin/sh
# Nightly logical backups of the UniJourney database (runs in the postgres-backup container).
#
#   - pg_dump in custom format (-Fc): compressed, restorable table by table with pg_restore
#   - written as .partial and renamed only once complete and readable (pg_restore --list)
#   - dumps older than BACKUP_RETENTION_DAYS are removed
#
# The superuser credentials come from the postgres_secrets volume rendered by Vault Agent: they
# never reach the host. Dumps hold personal data: keep the backups folder private and copy it
# off this machine (see docs/runbooks/backup-and-restore.md).
set -eu

DB="${POSTGRES_DB:-uni_journey}"
DIR=/backups
INTERVAL="${BACKUP_INTERVAL_SECONDS:-86400}"
RETRY=600
RETENTION="${BACKUP_RETENTION_DAYS:-14}"
export PGHOST="${PGHOST:-postgres}"
export PGUSER="$(cat /run/secrets/postgres/username)"
export PGPASSWORD="$(cat /run/secrets/postgres/password)"

backup() {
    # what an interrupted or failed run left behind
    rm -f "$DIR/${DB}"-*.dump.partial
    stamp="$(date -u +%Y%m%dT%H%M%SZ)"
    target="$DIR/${DB}-${stamp}.dump"
    echo "backup: dumping ${DB} to ${target}"
    pg_dump --format=custom --compress=6 --dbname="$DB" --file="${target}.partial"
    pg_restore --list "${target}.partial" > /dev/null
    mv "${target}.partial" "$target"
    echo "backup: done ($(du -h "$target" | cut -f1))"
    find "$DIR" -name "${DB}-*.dump" -type f -mtime "+${RETENTION}" -print -delete | sed 's/^/backup: removed /'
}

mkdir -p "$DIR"
until pg_isready --quiet --dbname="$DB"; do sleep 5; done

# Two traps of a plain `while backup; sleep "$INTERVAL"`:
#   - sleep counts the time the machine is awake, so a suspended laptop delays the next run while the
#     copies keep ageing: the due time is compared with the wall clock, every minute at most
#   - `set -e` is off inside a function called by `if` or `||`, so a failed command would go on to the
#     "done" line: the run gets a subshell of its own, outside any condition
# A failed run is tried again after RETRY seconds, not after a whole interval.
due=0
while true; do
    if [ "$(date +%s)" -ge "$due" ]; then
        set +e
        ( set -e; backup )
        status=$?
        set -e
        if [ "$status" -eq 0 ]; then
            due=$(( $(date +%s) + INTERVAL ))
        else
            echo "backup: FAILED, next try in ${RETRY} seconds" >&2
            due=$(( $(date +%s) + RETRY ))
        fi
    fi
    sleep "$(( INTERVAL < 60 ? INTERVAL : 60 ))"
done
