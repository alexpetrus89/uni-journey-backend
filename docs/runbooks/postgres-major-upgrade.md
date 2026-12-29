# PostgreSQL major upgrade (16 -> 18)

A major version changes the on-disk format of the system catalogs: PostgreSQL 18 cannot open a
16 data directory, nor replay its WAL. A minor update (18.7 -> 18.8) is different: same format,
only the image tag changes and the container is recreated.

Method: **dump and restore onto a new volume**, by `docker/postgres/upgrade-major.ps1`.

| | Dump/restore (chosen) | pg_upgrade | Logical replication |
|---|---|---|---|
| Downtime | minutes (database of ~40 MB) | seconds with `--link` | close to zero |
| Needs | the new image only | old **and** new binaries in one container (no official image) | publication/subscription, sequences synced by hand |
| Result | new cluster, no bloat, data checksums on (18 default) | old cluster converted, checksums as before | new cluster |
| Way back | old volume untouched | with `--link` the old cluster is unusable once the new one starts | old cluster untouched |

## What the script does

Run it from the repository root, on the branch of the new version, while the **old** server is
still running and the backend is stopped:

```powershell
.\docker\postgres\upgrade-major.ps1
```

1. **Checks.**
   - The old server is running.
   - The new image exists: `docker compose -f docker/compose.yaml build postgres`.
   - `postgres_postgres18_data` does not exist yet.
   - No session other than the superuser's.
2. **Dump.** It runs the new `pg_dump` against the old server through the Unix socket, inside a throwaway container. A newer `pg_dump` reads an older server, never the opposite.
   - `pg_dumpall --globals-only` is used for one line only: the SCRAM verifier of `vault_admin`. Vault rotated that password and nobody else knows it. The verifier is not the password (RFC 5802), and it works on any major. The file never leaves the throwaway volume `pg_upgrade_<stamp>`, and it is deleted once used.
   - The database settings (`ALTER DATABASE ... SET`), which `pg_dump` writes only with `--create`.
   - `pg_dump -Fc` of the database.
   - A **fingerprint**, made of:
     - exact row counts of every table;
     - roles and memberships (the Vault `v-...` users are left out);
     - role settings;
     - object owners (extension members left out);
     - extensions;
     - the Flyway history.
3. **Switch.**
   - It stops `postgres`, `pgbackrest` and `postgres-backup`.
   - It starts the new `postgres` from the current compose file.
   - On the new volume, initdb runs with data checksums on, then the scripts in `docker/postgres/init/`.
4. **Restore.**
   - The settings.
   - `ALTER ROLE vault_admin LOGIN PASSWORD '<verifier>'`.
   - `pg_restore --exit-on-error`.
   - `vacuumdb --analyze-in-stages`, because a dump carries no planner statistics.
5. **Fingerprint again.** Any differing line stops the script, and the way back is still open.
6. **`pgbackrest stanza-upgrade`.** It is done only now: from here the stanza describes the new major and system identifier, and the new server's WAL, waiting in `pg_wal`, is archived.
7. **A full backup** on repo1, and on repo2 when the off-site copy is configured. Then `pgbackrest check`, and the sidecars start again.

A Compose warning that `postgres_postgres_data` "does not match the compose file" is expected: it
is the old volume, kept on purpose.

## After the script

1. Revoke the database leases of the old server. Those users do not exist on the new one, and the backend asks for new ones:

   ```powershell
   $env:VAULT_TOKEN = Read-Host -AsSecureString 'Vault token' | ConvertFrom-SecureString -AsPlainText
   docker exec -e VAULT_TOKEN unijourney-vault vault lease revoke -prefix database/creds/uni-journey-backend
   Remove-Item Env:VAULT_TOKEN
   ```

   If a revocation fails because a `v-...` user is missing, check the revocation statements of the role (`vault read database/roles/uni-journey-backend`): they should drop the user only if it exists.

2. Start the backend. Flyway validates the history (nothing to migrate). Sign in and look at a few pages.
3. Run a restore drill on the new major: `.\docker\postgres\pgbackrest\drill.ps1`. Add the line it prints to `restore-drills.md`.
4. Make a new offline copy (`docker\backup\offline-copy.ps1`): the previous one holds the 16 backups.
5. After two quiet weeks, remove the old volume and the dump: `docker volume rm postgres_postgres_data pg_upgrade_<stamp>`.

## Way back

- **Before the backend writes to the new server:**
  1. `docker compose -f docker/compose.yaml stop pgbackrest postgres-backup postgres`
  2. Check out a commit before the upgrade.
  3. Run `.\start.ps1 -InfraOnly`. The old volume was never written.
  4. If the script got past `stanza-upgrade`, run it once more, so that the stanza describes the old cluster again: `docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh stanza-upgrade`. Without it, archive-push refuses the old server's WAL ("backup and archive info files exist but do not match the database"). This was tested: the 16 full backup comes back as current.
  5. Before trying again, remove the new volume: `docker volume rm postgres_postgres18_data`.
- **After the backend has written to the new server:** dump from 18 and restore into a fresh 16. A dump of a newer server is not guaranteed to load into an older one. For a schema like ours it usually does: check it with the fingerprint queries of the script.

## pgBackRest across the upgrade

- The 16 backups stay in the repository as `db (prior)` and expire with `repo1-retention-full=2`, that is after two new fulls (about two weeks).
- Until then they can be restored with the old image:

  ```powershell
  .\docker\postgres\pgbackrest\drill.ps1 -Image unijourney/postgres:16-pgbackrest -Set <label of a 16 backup>
  ```

  This works because `pg1-path` is just a directory. The `16-pgbackrest` image is the one built before the upgrade: keep it until the 16 backups are gone.

## Tested (cloud, 2026-12-26)

- **Setup.**
  - Throwaway stand-in images: Ubuntu packages of 16.16 and 18.7 with pgBackRest 2.50 / 2.58, plus the official entrypoint.
  - The real `docker/postgres/compose.yaml`, with Vault replaced by a one-shot that writes throwaway credentials.
  - Data: Flyway schema + dev seed, applied by a `v-...` user created by `vault_admin`, as in the stack.
- **Results.**
  - Refusal with a connected session.
  - Fingerprint identical: 93 lines, 30 tables.
  - `data_checksums = on`.
  - `work_mem` database setting carried.
  - `vault_admin` logs in with its old password and creates a new dynamic user.
  - Flyway validates (0 migrations).
  - Full backup and check pass.
  - `drill.ps1` restores both the 18 full and the 16 full (`-Image ...16`).
  - `pitr-test.sh` passes on 18.
  - The way back, including the second `stanza-upgrade`.
  - Testcontainers tests on the official `postgres:18.7-alpine`: 22/22.
