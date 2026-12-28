# Backup and restore

## Objectives

How much data may be lost (RPO, set by how often backups run) and how long a restore may take
(RTO, known only by measuring it in a drill), per kind of data. Development targets, agreed
for the local stack; a real university would ask for seconds of RPO (synchronous replica).

| Data | RPO | RTO | How |
|---|---|---|---|
| Postgres (accounts, careers, booklets, appeals, audit, outbox) | 5 min (`archive_timeout=300`) | 30 min | pgBackRest base backups + WAL archive (point in time), plus a daily `pg_dump` as an independent second copy |
| Vault (secrets, AppRoles, DB engine) | 24 h, plus a manual snapshot after every change | 15 min | Raft snapshot (below), drilled with `docker/vault/drill.ps1` |
| Off-site copy (Garage, simulated other site) | same as above, plus up to 6 h for the dumps and snapshots | 30 min from repo2 | pgBackRest repo2 (AES-256) + rclone crypt; see "Off-site copy" |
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

## Off-site copy (Garage, encrypted)

The 3-2-1 rule: three copies, on two kinds of storage, one of them elsewhere. Here "elsewhere" is
**simulated**: Garage, an S3 object store, runs on the same laptop with its own volume
(`backup_garage_data`), or on a USB disk with `GARAGE_DATA=E:/unijourney-offsite` in `.env`.
In production the bucket lives with a provider in another region (or Garage on three nodes in
three places). Everything that goes there is encrypted **before** it leaves, with keys that are not
stored next to it:

| What | Tool | Bucket | Encryption | Kept |
|---|---|---|---|---|
| Physical backups + WAL (PITR) | pgBackRest `repo2` (`conf.d/repo2.conf`, rendered from Vault) | `unijourney-pgbackrest` | AES-256-CBC, passphrase `pgbackrest_cipher_pass` | 4 full backups (weekly, `PGBACKREST_REPO2_FULL_EVERY_DAYS`) with their WAL |
| `pg_dump` files, Vault snapshots | `offsite-copy` (rclone `crypt`), every 6 h | `unijourney-files` | XSalsa20-Poly1305, names too, `rclone_crypt_password` + salt | 30 days (`OFFSITE_RETENTION_DAYS`) |

One S3 key per bucket: whoever steals one cannot touch the other. The traffic goes through `s3-tls`
(nginx, TLS 1.3, certificate `s3` for `s3.unijourney.internal`), because Garage speaks plain HTTP
and pgBackRest refuses an S3 endpoint without HTTPS.

**Setup** (once; afterwards `start.ps1` starts the `offsite` profile by itself):

```powershell
.\docker\tls\new-dev-certs.ps1          # certificate s3 (asks for the CA passphrase)
.\start.ps1 -InfraOnly                    # Vault unsealed, Postgres and pgbackrest running
.\docker\backup\setup-offsite.ps1         # asks for a Vault admin token
```

It generates the secrets in Vault (`secret/uni-journey/offsite`), creates layout, buckets and
keys in Garage, the stanza and a first full backup on repo2, and starts `offsite-copy`. **Copy
`pgbackrest_cipher_pass`, `rclone_crypt_password` and `rclone_crypt_salt` into your password
manager too**: Vault itself may be what you lost, and without them the off-site copies are noise.

Check:

```powershell
docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh info   # repo2: aes-256-cbc
docker logs unijourney-offsite-copy                                       # offsite: done
```

**Restore from repo2** (repo1 lost with its disk): the PITR commands of the previous section with
`--repo=2`, plus the volume that holds `repo2.conf` and the CA:

```powershell
docker run --rm -u postgres --network unijourney_default `
  -v postgres_postgres18_data:/var/lib/postgresql `
  -v postgres_pgbackrest_repo:/var/lib/pgbackrest `
  -v postgres_pgbackrest_spool:/var/spool/pgbackrest `
  -v "${PWD}/docker/postgres/pgbackrest/pgbackrest.conf:/etc/pgbackrest/pgbackrest.conf:ro" `
  -v backup_pgbackrest_offsite:/etc/pgbackrest/conf.d:ro `
  -v "${PWD}/docker/tls/ca.crt:/etc/pgbackrest/tls/ca.crt:ro" `
  unijourney/postgres:18-pgbackrest `
  pgbackrest --stanza=uni_journey --repo=2 --delta --type=time "--target=2026-12-24 10:40:00+01" --target-action=promote restore
```

Then start `postgres` **and** `pgbackrest`: archive-push writes every WAL segment to both
repositories and fails while one of them is missing, so the sidecar's `stanza-create` (at its start)
must rebuild an empty repo1 before WAL can flow again. Garage and s3-tls must be up (profile
`offsite`). Tried in the cloud on 2026-12-25: repo1 volume deleted, a dropped table came back from
repo2 alone (timeline 3), archiving resumed on both repositories once the sidecar started.

