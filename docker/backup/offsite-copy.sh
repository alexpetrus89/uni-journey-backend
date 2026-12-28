#!/bin/sh
# Runs in the offsite-copy container (rclone image): copies the pg_dump files and the Vault
# snapshots to Garage, encrypted on this side with rclone crypt (contents and file names), at start
# and every OFFSITE_INTERVAL_SECONDS. `rclone copy` sends only what the bucket lacks, so a round
# after a laptop night off catches up by itself. Copies older than OFFSITE_RETENTION_DAYS are
# deleted from the bucket (the local folders keep 14 days, the bucket 30).
#
# Log lines `offsite: done` / `offsite: FAILED` feed the Grafana alerts (alerts.md#backup-failed).
set -eu

INTERVAL="${OFFSITE_INTERVAL_SECONDS:-21600}"
RETRY=600
RETENTION="${OFFSITE_RETENTION_DAYS:-30}"
SECRETS=/run/secrets/rclone/rclone.env
MARKER=/tmp/last-success

# rendered by offsite-secrets; empty until docker/backup/setup-offsite.ps1 created the S3 key
if ! grep -qs FILES_S3_KEY_ID "$SECRETS"; then
    echo "offsite: not configured yet, run docker/backup/setup-offsite.ps1" >&2
    exec sleep 2147483647
fi
. "$SECRETS"

# remotes from environment variables, nothing written to disk:
#   garage = the S3 bucket over TLS (dev CA), path-style URLs
#   crypt  = an encrypting view of garage:unijourney-files (XSalsa20-Poly1305, names encrypted too)
export RCLONE_CA_CERT=/tls/ca.crt
# no rclone.conf at all: everything below is configuration
export RCLONE_CONFIG=/dev/null
export RCLONE_CONFIG_GARAGE_TYPE=s3
export RCLONE_CONFIG_GARAGE_PROVIDER=Other
export RCLONE_CONFIG_GARAGE_ENDPOINT=https://s3.unijourney.internal:3443
export RCLONE_CONFIG_GARAGE_REGION=garage
export RCLONE_CONFIG_GARAGE_FORCE_PATH_STYLE=true
export RCLONE_CONFIG_GARAGE_ACCESS_KEY_ID="$FILES_S3_KEY_ID"
export RCLONE_CONFIG_GARAGE_SECRET_ACCESS_KEY="$FILES_S3_SECRET"
export RCLONE_CONFIG_CRYPT_TYPE=crypt
export RCLONE_CONFIG_CRYPT_REMOTE=garage:unijourney-files
# rclone wants the passwords "obscured" (an encoding, not encryption); the rclone obscure command
# reads it from stdin, so the clear password never shows up in a process list
export RCLONE_CONFIG_CRYPT_PASSWORD="$(printf %s "$RCLONE_CRYPT_PASSWORD" | rclone obscure -)"
export RCLONE_CONFIG_CRYPT_PASSWORD2="$(printf %s "$RCLONE_CRYPT_SALT" | rclone obscure -)"
unset FILES_S3_SECRET RCLONE_CRYPT_PASSWORD RCLONE_CRYPT_SALT

round() {
    for kind in postgres vault; do
        rclone copy "/backups/$kind" "crypt:$kind" --stats-one-line --stats-log-level NOTICE
        rclone delete "crypt:$kind" --min-age "${RETENTION}d"
        # in a variable first: a pipe would hide the failure of rclone
        files="$(rclone lsf "crypt:$kind")"
        echo "offsite: $kind has $(printf '%s\n' "$files" | grep -c . || true) files off site"
    done
}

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
        ( set -e; round )
        status=$?
        set -e
        if [ "$status" -eq 0 ]; then
            touch "$MARKER"
            echo "offsite: done"
            due=$(( $(date +%s) + INTERVAL ))
        else
            echo "offsite: FAILED, next try in ${RETRY} seconds" >&2
            due=$(( $(date +%s) + RETRY ))
        fi
    fi
    sleep "$(( INTERVAL < 60 ? INTERVAL : 60 ))"
done
