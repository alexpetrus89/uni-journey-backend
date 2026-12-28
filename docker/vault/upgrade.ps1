<#
.SYNOPSIS
    Moves the running Vault to the version of docker/vault/compose.yaml, with a way back.

.DESCRIPTION
    Vault changes its data the first time it runs on a newer version, and a newer version's data is not
    supported by an older one: going back means going back to a copy taken before. So this script:

      1. checks: Vault runs, is unsealed, uses Raft, and its version differs from the compose file's;
      2. takes a fingerprint: secrets engines, auth methods, audit devices, policies, AppRoles, database
         roles, and for each secret under secret/uni-journey its version and the hash of its values
         (the values stay in memory, only hashes are compared);
      3. saves a snapshot in .\backups\vault (before-upgrade-<version>-<time>.snap);
      4. stops Vault, its proxy and its backup job, and copies the data volume while nobody writes to it
         (vault_raft_data -> vault_raft_data_before_upgrade), file by file and compared;
      5. starts the new version, which is SEALED, and asks for your unseal keys (hidden input, sent on
         stdin, never on a command line);
      6. takes the fingerprint again: anything missing or different stops here;
      7. asks the new Vault for a database user and revokes it, then starts proxy and backup job.

    Stop the backend first. Way back: -Rollback puts the copy back (docs/runbooks/vault-upgrade.md).

.PARAMETER Rollback
    Puts vault_raft_data_before_upgrade back into vault_raft_data and leaves Vault stopped.

.EXAMPLE
    .\docker\vault\upgrade.ps1
#>
#Requires -Version 7
[CmdletBinding()]
param([switch] $Rollback)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$composeFile = Join-Path $root 'docker/compose.yaml'
$name = 'unijourney-vault'
$volume = 'vault_raft_data'
$copy = 'vault_raft_data_before_upgrade'

function Assert-LastExitCode([string] $Step) {
    if ($LASTEXITCODE -ne 0) { throw "$Step failed (exit code $LASTEXITCODE)." }
}

function Test-Volume([string] $Name) {
    docker volume inspect $Name *> $null
    return $LASTEXITCODE -eq 0
}

# Copies a volume into another one, emptied first, and compares every file. No network, and the
# source is mounted read-only.
function Copy-Volume([string] $From, [string] $To, [string] $Image) {
    docker run --rm --user root --network none -v "${From}:/from:ro" -v "${To}:/to" --entrypoint sh $Image -c (
        'find /to -mindepth 1 -delete && cp -a /from/. /to/ && cd /from && ' +
        'find . -type f -exec sh -c ''for f; do cmp -s "$f" "/to/$f" || { echo "differs: $f"; exit 1; }; done'' sh {} +')
    Assert-LastExitCode "copy of $From into $To"
}

function Get-Status {
    # exit code: 0 unsealed, 2 sealed, 1 not answering
    $json = docker exec $name vault status -format=json 2>$null
    if ($LASTEXITCODE -eq 1 -or -not $json) { return $null }
    return ($json -join "`n") | ConvertFrom-Json
}

# One read with the token; $null when the path holds nothing (exit code 2). Flags come before the path.
function Read-Vault([string[]] $Command, [string[]] $Path = @()) {
    $out = docker exec -e VAULT_TOKEN $name vault @Command -format=json @Path 2>$null
    if ($LASTEXITCODE -eq 2) { return $null }
    Assert-LastExitCode "vault $($Command -join ' ') $Path"
    return ($out -join "`n") | ConvertFrom-Json -AsHashtable
}

function Get-Hash([string] $Text) {
    $bytes = [System.Security.Cryptography.SHA256]::HashData([System.Text.Encoding]::UTF8.GetBytes($Text))
    return [Convert]::ToHexString($bytes).Substring(0, 16)
}

# Key order is not part of a secret: sort it before hashing
function Get-DataHash([hashtable] $Data) {
    $sorted = [ordered]@{}
    foreach ($key in ($Data.Keys | Sort-Object)) { $sorted[$key] = $Data[$key] }
    return Get-Hash ($sorted | ConvertTo-Json -Compress -Depth 20)
}