The dumps and snapshots come back with rclone through the same `crypt` remote (configuration in
`docker/backup/offsite-copy.sh`), e.g. inside the container:
`rclone copy crypt:postgres/<file> /tmp/` after loading its environment as the script does.

## Offline copy

The off-site copy above is online: ransomware or a mistake made with the right credentials can
reach it. Once a month, put a copy on a disk that is unplugged afterwards (the "1 offline" of
3-2-1-1-0):

```powershell
.\docker\backup\offline-copy.ps1 -Destination E:\
```

It writes to `E:\unijourney-offline\<date>\`:

- the newest dump, the newest Vault snapshot, the whole pgBackRest repo1 and the `.unijourney`
  folder (dev CA and break-glass), each encrypted with age;
- a manifest with the SHA-256 of every file, read back from the disk.

It keeps the last 3 copies. Then eject the disk.

One-time setup, the age key pair:

```powershell
winget install FiloSottile.age                                     # then open a new terminal
$dir = Join-Path (Split-Path $env:UNIJOURNEY_PKI -Parent) 'backup'
New-Item -ItemType Directory -Force $dir | Out-Null
age-keygen -o "$dir\age.key"                                       # prints the public key
age-keygen -y "$dir\age.key" > docker\backup\age-recipients.txt   # public: commit it
```

age 1.3 and later generate a post-quantum hybrid key (`age1pq1...`, ML-KEM-768 + X25519, about
1950 characters): files encrypted today stay confidential even against a future quantum computer
("harvest now, decrypt later"). Decrypting them needs age 1.3 or later too.

Copy the content of `age.key` (the private key, `AGE-SECRET-KEY-...`) into the password manager.
The script never copies it to the disk: whoever finds the disk without it finds only noise.
Decrypting is described in [disaster-recovery.md](disaster-recovery.md#from-the-offline-copy).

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
     -v postgres_postgres18_data:/var/lib/postgresql `
     -v postgres_pgbackrest_repo:/var/lib/pgbackrest `
     -v postgres_pgbackrest_spool:/var/spool/pgbackrest `
     -v "${PWD}/docker/postgres/pgbackrest/pgbackrest.conf:/etc/pgbackrest/pgbackrest.conf:ro" `
     unijourney/postgres:18-pgbackrest `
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

### Drill (monthly; quarterly with `-Repo 2`)

Rehearse the restore above without touching the live database, and measure how long it takes:

```powershell
.\docker\postgres\pgbackrest\drill.ps1                 # newest backup + every WAL, repo1
.\docker\postgres\pgbackrest\drill.ps1 -Repo 2         # from the encrypted copy on Garage
.\docker\postgres\pgbackrest\drill.ps1 -Target "2026-12-25 21:00:00+01"
```

The script restores into a new volume and starts a throwaway Postgres on it, then removes both:

- `archive_mode=off`: the copy never pushes WAL into the real repository. A second server
  archiving there would start a timeline that competes with the live one.
- Only a socket, no network listener: the backend cannot reach the copy.
- repo1 is mounted read-only. With `-Repo 2` only the off-site repository is mounted, as if the
  laptop's volume were lost.

It prints what recovery replayed, the key tables (as `restore.ps1`), the time, and the line for the
[drill register](restore-drills.md).

Full PITR rehearsal, at least once by hand:

1. Insert a sentinel row: `create table drill_probe(t timestamptz default now()); insert into drill_probe default values;`.
2. Note the time.
3. Drop the table, then wait 5 minutes (`archive_timeout`).
4. Run `drill.ps1 -Target "<noted time>" -Assert "select count(*) = 1 from drill_probe"`.

The CI workflow *Backup drill* (`pitr-test.sh`) runs the same rehearsal on synthetic data at every
change to the backup files, so the procedure cannot break silently.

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
docker exec --user root unijourney-vault chown vault:vault /tmp/restore.snap   # Vault does not run as root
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

## In production

What the local stack only simulates, and what replaces it on a real deployment:

| Here (laptop) | Production |
|---|---|
| Garage, one node, same machine (or `GARAGE_DATA` on a USB disk) | managed object storage in another EU region, in a separate account |
| offline copy on a USB disk | bucket with S3 Object Lock in *compliance* mode, retention of 35 days or more |
| CA of development + nginx in front of Garage | the provider's certificate |
| alerts on log lines in Loki, e-mails to Mailpit | `postgres_exporter` (`pg_stat_archiver`) + `pgbackrest_exporter`, a real paging channel |
| Vault unsealed by hand | auto-unseal (KMS or Transit, [Auto-unseal](#auto-unseal-production)), automatic snapshots |
| pgBackRest through the shared socket, `trust` | a dedicated `pgbackrest` role with the least privileges, no `trust` |
| restore in minutes from backups | a streaming-replication standby for an RTO of minutes; the backups stay, because a replica copies mistakes too |
| drills when someone remembers | a quarterly drill with a written record; retention written in the record of processing activities (GDPR art. 30) |
