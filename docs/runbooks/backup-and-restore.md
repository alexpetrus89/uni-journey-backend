# Backup and restore

## What is backed up

| Data | How | Where | Kept |
|---|---|---|---|
| Postgres `uni_journey` (all schemas: accounts, exams, audit, outbox, ...) | `postgres-backup` container, `pg_dump -Fc` every 24 h (first one at start) | `./backups/postgres/uni_journey-<UTC timestamp>.dump` | 14 days |
| Vault data (secrets, AppRoles, DB engine config) | `vault-backup` container, Raft snapshot every 24 h (first one at start) | `./backups/vault/vault-<UTC timestamp>.snap` | 14 days |

Redis (sessions, login counters, cache) and Kafka (already-delivered events) are not backed up:
losing them signs users out and replays nothing that the outbox doesn't already hold.

Settings (environment, `docker/postgres/compose.yaml` and `docker/vault/compose.yaml`):
`BACKUP_INTERVAL_SECONDS` (86400), `BACKUP_RETENTION_DAYS` (14).

Health: the container turns **unhealthy** when the newest dump is older than two intervals.
Logs: `docker logs unijourney-postgres-backup`.

## Keep a copy elsewhere

Dumps on the same disk as the database protect against mistakes, not against losing the
machine. Copy `./backups/postgres` regularly to another place (NAS, cloud storage). The dumps
hold personal data (names, tax codes, grades): encrypt them on the way, e.g.

```powershell
age -r <your-public-key> -o uni_journey.dump.age backups\postgres\uni_journey-<timestamp>.dump
```

## Test a restore (do it monthly)

```powershell
.\docker\postgres\restore.ps1                 # newest dump
.\docker\postgres\restore.ps1 -File uni_journey-20261207T020000Z.dump
```

The dump is restored into a scratch database (`uni_journey_restore_check`), a few tables are
counted, the scratch database is dropped. Nothing live is touched.

## Restore for real

1. Stop the backend (Ctrl+C on `start.ps1`, or `docker compose ... stop backend`).
2. Take a fresh dump of the current state first, in case you need to go back:
   `docker restart unijourney-postgres-backup` (it dumps at start).
3. `.\docker\postgres\restore.ps1 -File <dump> -IntoLiveDatabase` and type `RESTORE`.
4. Start the backend: Flyway validates the schema; Hibernate validates the mapping.

Point-in-time recovery (to the minute, not to the last dump) needs WAL archiving
(`archive_mode=on` + pgBackRest or WAL-G): the next step when the data becomes critical.

## Vault

Vault uses Integrated Storage (Raft, volume `vault_raft_data`). The `vault-backup` container logs
in with the `vault-backup` AppRole (it may only take snapshots, `setup-vault-operations.ps1`) and
saves a snapshot every night, checked with `vault operator raft snapshot inspect`.

A snapshot is encrypted by Vault's barrier: it opens only with the unseal keys, and the keys
alone open nothing. Keep them apart: the snapshots with the other backups, the keys in the
password manager. Without Vault the backend can neither read its secrets nor get database
credentials.

Restore (replaces every secret, policy and AppRole with the snapshot's; needs a root/admin token):

```powershell
docker cp .\backups\vault\vault-20261215T020000Z.snap unijourney-vault:/tmp/restore.snap
$env:VAULT_TOKEN = '<root token>'
docker exec -e VAULT_TOKEN unijourney-vault vault operator raft snapshot restore -force /tmp/restore.snap
docker exec unijourney-vault rm /tmp/restore.snap
docker restart unijourney-vault-proxy   # its token may not exist in the restored data
```

`-force` is needed when the snapshot comes from another Vault (a new volume, another machine); the
keys to unseal are then the ones of the Vault that took the snapshot.

The audit log (`setup-vault-operations.ps1`) goes to the Vault container's output, hence to Loki:
`{container="unijourney-vault"}` in Grafana Explore shows who read what (secrets appear as HMACs).

### Auto-unseal (production)

Locally Vault is unsealed by hand after every restart. In production use auto-unseal, so a
restarted Vault opens by itself: the root key is protected by a KMS (AWS KMS, Azure Key Vault,
GCP KMS) or by the Transit engine of another Vault, configured with a `seal` stanza in the
server config. Migrating an existing Vault: add the stanza, restart, run
`vault operator unseal -migrate` with the current keys.
