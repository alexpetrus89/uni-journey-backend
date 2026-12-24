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
RETENTION="${BACKUP_RETENTION_DAYS:-14}"

backup() {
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

while true; do
    backup || echo "backup: FAILED" >&2
    sleep "$INTERVAL"
done
