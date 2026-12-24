# Backup and restore

## Objectives

How much data may be lost (RPO, set by how often backups run) and how long a restore may take
(RTO, known only by measuring it in a drill), per kind of data. Development targets, agreed
for the local stack; a real university would ask for seconds of RPO (synchronous replica).

| Data | RPO | RTO | How |
|---|---|---|---|
| Postgres (accounts, careers, booklets, appeals, audit, outbox) | 5 min (`archive_timeout=300`) | 30 min | pgBackRest base backups + WAL archive (point in time), plus a daily `pg_dump` as an independent second copy |
| Vault (secrets, AppRoles, DB engine) | 24 h, plus a manual snapshot after every change | 15 min | Raft snapshot (below), drilled with `docker/vault/drill.ps1` |
| Unseal keys, CA key and passphrase, backup passphrases | not backed up: kept | - | password manager + an offline copy, never only in Vault |
| Redis, Kafka, RabbitMQ, Loki/Prometheus/Tempo | none (state is rebuilt or replayed from Postgres) | 0 | replication is not backup; dashboards and alerts are code |

Order after losing everything: **Vault first, then Postgres.** Postgres' bootstrap credentials and
the backend's database users come from Vault; Postgres restored first cannot be reached by anyone.

The "no successful backup" alerts (`uj-backup-postgres-stale`, `uj-backup-pgbackrest-stale`,
`uj-backup-vault-stale`, runbook `alerts.md#backup-stale`) watch every job, and
`uj-wal-archive-failing` the WAL archive: a backup nobody checks is a backup that silently stopped.

## What is backed up

| Data | How | Where | Kept |
|---|---|---|---|
| Postgres cluster, physical (every database, roles included) | `pgbackrest` container: full every 7 days, differential every 24 h, decided by an hourly check; every WAL segment archived by Postgres itself | Docker volume `postgres_pgbackrest_repo` (stanza `uni_journey`) | 2 full backups and everything that depends on them (7-14 days of PITR) |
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

## Point-in-time recovery (pgBackRest)

Two independent copies on purpose: a **physical** one (pgBackRest: the data files plus the WAL,
the log of every change) that brings the whole cluster back to any second, and a **logical** one
(`pg_dump`) that survives a corrupted physical chain and restores table by table.

```powershell
docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh info     # backups, WAL range
docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh check    # WAL reaches the repository
docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh --type=full backup
```

Settings (`docker/postgres/compose.yaml`): `PGBACKREST_FULL_EVERY_DAYS` (7),
`PGBACKREST_DIFF_EVERY_HOURS` (24), `PGBACKREST_CHECK_SECONDS` (3600); repository options in
`docker/postgres/pgbackrest/pgbackrest.conf`. The sidecar creates the stanza and checks the archive
at every start. Health: **unhealthy** when the hourly check has not found the repository up to date
for three hours. Logs: `docker logs unijourney-pgbackrest` (`pgbackrest: done`, `pgbackrest: FAILED`).

Back to a moment, e.g. one minute before a wrong `DELETE` (time with its offset, `+01` in winter):

1. Stop the backend, then `docker compose -f docker/compose.yaml stop pgbackrest postgres`.
2. Restore (`--delta` rewrites only the files that differ; the WAL is replayed up to the target):

   ```powershell
   docker run --rm -u postgres `
     -v postgres_postgres_data:/var/lib/postgresql/data `
     -v postgres_pgbackrest_repo:/var/lib/pgbackrest `
     -v postgres_pgbackrest_spool:/var/spool/pgbackrest `
     -v "${PWD}/docker/postgres/pgbackrest/pgbackrest.conf:/etc/pgbackrest/pgbackrest.conf:ro" `
     unijourney/postgres:16-pgbackrest `
     pgbackrest --stanza=uni_journey --delta --type=time "--target=2026-12-24 10:40:00+01" --target-action=promote restore
   ```

3. `docker compose -f docker/compose.yaml start postgres pgbackrest`. Postgres replays the WAL,
   stops at the target (`recovery stopping before commit ...` in its log) and opens a new
   **timeline** (2, 3, ...): the changes after the target stay in the archive on the old one.
4. Take a new full backup right away (command above): the next restores start from the new timeline.
5. Start the backend.

Without `--type=time` the restore goes to the end of the archive (the latest state: a lost
volume, not a wrong statement). Tried in the cloud on 2026-12-24: 1000 deleted rows came back,
timeline 2, restore + replay in seconds on a small database.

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

### Drill (do it monthly, and after changing the unseal keys)

```powershell
.\docker\vault\drill.ps1                       # newest snapshot in .\backups\vault
.\docker\vault\drill.ps1 -Snapshot .\backups\vault\vault-20261215T020000Z.snap
```

The snapshot is restored into a throwaway Vault (own volume, no network, no TLS), which then asks
for **your** unseal keys: `Sealed: false` proves that this snapshot opens with the keys you keep,
the only proof that Vault comes back after a disaster. The time printed at the end is Vault's
measured RTO. The real Vault is not touched; the throwaway one is removed at the end.

The audit log (`setup-vault-operations.ps1`) goes to the Vault container's output, hence to Loki:
`{container="unijourney-vault"}` in Grafana Explore shows who read what (secrets appear as HMACs).

### Auto-unseal (production)

Locally Vault is unsealed by hand after every restart. In production use auto-unseal, so a
restarted Vault opens by itself: the root key is protected by a KMS (AWS KMS, Azure Key Vault,
GCP KMS) or by the Transit engine of another Vault, configured with a `seal` stanza in the
server config. Migrating an existing Vault: add the stanza, restart, run
`vault operator unseal -migrate` with the current keys.
