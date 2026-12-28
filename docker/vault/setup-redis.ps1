# setup-redis.ps1
# One-time (idempotent) setup of the Redis users (ACL) and Sentinel passwords, served by Vault only:
#
#   $env:VAULT_TOKEN = '<root or admin token>'   # or the script asks for it
#   .\docker\vault\setup-redis.ps1
#
# Requires Vault up and unsealed. What it does:
#   1. secret/uni-journey/redis          {REDIS_USERNAME, REDIS_PASSWORD, REDIS_SENTINEL_PASSWORD}
#      what the backend needs (read through the Vault Proxy, spring.config.import);
#      secret/uni-journey/redis-internal {REDIS_REPLICATION_PASSWORD, REDIS_SENTINEL_NODE_PASSWORD,
#      REDIS_EXPORTER_PASSWORD}: only for the nodes, the sentinels and the exporter.
#      Values are generated if missing, never overwritten.
#   2. policy + AppRole `redis-bootstrap` (read-only on both paths, short-lived tokens)
#   3. adds secret/uni-journey/redis to the uni-journey-backend policy, restarts the Vault Proxy
#   4. writes role-id / secret-id into the Docker volume redis_bootstrap_approle
#
# The one-shot redis-secrets Vault Agent renders users.acl, redis.conf, sentinel.conf and the
# exporter's password file from them at every `docker compose up`.

$ErrorActionPreference = "Stop"
$scriptDir = $PSScriptRoot
$bootstrapPolicyFile = Join-Path $scriptDir "redis-bootstrap-policy.hcl"
$backendPolicyFile = Join-Path $scriptDir "uni-journey-backend-policy.hcl"
$approleVolume = "redis_bootstrap_approle"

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

# 32 random bytes, base64url: no character that redis.conf, the ACL file or a URI would need escaped.
function New-Password {
    $bytes = [byte[]]::new(32)
    [System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
    return [Convert]::ToBase64String($bytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")
}

function Set-KvIfMissing([string]$Path, [System.Collections.IDictionary]$Values) {
    if (Get-KvData $Path) {
        Write-Host "✅ $Path already present."
        return
    }
    Write-Host "🔐 Generating $Path..."
    Invoke-Vault -Arguments @("kv", "put", $Path, "-") -InputText ($Values | ConvertTo-Json -Compress) | Out-Null
    Assert-LastExitCode "vault kv put $Path"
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
# 1. The two secrets
# ------------------------------------------------------------
Set-KvIfMissing "secret/uni-journey/redis" ([ordered]@{
    REDIS_USERNAME          = "uni-journey-backend"
    REDIS_PASSWORD          = New-Password
    REDIS_SENTINEL_PASSWORD = New-Password
})
Set-KvIfMissing "secret/uni-journey/redis-internal" ([ordered]@{
    REDIS_REPLICATION_PASSWORD   = New-Password
    REDIS_SENTINEL_NODE_PASSWORD = New-Password
    REDIS_EXPORTER_PASSWORD      = New-Password
})

# ------------------------------------------------------------
# 2. Policy + AppRole for the redis-secrets agent
# ------------------------------------------------------------
Write-Host "🔐 Writing policy and AppRole redis-bootstrap..."
Invoke-Vault -Arguments @("policy", "write", "redis-bootstrap", "-") -InputText (Get-Content -Raw $bootstrapPolicyFile) | Out-Null
Assert-LastExitCode "vault policy write redis-bootstrap"

Invoke-Vault @("write", "auth/approle/role/redis-bootstrap",
    "token_policies=redis-bootstrap", "token_ttl=5m", "token_max_ttl=10m", "secret_id_ttl=0") | Out-Null
Assert-LastExitCode "vault write auth/approle/role/redis-bootstrap"

# ------------------------------------------------------------
# 3. Let the backend read its part
# ------------------------------------------------------------
Write-Host "🔐 Updating policy uni-journey-backend..."
Invoke-Vault -Arguments @("policy", "write", "uni-journey-backend", "-") -InputText (Get-Content -Raw $backendPolicyFile) | Out-Null
Assert-LastExitCode "vault policy write uni-journey-backend"

# The Proxy's token was issued with the old policy: restart it, if it runs, so it logs in again.
if (docker ps -q --filter "name=^unijourney-vault-proxy$") {
    docker restart unijourney-vault-proxy | Out-Null
    Assert-LastExitCode "docker restart unijourney-vault-proxy"
}

# ------------------------------------------------------------
# 4. role-id / secret-id into the AppRole volume
# ------------------------------------------------------------
$env:REDIS_BOOTSTRAP_ROLE_ID = (Invoke-Vault @("read", "-field=role_id", "auth/approle/role/redis-bootstrap/role-id"))
Assert-LastExitCode "read role-id"

docker volume create $approleVolume | Out-Null
$hasSecretId = docker run --rm --user root -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c "test -s /approle/secret-id && echo yes"
try {
    if ($hasSecretId -ne "yes") {
        $env:REDIS_BOOTSTRAP_SECRET_ID = (Invoke-Vault @("write", "-f", "-field=secret_id", "auth/approle/role/redis-bootstrap/secret-id"))
        Assert-LastExitCode "generate secret-id"
    }

    Write-Host "🔐 Writing AppRole credentials into the $approleVolume volume..."
    # The agent runs as the image's `vault` user (uid 100).
    docker run --rm --user root -e REDIS_BOOTSTRAP_ROLE_ID -e REDIS_BOOTSTRAP_SECRET_ID -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c (
        'umask 077; printf %s "$REDIS_BOOTSTRAP_ROLE_ID" > /approle/role-id; ' +
        'if [ -n "$REDIS_BOOTSTRAP_SECRET_ID" ]; then printf %s "$REDIS_BOOTSTRAP_SECRET_ID" > /approle/secret-id; fi; ' +
        'chown -R 100:1000 /approle'
    )
    Assert-LastExitCode "write AppRole volume"
}
finally {
    Remove-Item Env:\REDIS_BOOTSTRAP_ROLE_ID, Env:\REDIS_BOOTSTRAP_SECRET_ID -ErrorAction SilentlyContinue
}

Write-Host "✅ Redis users and Sentinel passwords are served by Vault. Start the stack with .\start.ps1"
