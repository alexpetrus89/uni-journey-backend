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
REPO2_FULL_DAYS="${BACKUP_REPO2_FULL_EVERY_DAYS:-7}"
MARKER=/var/spool/pgbackrest/last-success

# repo2 (the encrypted off-site copy on Garage) exists only once docker/backup/setup-offsite.ps1
# has run: offsite-secrets then renders its options into conf.d/repo2.conf
repo2() { grep -qs '^repo2-type' /etc/pgbackrest/conf.d/repo2.conf; }

# newest stop time (epoch seconds) of the backups of one type (full, any) in one repository, 0 if
# none. `info --output=json` lists each backup as ..."timestamp":{"start":N,"stop":N},"type":"full"...
newest() {
    pgbackrest info --repo="$2" --output=json \
        | grep -o '"timestamp":{"start":[0-9]*,"stop":[0-9]*},"type":"[a-z]*"' \
        | { if [ "$1" = any ]; then cat; else grep "\"type\":\"$1\""; fi; } \
        | sed 's/.*"stop":\([0-9]*\).*/\1/' | sort -n | tail -1 | grep . || echo 0
}

# run_backup <type> <repo> <reason>
run_backup() {
    echo "pgbackrest: starting a $1 backup on repo$2 ($3)"
    if pgbackrest --repo="$2" --type="$1" backup; then
        pgbackrest info --repo="$2" | sed 's/^/pgbackrest: /'
        echo "pgbackrest: done ($1, repo$2)"
    else
        echo "pgbackrest: FAILED ($1 backup on repo$2)" >&2
        return 1
    fi
}

until pg_isready --quiet --host=/var/run/postgresql; do sleep 5; done

# idempotent: creates the stanza on the first start (on every configured repository), only checks
# it afterwards
pgbackrest stanza-create || echo "pgbackrest: FAILED (stanza-create)" >&2
# forces a WAL switch and waits until that segment is in every repository: archive_command works
pgbackrest check || echo "pgbackrest: FAILED (check: WAL archiving does not reach the repositories)" >&2

while true; do
    # repo1, local: full every FULL_DAYS, differential every DIFF_HOURS
    now=$(date +%s)
    full=$(newest full 1)
    any=$(newest any 1)
    ok=true
    if [ "$full" -eq 0 ]; then
        run_backup full 1 "no full backup yet" || ok=false
    elif [ $(( now - full )) -ge $(( FULL_DAYS * 86400 )) ]; then
        run_backup full 1 "last full $(( (now - full) / 86400 )) days ago" || ok=false
    elif [ $(( now - any )) -ge $(( DIFF_HOURS * 3600 )) ]; then
        run_backup diff 1 "last backup $(( (now - any) / 3600 )) hours ago" || ok=false
    else
        echo "pgbackrest: nothing due on repo1 (last backup $(( (now - any) / 3600 )) hours ago, last full $(( (now - full) / 86400 )) days ago)"
    fi
    if $ok; then touch "$MARKER"; fi

    # repo2, off site: a full every REPO2_FULL_DAYS, less traffic to the "remote" side. The WAL
    # reaches it continuously through archive-push, so PITR works from repo2 alone.
    if repo2; then
        full2=$(newest full 2)
        if [ "$full2" -eq 0 ]; then
            # stanza-create first: repo2 may have been added while this container was running
            pgbackrest stanza-create >/dev/null || true
            run_backup full 2 "no full backup off site yet" || true
        elif [ $(( now - full2 )) -ge $(( REPO2_FULL_DAYS * 86400 )) ]; then
            run_backup full 2 "last full off site $(( (now - full2) / 86400 )) days ago" || true
        else
            echo "pgbackrest: nothing due on repo2 (last full $(( (now - full2) / 86400 )) days ago)"
        fi
    fi
    sleep "$CHECK"
done
