#!/bin/sh
# Nightly Raft snapshots of Vault (runs in the vault-backup container).
#
#   - logs in with the vault-backup AppRole (policy: read sys/storage/raft/snapshot only), takes a
#     snapshot, checks it (snapshot inspect), revokes the token
#   - written as .partial and renamed only once complete and readable
#   - snapshots older than BACKUP_RETENTION_DAYS are removed
#
# A snapshot is encrypted by Vault's barrier: it is useless without the unseal keys, and the unseal
# keys alone are useless without a snapshot. Keep both, in different places. Restore:
# docs/runbooks/backup-and-restore.md (section "Vault"); drill: docker/vault/drill.ps1.
set -eu

export VAULT_ADDR="${VAULT_ADDR:-https://vault:8200}"
DIR=/backups
INTERVAL="${BACKUP_INTERVAL_SECONDS:-86400}"
RETRY=600
RETENTION="${BACKUP_RETENTION_DAYS:-14}"

backup() {
    # what an interrupted or failed run left behind
    rm -f "$DIR"/vault-*.snap.partial
    stamp="$(date -u +%Y%m%dT%H%M%SZ)"
    target="$DIR/vault-${stamp}.snap"
    VAULT_TOKEN="$(vault write -field=token auth/approle/login \
        role_id=@/vault/approle/role-id secret_id=@/vault/approle/secret-id)"
    export VAULT_TOKEN
    echo "backup: saving a Raft snapshot to ${target}"
    vault operator raft snapshot save "${target}.partial"
    vault operator raft snapshot inspect "${target}.partial" > /dev/null
    mv "${target}.partial" "$target"
    vault token revoke -self > /dev/null || true
    unset VAULT_TOKEN
    echo "backup: done ($(du -h "$target" | cut -f1))"
    find "$DIR" -name "vault-*.snap" -type f -mtime "+${RETENTION}" -print -delete | sed 's/^/backup: removed /'
}

mkdir -p "$DIR"
# Vault must be up and unsealed (the healthcheck of the vault service), and the AppRole present.
until vault status > /dev/null 2>&1; do sleep 10; done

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
