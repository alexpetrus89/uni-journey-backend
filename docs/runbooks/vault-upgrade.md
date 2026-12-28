# Vault upgrade

Vault keeps its data in its own format and may change it the first time a newer version starts. HashiCorp
does not support an older version on data written by a newer one, so there is no downgrade: the only way back
is a copy taken **before**. That is why the image is pinned to a full version (`2.2.3`, not `2.2`), `start.ps1`
refuses to change it silently, and the change goes through `docker/vault/upgrade.ps1`.

| Way back | Holds | Used for |
|---|---|---|
| copy of the data volume, Vault stopped (chosen) | the exact files, same unseal keys and tokens | going back at once (`-Rollback`) |
| Raft snapshot | the same data, portable to another Vault | if the machine is lost; opened with the same unseal keys |

The copy is made with Vault stopped: a database copied while it is being written may be inconsistent.

## Procedure

Needed: an admin or root token and the unseal keys. Vault is away for a couple of minutes.

1. Vault runs and is unsealed, still on the old version. Stop the backend (Ctrl+C in its window).
2. Check out the new version (`git pull`) and do **not** run `start.ps1` yet.
3. `.\docker\vault\upgrade.ps1` asks for the token, a confirmation and the unseal keys, and compares a
   fingerprint of the content before and after (engines, policies, AppRoles, hash of every secret).
4. `.\start.ps1`, then sign in to the application.
5. `.\docker\vault\drill.ps1`: a new snapshot opens on the new version. Add the line to `restore-drills.md`.
6. After two quiet weeks: `docker volume rm vault_raft_data_before_upgrade`.

## Way back

What was written to Vault after the upgrade is lost: do it soon, or not at all. If a `setup-*.ps1` script ran
in the meantime, a password in Vault may no longer match the service's: run that script again afterwards.

1. Stop the backend, then `.\docker\vault\upgrade.ps1 -Rollback`.
2. `git switch --detach <commit before the upgrade>`, then `docker compose -f docker/compose.yaml up -d vault`.
3. Unseal with the usual keys, then `.\start.ps1`.

## From 1.20 to 2.2: what concerned this stack

- **The image runs as `vault` (uid 100), no longer as root.** The secrets agents, the backup job and the setup
  scripts write into volumes owned by root: with the 1.20 configuration they fail with "Operation not
  permitted". They now ask for root explicitly; the server and the proxy no longer have it, nor `IPC_LOCK`,
  and run under `no-new-privileges` like every other service.
- **`generate-root` and `rekey` need a token**: see
  [Root token lost](disaster-recovery.md#root-token-lost).
- `docker cp` keeps the owner of the host's file: before restoring a snapshot, give it to `vault`.
- Not concerned: duplicate attributes in HCL, paths with `//` or `..`, templated policies, cloud seals.
- `agent-registry/` appears among the engines: it is new and part of Vault.

Sources: [important changes](https://developer.hashicorp.com/vault/docs/updates/important-changes),
[change tracker](https://developer.hashicorp.com/vault/docs/updates/change-tracker).

Tested on 2026-12-28 on a throwaway stack: 1.20.4 set up by the real scripts, upgraded, every reader of Vault
checked on 2.2.3 (agents, proxy with client certificate, backup job, database users), rolled back to 1.20.4,
upgraded again.