function Get-Fingerprint {
    $lines = @()
    foreach ($kind in 'secrets', 'auth', 'audit') {
        $mounts = Read-Vault @($kind, 'list')
        if ($mounts) { foreach ($path in $mounts.Keys) { $lines += "$kind $path $($mounts[$path].type)" } }
    }
    # `default` and `root` belong to Vault, which may change them between versions
    foreach ($policy in (Read-Vault @('policy', 'list') | Where-Object { $_ -notin 'default', 'root' })) {
        $lines += "policy $policy $(Get-Hash (Read-Vault @('policy', 'read') $policy).policy)"
    }
    foreach ($role in (Read-Vault @('list') 'auth/approle/role')) {
        $id = (Read-Vault @('read') "auth/approle/role/$role/role-id").data.role_id
        $policies = (Read-Vault @('read') "auth/approle/role/$role").data.token_policies -join ','
        $lines += "approle $role $(Get-Hash $id) $policies"
    }
    foreach ($path in 'database/config', 'database/roles') {
        foreach ($entry in (Read-Vault @('list') $path)) { $lines += "$path $entry" }
    }
    foreach ($secret in (Read-Vault @('kv', 'list') 'secret/uni-journey')) {
        $value = (Read-Vault @('kv', 'get') "secret/uni-journey/$secret").data
        $lines += "secret $secret version $($value.metadata.version) $(Get-DataHash $value.data)"
    }
    return $lines | Sort-Object
}

function Write-Step([string] $Text) { Write-Host "`n== $Text" -ForegroundColor Cyan }

# ------------------------------------------------------------
# Way back
# ------------------------------------------------------------
if ($Rollback) {
    if (-not (Test-Volume $copy)) { throw "There is no $copy volume: nothing to go back to." }
    $image = docker inspect -f '{{.Config.Image}}' $name
    Assert-LastExitCode "docker inspect $name"
    Write-Host "This stops Vault and replaces its data with the copy taken before the upgrade: whatever was"
    Write-Host "written to Vault since then is lost. Stop the backend first. Type ROLLBACK to continue."
    if ((Read-Host 'Confirm') -ne 'ROLLBACK') { Write-Host 'Cancelled.'; exit 1 }
    docker compose -f $composeFile stop vault-backup vault-proxy vault
    Assert-LastExitCode 'stop vault'
    Copy-Volume $copy $volume $image
    Write-Host "`n✅ The data of the old version is back in $volume (the copy is kept). Vault is stopped."
    Write-Host "   Now check out a commit from before the upgrade and run .\start.ps1: with this one, the new"
    Write-Host "   version would start again on the old data."
    exit 0
}

# ------------------------------------------------------------
# 1. Checks
# ------------------------------------------------------------
Write-Step '1/7 Checks'
$status = Get-Status
if (-not $status) { throw "Vault does not answer: start the stack first (docker logs $name)." }
if ($status.sealed) { throw 'Vault is sealed: unseal it first.' }
if ($status.storage_type -ne 'raft') { throw "Vault uses the '$($status.storage_type)' storage: run migrate-to-raft.ps1 first." }

$services = (docker compose -f $composeFile config --format json | ConvertFrom-Json).services
Assert-LastExitCode 'docker compose config'
$image = $services.vault.image
$target = ($image -split ':')[-1]
Write-Host "Running: $($status.version)   compose file: $target"
if ($status.version -eq $target) { Write-Host 'Nothing to do.'; exit 0 }
if (Test-Volume $copy) {
    throw "The volume $copy exists already, from an earlier upgrade. If that one is settled: docker volume rm $copy"
}
docker pull --quiet $image
Assert-LastExitCode "docker pull $image"

if (-not $env:VAULT_TOKEN) {
    $secure = Read-Host 'Vault root/admin token' -AsSecureString
    $env:VAULT_TOKEN = [System.Net.NetworkCredential]::new('', $secure).Password
    $removeToken = $true
}

