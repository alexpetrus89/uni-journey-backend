# Disaster recovery

What to do when something is lost, by scenario. The backups themselves, their schedule and the
single restore commands are in [backup-and-restore.md](backup-and-restore.md); the drills that prove
them in [restore-drills.md](restore-drills.md). This page is the order in which to use them.

Objectives (RPO/RTO): [backup-and-restore.md](backup-and-restore.md#objectives). Every recovery ends
with the [post-recovery checklist](#post-recovery-checklist) and a line in the register.

## Before anything: the break-glass items

The backups are useless without a few secrets that cannot live only in Vault (Vault may be what was
lost). They live in the password manager, and a copy in the encrypted offline copy:

| Item | Needed for |
|---|---|
| Vault unseal keys (and how many are needed) | opening any Vault, including a restored snapshot |
| Vault root token, or the way to make one ([Root token lost](#root-token-lost), needs the unseal keys) | restoring a snapshot, running the `setup-*.ps1` scripts |
| `pgbackrest_cipher_pass` | reading repo2 (Garage) |
| `rclone_crypt_password`, `rclone_crypt_salt` | reading the dumps and snapshots on Garage |
| age private key | reading the offline copy |
| passphrase of the dev CA key | issuing certificates again |

If one of them is missing, fix that first: it is the only thing no script can rebuild.

## Choose the scenario

| What happened | How you notice | Start from | Expected data loss |
|---|---|---|---|
| [Human error](#human-error) (`UPDATE` without `WHERE`, dropped table, wrong admin action) | a user, the audit trail | PITR from repo1 to just before the mistake | none before the mistake; what came after must be redone |
| [Postgres volume corrupted or deleted](#postgres-volume-lost) | Postgres does not start, checksum or I/O errors in its log | newest backup on repo1 + every WAL | at most 5 minutes (`archive_timeout`) |
| [Vault volume lost](#vault-volume-lost) | Vault starts uninitialised, the backend cannot read its secrets | newest snapshot + unseal keys | the secrets changed since the snapshot (24 h at most) |
| [The laptop died or was stolen](#everything-lost) | - | repo2 + Garage + break-glass | at most 5 minutes if Garage survived (it is on another disk only with `GARAGE_DATA`); otherwise the offline copy |
| [Ransomware or a compromised account](#ransomware) | encrypted files, unknown changes, alerts | the offline copy, on a clean machine | up to a month (the last offline copy) |

## Human error

1. Stop the damage: stop the backend (or take the affected function offline).
2. Find the moment: `audit.audit_event` (Grafana Explore on the backend logs, or the audit page)
   gives the time of the wrong command. Take a minute earlier, with its offset (`+01` in winter).
3. **Rehearse first** on a throwaway copy, with the live database untouched:
   `.\docker\postgres\pgbackrest\drill.ps1 -Target "<time>" -Assert "<a query that proves the data is back>"`.
4. Decide:
   - Little data affected: copy it back out of the drill instead of restoring everything.
     `drill.ps1 -Target "<time>" -KeepRunning` leaves the restored copy running and prints how to
     reach it. `pg_dump -t` the tables you need from its container, load them into the live database,
     then remove the copy with the commands it printed. The rest of the day's work is kept.
   - Much data affected: point-in-time restore of the live database
     ([backup-and-restore.md](backup-and-restore.md#point-in-time-recovery-pgbackrest)). Everything
     after the target is lost and must be redone.
5. [Post-recovery checklist](#post-recovery-checklist).

## Postgres volume lost

1. Stop the backend, `postgres` and `pgbackrest`.
2. Is repo1 still there? `docker volume inspect postgres_pgbackrest_repo`.
   - Yes: restore without `--type=time` (latest state), as in the PITR section of
     [backup-and-restore.md](backup-and-restore.md#point-in-time-recovery-pgbackrest). If the data
     volume was deleted, Compose creates an empty one at the next `up`: restore into it.
   - No (same disk gone): use repo2, [Restore from repo2](backup-and-restore.md#off-site-copy-garage-encrypted).
3. Start `postgres`, then `pgbackrest` (it rebuilds the stanza of an empty repo1).
4. [Post-recovery checklist](#post-recovery-checklist).

## Vault volume lost

Postgres keeps its data; only the secrets are gone, so the backend cannot start.

1. `start.ps1 -InfraOnly` brings up an empty Vault. Initialise and unseal it with throwaway keys
   (`vault operator init -key-shares=1 -key-threshold=1`, then `vault operator unseal`): you need its
   root token only to run the restore, which then replaces everything, keys included.
2. Restore the newest snapshot with `-force` ([backup-and-restore.md](backup-and-restore.md#vault)):
   from `backups\vault`, else from Garage (`offsite-copy`), else from the offline copy.
3. Unseal with the keys **of the Vault that took the snapshot** (password manager).
4. AppRole volumes lost too (`*_approle`)? Run the setup scripts again (idempotent):
   `docker/vault/setup-postgres-bootstrap.ps1`, `setup-database-engine.ps1`, `setup-redis.ps1`,
   `setup-rabbitmq.ps1`, `setup-vault-operations.ps1`, `docker/backup/setup-offsite.ps1`.
5. `docker restart unijourney-vault-proxy`, then start the backend.

## Root token lost

Since Vault 2.0 the unseal keys alone no longer make a root token: `generate-root` (and `rekey`) also want
a valid token, so that who merely reaches Vault cannot start or cancel the procedure. Without any token,
allow it for a few minutes; whoever can change this file already controls the server:

1. Add `enable_unauthenticated_access = ["generate-root"]` to `docker/vault/config/vault.hcl`,
   `docker restart unijourney-vault`, unseal.
2. `docker exec unijourney-vault vault operator generate-root -init` prints a nonce and a one-time password.
3. `docker exec -it unijourney-vault vault operator generate-root`, once per unseal key (hidden input), until
   it prints the encoded token; then `... generate-root -decode=<encoded token> -otp=<one-time password>`.
4. Remove the line, restart, unseal. Store the new token in the password manager.

## Everything lost

The laptop is gone; a new machine, the password manager and either Garage's disk or the offline
copy remain. Time the whole procedure: it is your real worst-case RTO.

1. Install Git, Docker Desktop, PowerShell 7, OpenSSL, age; clone the repository.
2. The dev CA: restore `.unijourney` from the offline copy (see below), or create a new CA and
   trust it ([docker/tls/README.md](../../docker/tls/README.md)). Then `docker\tls\new-dev-certs.ps1`.
3. `start.ps1 -InfraOnly`: Vault comes up empty, Postgres empty.
4. Vault: [Vault volume lost](#vault-volume-lost), steps 1 to 4, with the snapshot from Garage or the
   offline copy.
5. Postgres: with Garage on a surviving disk, set `GARAGE_DATA` to it, start the `offsite` profile and
   [restore from repo2](backup-and-restore.md#off-site-copy-garage-encrypted); otherwise from the
   offline copy (`pgbackrest-repo1.tar` into the volume `postgres_pgbackrest_repo`, then the repo1
   restore).
6. [Post-recovery checklist](#post-recovery-checklist), then start the backend and sign in.

## Ransomware

Assume that everything reachable from the laptop with its credentials is compromised: the live
data, repo1, Garage, and Vault's secrets.

1. Disconnect the machine from the network. Do not plug the offline disk into it.
2. Rebuild on a clean machine (a reinstalled one, never the infected system) as in
   [Everything lost](#everything-lost), from the offline copy only.
3. Rotate every secret the attacker may have read: Vault root token and unseal keys
   (`vault operator rekey`, with a root token), the database, Redis, RabbitMQ, Garage and OAuth credentials, the age key
   and the backup passphrases (new ones for every repository from now on, then a new full backup).
4. Personal data involved: notify the supervisory authority within 72 hours if the incident is a
   breach under GDPR art. 33. A backup encrypted with an uncompromised key is usually not.

## From the offline copy

The disk holds `unijourney-offline\<date>\`, made by `docker\backup\offline-copy.ps1`:

```powershell
$copy = 'E:\unijourney-offline\2026-12-26_2100'
Get-Content "$copy\manifest.txt"                                    # what is there, SHA-256 of each file
Get-FileHash "$copy\*.age" -Algorithm SHA256                         # compare with the manifest
age -d -i <path-to-age.key> -o uni_journey.dump "$copy\uni_journey-<timestamp>.dump.age"
age -d -i <path-to-age.key> -o vault.snap        "$copy\vault-<timestamp>.snap.age"
age -d -i <path-to-age.key> -o secrets.tar       "$copy\unijourney-secrets.tar.age"
tar -xf secrets.tar -C $HOME                                         # .unijourney (CA, break-glass)
```

- the dump: copy it to `backups\postgres` and use `docker\postgres\restore.ps1`;
- the snapshot: the Vault restore above;
- `pgbackrest-repo1.tar`, the physical backups plus the WAL, to load into an empty repo1 volume:

  ```powershell
  docker run --rm -v postgres_pgbackrest_repo:/repo -v "${PWD}:/in:ro" alpine:3.25 tar -xf /in/pgbackrest-repo1.tar -C /repo
  ```

The age private key is never on that disk: it comes from the password manager.

## Post-recovery checklist

For every restore of Postgres, partial ones included.

1. **Sessions and cache.** They may describe data that no longer exists. Delete every
   `unijourney:*` key in Redis with the backend's ACL user, which may only touch those keys. Run it
   against the primary (`docs/runbooks/redis-sentinel.md`), inside its container, with the user's
   password from Vault (`secret/uni-journey/redis`) in `REDISCLI_AUTH`. Use `SCAN`, never `KEYS`:
   `redis-cli --tls --cacert /tls/ca.crt --user <user> --scan --pattern 'unijourney:*' | xargs -r redis-cli --tls --cacert /tls/ca.crt --user <user> unlink`.
   Everyone signs in again.
2. **Database credentials.** `vault lease revoke -prefix database/creds/uni-journey-backend` (admin
   token), then start the backend: it gets new ones.
3. **Outbox.** Look at `events.outbox_message`:
   - `PENDING` and `FAILED` events are sent again by themselves;
   - events created after the restore point had already been delivered (e-mails, notifications)
     and cannot be called back: list who received a notice about data that is now gone.
4. **Erasures (GDPR art. 17).** Erasures made after the restore point are not in the restored data.
   Save the audit records after that point **before** restoring, if the old database still answers:
   `select * from audit.audit_event where occurred_at > '<restore point>' and outcome = 'SUCCESS'
   and (action like 'DELETE_%' or action like 'REMOVE_%')`. Apply them again. If the old database is
   gone, use the backend logs in Loki for the same window.
5. **New baseline.** Take a new full backup now (`pgbackrest.sh --type=full backup`), then run
   `pgbackrest.sh check`. The restore opened a new timeline: the next restores must start from it.
6. **Register.** Add a line to [restore-drills.md](restore-drills.md) (incident, not drill).

## Game day (once a year, and after a big change to the stack)

Rehearse [Everything lost](#everything-lost) for real, slowly:

- a fresh clone in a new folder, another Compose project name and other volume names (or another
  computer);
- only this page, the password manager and the offline disk;
- the time it takes.

Each time you have to remember something that is not written here, the runbook has a gap: fix it
in the same week. The time measured is the RTO of the worst case. Record the date, the duration
and the gaps found in the register.
