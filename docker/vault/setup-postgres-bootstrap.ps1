# setup-postgres-bootstrap.ps1
# One-time (idempotent) setup so that the Postgres bootstrap superuser credentials come only
# from Vault, through the one-shot `postgres-secrets` Vault Agent (docker/vault/agent/postgres-secrets.hcl),
# instead of plain files on the host.
#
#   $env:VAULT_TOKEN = '<root or admin token>'   # or the script asks for it
#   .\docker\vault\setup-postgres-bootstrap.ps1
#
# Requires Vault up and unsealed. What it does:
#   1. secret/uni-journey/postgres-admin {username, password}: moved from the old DB_USERNAME /
#      DB_PASSWORD keys of secret/uni-journey/backend, or generated on a fresh setup
#   2. removes DB_USERNAME / DB_PASSWORD from secret/uni-journey/backend (the backend uses
#      dynamic users from the database secrets engine and must not see the superuser)
#   3. policy + AppRole `postgres-bootstrap` (read-only on that path, short-lived tokens)
#   4. writes role-id / secret-id into the Docker volume postgres_bootstrap_approle

$ErrorActionPreference = "Stop"
$scriptDir = $PSScriptRoot
$policyFile = Join-Path $scriptDir "postgres-bootstrap-policy.hcl"
$adminPath = "secret/uni-journey/postgres-admin"
$backendPath = "secret/uni-journey/backend"
$approleVolume = "postgres_bootstrap_approle"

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

function Get-KvData([string]$Path) {
    $json = Invoke-Vault @("kv", "get", "-format=json", $Path) 2>$null
    if ($LASTEXITCODE -ne 0 -or -not $json) {
        return $null
    }
    return ($json | ConvertFrom-Json).data.data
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
# 1. secret/uni-journey/postgres-admin
# ------------------------------------------------------------
$admin = Get-KvData $adminPath
$backend = Get-KvData $backendPath

if (-not $admin) {
    if ($backend -and $backend.DB_USERNAME -and $backend.DB_PASSWORD) {
        Write-Host "🔐 Moving the Postgres superuser credentials to $adminPath..."
        $admin = [ordered]@{ username = $backend.DB_USERNAME; password = $backend.DB_PASSWORD }
    } else {
        Write-Host "🔐 Generating Postgres superuser credentials in $adminPath..."
        $bytes = [byte[]]::new(32)
        [System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
        $admin = [ordered]@{
            username = "postgres"
            password = [Convert]::ToBase64String($bytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")
        }
    }

    Invoke-Vault -Arguments @("kv", "put", $adminPath, "-") -InputText ($admin | ConvertTo-Json -Compress) | Out-Null
    Assert-LastExitCode "vault kv put $adminPath"
} else {
    Write-Host "✅ $adminPath already present."
}

# ------------------------------------------------------------
# 2. Drop the superuser credentials from the backend secret
# ------------------------------------------------------------
if ($backend -and ($backend.PSObject.Properties.Name -contains "DB_USERNAME" -or
                   $backend.PSObject.Properties.Name -contains "DB_PASSWORD")) {
    Write-Host "🔐 Removing DB_USERNAME / DB_PASSWORD from $backendPath (new KV version)..."
    $backend.PSObject.Properties.Remove("DB_USERNAME")
    $backend.PSObject.Properties.Remove("DB_PASSWORD")
    Invoke-Vault -Arguments @("kv", "put", $backendPath, "-") -InputText ($backend | ConvertTo-Json -Compress) | Out-Null
    Assert-LastExitCode "vault kv put $backendPath"
}

# ------------------------------------------------------------
# 3. Policy + AppRole
# ------------------------------------------------------------
Write-Host "🔐 Writing policy and AppRole postgres-bootstrap..."
Invoke-Vault -Arguments @("policy", "write", "postgres-bootstrap", "-") -InputText (Get-Content -Raw $policyFile) | Out-Null
Assert-LastExitCode "vault policy write postgres-bootstrap"

Invoke-Vault @("write", "auth/approle/role/postgres-bootstrap",
    "token_policies=postgres-bootstrap", "token_ttl=5m", "token_max_ttl=10m", "secret_id_ttl=0") | Out-Null
Assert-LastExitCode "vault write auth/approle/role/postgres-bootstrap"

# ------------------------------------------------------------
# 4. role-id / secret-id into the AppRole volume
# ------------------------------------------------------------
$env:PG_BOOTSTRAP_ROLE_ID = (Invoke-Vault @("read", "-field=role_id", "auth/approle/role/postgres-bootstrap/role-id"))
Assert-LastExitCode "read role-id"

$hasSecretId = docker run --rm --user root -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c "test -s /approle/secret-id && echo yes"
try {
    if ($hasSecretId -ne "yes") {
        $env:PG_BOOTSTRAP_SECRET_ID = (Invoke-Vault @("write", "-f", "-field=secret_id", "auth/approle/role/postgres-bootstrap/secret-id"))
        Assert-LastExitCode "generate secret-id"
    }

    Write-Host "🔐 Writing AppRole credentials into the $approleVolume volume..."
    docker volume create $approleVolume | Out-Null
    # The agent runs as the image's `vault` user (uid 100).
    docker run --rm --user root -e PG_BOOTSTRAP_ROLE_ID -e PG_BOOTSTRAP_SECRET_ID -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c (
        'umask 077; printf %s "$PG_BOOTSTRAP_ROLE_ID" > /approle/role-id; ' +
        'if [ -n "$PG_BOOTSTRAP_SECRET_ID" ]; then printf %s "$PG_BOOTSTRAP_SECRET_ID" > /approle/secret-id; fi; ' +
        'chown -R 100:1000 /approle'
    )
    Assert-LastExitCode "write AppRole volume"
}
finally {
    Remove-Item Env:\PG_BOOTSTRAP_ROLE_ID, Env:\PG_BOOTSTRAP_SECRET_ID -ErrorAction SilentlyContinue
}

Write-Host "✅ Postgres bootstrap credentials are served by Vault only."