try {
    docker exec -e VAULT_TOKEN $name vault token lookup *> $null
    Assert-LastExitCode 'Vault token check (is $env:VAULT_TOKEN an old one?)'

    Write-Host "`nVault and its proxy stop for a few minutes and come back on $target. Keep your unseal keys"
    Write-Host "($($status.t) needed) at hand and stop the backend first. Type UPGRADE to continue."
    if ((Read-Host 'Confirm') -ne 'UPGRADE') { Write-Host 'Cancelled.'; exit 1 }

    # ------------------------------------------------------------
    Write-Step '2/7 Fingerprint before'
    $before = @(Get-Fingerprint)
    if (-not ($before -match '^secret ')) { throw 'No secret found under secret/uni-journey: wrong token?' }
    Write-Host "$($before.Count) lines"

    # ------------------------------------------------------------
    Write-Step '3/7 Snapshot'
    $snapshots = Join-Path $root 'backups/vault'
    New-Item -ItemType Directory -Force $snapshots | Out-Null
    $file = "before-upgrade-$($status.version)-$(Get-Date -Format 'yyyyMMddHHmmss').snap"
    docker exec -e VAULT_TOKEN $name sh -c 'umask 077; vault operator raft snapshot save /tmp/upgrade.snap && vault operator raft snapshot inspect /tmp/upgrade.snap > /dev/null'
    Assert-LastExitCode 'snapshot'
    docker cp "${name}:/tmp/upgrade.snap" (Join-Path $snapshots $file) | Out-Null
    Assert-LastExitCode 'docker cp of the snapshot'
    Write-Host "backups/vault/$file"

    # ------------------------------------------------------------
    Write-Step '4/7 Copy of the data volume'
    docker compose -f $composeFile stop vault-backup vault-proxy vault
    Assert-LastExitCode 'stop vault'
    docker volume create $copy | Out-Null
    Assert-LastExitCode "docker volume create $copy"
    try { Copy-Volume $volume $copy $image }
    catch { docker volume rm $copy | Out-Null; throw "$_ Vault was not upgraded: start it again with .\start.ps1 on the previous commit." }
    Write-Host "$volume -> $copy"

    # ------------------------------------------------------------
    Write-Step "5/7 Vault $target"
    docker compose -f $composeFile up -d --no-deps vault
    Assert-LastExitCode 'start vault'
    $status = $null
    for ($i = 0; $i -lt 30 -and -not $status; $i++) { Start-Sleep -Seconds 1; $status = Get-Status }
    if (-not $status) { throw "The new Vault does not answer (docker logs $name). Way back: -Rollback." }
    while ($status.sealed) {
        $secure = Read-Host -AsSecureString "Unseal key $($status.progress + 1) of $($status.t)"
        $key = [System.Net.NetworkCredential]::new('', $secure).Password
        if (-not $key) { throw 'Stopped: Vault is still sealed. Way back: -Rollback.' }
        @{ key = $key } | ConvertTo-Json -Compress | docker exec -i $name vault write sys/unseal - *> $null
        if ($LASTEXITCODE -ne 0) { Write-Warning 'Key rejected.' }
        $key = $null
        $status = Get-Status
    }
    # Unsealed is not ready yet: Raft elects the leader, then the data is brought to the new version
    $ready = $false
    for ($i = 0; $i -lt 60 -and -not $ready; $i++) {
        docker exec -e VAULT_TOKEN $name vault token lookup *> $null
        $ready = $LASTEXITCODE -eq 0
        if (-not $ready) { Start-Sleep -Seconds 1 }
    }
    if (-not $ready) { throw "Vault is unsealed but does not accept the token (docker logs $name). Way back: -Rollback." }
    Write-Host "Unsealed, version $($status.version)"

    # ------------------------------------------------------------
    Write-Step '6/7 Fingerprint after'
    $after = @(Get-Fingerprint)
    $missing = @($before | Where-Object { $_ -notin $after })
    $added = @($after | Where-Object { $_ -notin $before })
    $added | ForEach-Object { Write-Host "new:     $_" }
    if ($missing) {
        $missing | ForEach-Object { Write-Host "missing: $_" -ForegroundColor Red }
        throw 'The new Vault does not hold the same content. Way back: -Rollback.'
    }
    Write-Host "All $($before.Count) lines found again."

    # ------------------------------------------------------------
    Write-Step '7/7 Database user, proxy, backup job'
    if ($before -contains 'database/roles uni-journey-backend') {
        $lease = Read-Vault @('read') 'database/creds/uni-journey-backend'
        docker exec -e VAULT_TOKEN $name vault lease revoke -sync $lease.lease_id | Out-Null
        Assert-LastExitCode 'revoke of the test database user'
        Write-Host 'A database user was created and revoked.'
    }
    docker compose -f $composeFile up -d --no-deps --wait vault-proxy vault-backup
    Assert-LastExitCode 'start vault-proxy, vault-backup'

    Write-Host "`n✅ Vault runs $target. Start the stack with .\start.ps1 and sign in." -ForegroundColor Green
    Write-Host "   After two quiet weeks: docker volume rm $copy"
}
finally {
    if ($removeToken) { Remove-Item Env:VAULT_TOKEN -ErrorAction SilentlyContinue }
}
