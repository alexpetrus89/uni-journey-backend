# setup-vault-operations.ps1
# One-time (idempotent) setup of Vault's own operations: the audit log and the nightly snapshots.
#
#   $env:VAULT_TOKEN = '<root or admin token>'   # or the script asks for it
#   .\docker\vault\setup-vault-operations.ps1
#
# Requires Vault up, unsealed and on Raft storage (migrate-to-raft.ps1). What it does:
#   1. audit device "stdout": every request and response, with the secrets HMAC'd, goes to Vault's
#      container log, hence to Loki through Alloy (Grafana Explore: {container="unijourney-vault"}).
#      Vault refuses requests it cannot audit: with one device on stdout that never happens.
#   2. policy + AppRole `vault-backup` (snapshots only, short-lived tokens)
#   3. writes role-id / secret-id into the Docker volume vault_backup_approle, used by the
#      vault-backup service (docker/vault/backup.sh)

$ErrorActionPreference = "Stop"
$scriptDir = $PSScriptRoot
$backupPolicyFile = Join-Path $scriptDir "vault-backup-policy.hcl"
$approleVolume = "vault_backup_approle"

function Assert-LastExitCode([string]$Step) {
    if ($LASTEXITCODE -ne 0) {
        throw "$Step failed (exit code $LASTEXITCODE)."
    }
}

# Secrets travel only through stdin or `-e NAME` (value read by Docker from this process
# environment), never on a command line.
function Invoke-Vault {
    param([string[]]$Arguments, [string]$InputText)

    if ($PSBoundParameters.ContainsKey("InputText")) {
        $InputText | docker exec -i -e VAULT_TOKEN unijourney-vault vault @Arguments
    } else {
        docker exec -e VAULT_TOKEN unijourney-vault vault @Arguments
    }
}

if (-not $env:VAULT_TOKEN) {
    $secure = Read-Host "Vault root/admin token" -AsSecureString
    $env:VAULT_TOKEN = [System.Net.NetworkCredential]::new("", $secure).Password
}

# Vault's own answer is shown on failure: "permission denied" = a wrong or stale token (often an
# old $env:VAULT_TOKEN of this session), "connection refused"/"sealed" = Vault not ready.
$tokenCheck = docker exec -e VAULT_TOKEN unijourney-vault vault token lookup 2>&1
if ($LASTEXITCODE -ne 0) {
    throw ("Vault token check failed (exit code $LASTEXITCODE): " + (($tokenCheck | Out-String).Trim()) +
        "`nThe token is taken from `$env:VAULT_TOKEN: set it to a valid root/admin token, or run" +
        " Remove-Item Env:VAULT_TOKEN to be asked for it.")
}

$storage = (docker exec unijourney-vault vault status -format=json | ConvertFrom-Json).storage_type
if ($storage -ne "raft") {
    throw "Vault uses the '$storage' storage: run .\docker\vault\migrate-to-raft.ps1 first."
}

# ------------------------------------------------------------
# 1. Audit device
# ------------------------------------------------------------
$audits = Invoke-Vault @("audit", "list", "-format=json") 2>$null
if ($audits -and (($audits -join "`n") | ConvertFrom-Json).PSObject.Properties.Name -contains "stdout/") {
    Write-Host "✅ Audit device stdout/ already enabled."
} else {
    Write-Host "📝 Enabling the audit device (stdout)..."
    Invoke-Vault @("audit", "enable", "-path=stdout", "file", "file_path=stdout") | Out-Null
    Assert-LastExitCode "vault audit enable"
}

# ------------------------------------------------------------
# 2. Policy + AppRole for the vault-backup service
# ------------------------------------------------------------
Write-Host "🔐 Writing policy and AppRole vault-backup..."
Invoke-Vault -Arguments @("policy", "write", "vault-backup", "-") -InputText (Get-Content -Raw $backupPolicyFile) | Out-Null
Assert-LastExitCode "vault policy write vault-backup"

Invoke-Vault @("write", "auth/approle/role/vault-backup",
    "token_policies=vault-backup", "token_ttl=5m", "token_max_ttl=10m", "secret_id_ttl=0") | Out-Null
Assert-LastExitCode "vault write auth/approle/role/vault-backup"

# ------------------------------------------------------------
# 3. role-id / secret-id into the AppRole volume
# ------------------------------------------------------------
$env:VAULT_BACKUP_ROLE_ID = (Invoke-Vault @("read", "-field=role_id", "auth/approle/role/vault-backup/role-id"))
Assert-LastExitCode "read role-id"

docker volume create $approleVolume | Out-Null
$hasSecretId = docker run --rm --user root -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c "test -s /approle/secret-id && echo yes"
try {
    if ($hasSecretId -ne "yes") {
        $env:VAULT_BACKUP_SECRET_ID = (Invoke-Vault @("write", "-f", "-field=secret_id", "auth/approle/role/vault-backup/secret-id"))
        Assert-LastExitCode "generate secret-id"
    }

    Write-Host "🔐 Writing AppRole credentials into the $approleVolume volume..."
    docker run --rm --user root -e VAULT_BACKUP_ROLE_ID -e VAULT_BACKUP_SECRET_ID -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c (
        'umask 077; printf %s "$VAULT_BACKUP_ROLE_ID" > /approle/role-id; ' +
        'if [ -n "$VAULT_BACKUP_SECRET_ID" ]; then printf %s "$VAULT_BACKUP_SECRET_ID" > /approle/secret-id; fi'
    )
    Assert-LastExitCode "write AppRole volume"
}
finally {
    Remove-Item Env:\VAULT_BACKUP_ROLE_ID, Env:\VAULT_BACKUP_SECRET_ID -ErrorAction SilentlyContinue
}

Write-Host "✅ Audit log on and nightly snapshots set up (./backups/vault). Start the stack with .\start.ps1"
