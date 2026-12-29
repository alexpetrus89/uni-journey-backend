# setup-database-engine.ps1
# One-time (idempotent) setup of the Vault database secrets engine for PostgreSQL:
# the backend stops using the Postgres superuser and gets short-lived users instead.
#
#   $env:VAULT_TOKEN = '<root or admin token>'   # or the script asks for it
#   .\docker\vault\setup-database-engine.ps1
#
# Requires the stack to be up and Vault unsealed (.\start.ps1 -InfraOnly).
#
# What it does:
#   1. applies docker/postgres/init/*.sql (roles uni_journey_owner, vault_admin, uni_journey_audit;
#      ownership of the existing objects moved to uni_journey_owner, of the audit trail to
#      uni_journey_audit)
#   2. gives vault_admin a random password, configures database/config/uni-journey with it,
#      then lets Vault rotate it (rotate-root): afterwards only Vault knows it
#   3. writes the role database/roles/uni-journey-backend (docker/vault/database/*.json)
#   4. updates the uni-journey-backend policy and makes the AppRole token periodic, so the
#      Proxy keeps renewing it and the leases created with it aren't revoked every few hours

param(
    [string]$DatabaseName = "uni_journey"
)

$ErrorActionPreference = "Stop"
$scriptDir = $PSScriptRoot
$rolesSql = @("01-vault-database-roles.sql", "02-audit-owner.sql") | ForEach-Object { Join-Path $scriptDir "..\postgres\init\$_" }
$roleJson = Join-Path $scriptDir "database\uni-journey-backend-role.json"
$policyFile = Join-Path $scriptDir "uni-journey-backend-policy.hcl"

function Assert-LastExitCode([string]$Step) {
    if ($LASTEXITCODE -ne 0) {
        throw "$Step failed (exit code $LASTEXITCODE)."
    }
}

# The values are passed to `docker exec` as `-e NAME` (no value on the command line):
# Docker reads them from this process environment.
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

# ------------------------------------------------------------
# 1. PostgreSQL roles and ownership
# ------------------------------------------------------------
Write-Host "🐘 Applying PostgreSQL roles..."
foreach ($file in $rolesSql) {
    Get-Content -Raw $file |
        docker exec -i unijourney-postgres sh -c "psql -q -v ON_ERROR_STOP=1 -U `"`$(cat /run/secrets/postgres/username)`" -d $DatabaseName"
    Assert-LastExitCode "PostgreSQL roles script $file"
}

# ------------------------------------------------------------
# 2. Database secrets engine + connection
# ------------------------------------------------------------
$enabled = Invoke-Vault @("secrets", "list", "-format=json") | ConvertFrom-Json
if (-not $enabled.PSObject.Properties.Name.Contains("database/")) {
    Write-Host "🔐 Enabling the database secrets engine..."
    Invoke-Vault @("secrets", "enable", "-path=database", "database") | Out-Null
    Assert-LastExitCode "vault secrets enable"
}

Write-Host "🔐 Configuring the connection to PostgreSQL..."
$bytes = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
$env:VAULT_ADMIN_DB_PASSWORD = [Convert]::ToBase64String($bytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")

try {
    "ALTER ROLE vault_admin WITH LOGIN PASSWORD :'pw';" |
        docker exec -i -e VAULT_ADMIN_DB_PASSWORD unijourney-postgres sh -c "psql -q -v ON_ERROR_STOP=1 -v pw=`"`$VAULT_ADMIN_DB_PASSWORD`" -U `"`$(cat /run/secrets/postgres/username)`" -d $DatabaseName"
    Assert-LastExitCode "vault_admin password"

    # {{username}}/{{password}} are Vault templates, filled in by Vault itself.
    docker exec -e VAULT_TOKEN -e VAULT_ADMIN_DB_PASSWORD unijourney-vault sh -c (
        "vault write database/config/uni-journey " +
        "plugin_name=postgresql-database-plugin " +
        "connection_url='postgresql://{{username}}:{{password}}@postgres:5432/${DatabaseName}?sslmode=verify-full&sslrootcert=/vault/tls/ca.crt' " +
        "allowed_roles=uni-journey-backend " +
        "password_authentication=scram-sha-256 " +
        "username=vault_admin " +
        "password=`"`$VAULT_ADMIN_DB_PASSWORD`""
    ) | Out-Null
    Assert-LastExitCode "vault write database/config/uni-journey"
}
finally {
    Remove-Item Env:\VAULT_ADMIN_DB_PASSWORD -ErrorAction SilentlyContinue
}

Write-Host "🔁 Rotating the vault_admin password (only Vault will know it)..."
Invoke-Vault @("write", "-force", "database/rotate-root/uni-journey") | Out-Null
Assert-LastExitCode "vault write database/rotate-root/uni-journey"

# ------------------------------------------------------------
# 3. Role for the backend
# ------------------------------------------------------------
Write-Host "🔐 Writing role database/roles/uni-journey-backend..."
Invoke-Vault -Arguments @("write", "database/roles/uni-journey-backend", "-") -InputText (Get-Content -Raw $roleJson) | Out-Null
Assert-LastExitCode "vault write database/roles/uni-journey-backend"

# ------------------------------------------------------------
# 4. Policy + AppRole token
# ------------------------------------------------------------
Write-Host "🔐 Updating policy uni-journey-backend..."
Invoke-Vault -Arguments @("policy", "write", "uni-journey-backend", "-") -InputText (Get-Content -Raw $policyFile) | Out-Null
Assert-LastExitCode "vault policy write"

Write-Host "🔐 Making the AppRole token periodic..."
Invoke-Vault @("write", "auth/approle/role/uni-journey-backend", "token_period=1h", "token_max_ttl=0") | Out-Null
Assert-LastExitCode "vault write auth/approle/role/uni-journey-backend"

# The Proxy's current token still carries the old policy and max TTL: restart it so it logs in again.
docker restart unijourney-vault-proxy | Out-Null
Assert-LastExitCode "restart vault-proxy"

Write-Host ""
Write-Host "🧪 Test credentials:"
Invoke-Vault @("read", "-format=json", "database/creds/uni-journey-backend") |
    ConvertFrom-Json |
    ForEach-Object {
        Write-Host "   username: $($_.data.username)   lease: $($_.lease_duration)s"
        Invoke-Vault @("lease", "revoke", $_.lease_id) | Out-Null
    }

Write-Host "✅ Database secrets engine ready."
