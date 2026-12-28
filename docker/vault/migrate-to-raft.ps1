<#
.SYNOPSIS
    Moves Vault from the old "file" storage to Integrated Storage (Raft). Run once.

.DESCRIPTION
    Until December 2026 Vault kept its data with the "file" storage in the vault_vault_data volume.
    docker/vault/config/vault.hcl now uses Raft in the vault_raft_data volume: snapshots for the
    backups, the storage HashiCorp recommends. start.ps1 sends you here when it finds the new volume
    empty and the old one still present.

    What it does:
      1. stops vault-proxy and vault (the backend loses Vault until the end: stop it first);
      2. runs `vault operator migrate` (config/migrate-file-to-raft.hcl) in a one-off container
         that mounts the old volume as the source and the new one as the destination;
      3. starts Vault again: it is SEALED, unseal it with the SAME keys as before.

    The old volume is only read by the copy, so you can go back by restoring the previous vault.hcl. Once everything works, remove the old volume yourself:
        docker volume rm vault_vault_data

.EXAMPLE
    .\docker\vault\migrate-to-raft.ps1
#>

$ErrorActionPreference = "Stop"
$composeFile = Join-Path $PSScriptRoot "..\compose.yaml"
$legacyVolume = "vault_vault_data"
$raftVolume = "vault_raft_data"

function Assert-LastExitCode([string]$Step) {
    if ($LASTEXITCODE -ne 0) {
        throw "$Step failed (exit code $LASTEXITCODE)."
    }
}

docker volume inspect $legacyVolume *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Nothing to migrate: there is no $legacyVolume volume."
    exit 0
}

# The Raft storage must not hold an initialized Vault yet: either the migration was done already, or
# someone initialized a new, empty Vault there. (A Raft node that was only started, as start.ps1 does,
# is not initialized and is fine: the migration writes over it.)
docker compose -f $composeFile up -d vault *> $null
Assert-LastExitCode "start vault"
$status = $null
for ($i = 0; $i -lt 15 -and -not $status; $i++) {
    Start-Sleep -Seconds 2
    $json = docker exec unijourney-vault vault status -format=json 2>$null
    if ($json) { $status = ($json -join "`n") | ConvertFrom-Json }
}
if (-not $status) {
    throw "Vault does not answer (docker logs unijourney-vault)."
}
if ($status.initialized) {
    Write-Host "🛑 The Raft storage ($raftVolume) already holds an initialized Vault: nothing to migrate."
    Write-Host "   If that Vault is an empty one created by mistake and you want the old data back:"
    Write-Host "   docker compose -f docker\compose.yaml stop vault-proxy vault; docker volume rm $raftVolume; then run this again"
    exit 1
}

Write-Host "This stops Vault and the Vault Proxy, copies $legacyVolume into $raftVolume, then starts Vault"
Write-Host "again SEALED. Stop the backend first. Type MIGRATE to continue."
if ((Read-Host "Confirm") -ne "MIGRATE") { Write-Host "Cancelled."; exit 1 }

docker compose -f $composeFile stop vault-proxy vault
Assert-LastExitCode "stop vault-proxy, vault"

# Both volumes are handed to the image's `vault` user, then the copy runs as that user.
docker compose -f $composeFile run --rm --no-deps --user root `
    -v "${legacyVolume}:/vault/legacy-file" `
    --entrypoint sh vault -c `
    "chown -R vault:vault /vault/file /vault/legacy-file && exec su-exec vault vault operator migrate -config=/vault/config/migrate-file-to-raft.hcl"
Assert-LastExitCode "vault operator migrate"

docker compose -f $composeFile up -d vault
Assert-LastExitCode "start vault"

Write-Host ""
Write-Host "✅ Migrated. Vault is SEALED: unseal it with the same keys as before (as many times as the"
Write-Host "   threshold asks), then run .\start.ps1 again:"
Write-Host ""
Write-Host "   docker exec -it unijourney-vault vault operator unseal"
Write-Host ""
Write-Host "   Check: docker exec -e VAULT_TOKEN unijourney-vault vault operator raft list-peers"
Write-Host "   When everything works: docker volume rm $legacyVolume"
