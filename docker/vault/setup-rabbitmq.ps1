# setup-rabbitmq.ps1
# One-time (idempotent) setup of the RabbitMQ broker credentials, served by Vault only:
#
#   $env:VAULT_TOKEN = '<root or admin token>'   # or the script asks for it
#   .\docker\vault\setup-rabbitmq.ps1
#
# Requires Vault up and unsealed. What it does:
#   1. secret/uni-journey/rabbitmq {RABBITMQ_STOMP_USERNAME, RABBITMQ_STOMP_PASSWORD}, generated
#      if missing. The one-shot rabbitmq-secrets Vault Agent renders them into rabbitmq.conf;
#      the backend reads the same keys through the Vault Proxy (spring.config.import).
#   2. policy + AppRole `rabbitmq-bootstrap` (read-only on that path, short-lived tokens)
#   3. adds the path to the uni-journey-backend policy and restarts the Vault Proxy
#   4. writes role-id / secret-id into the Docker volume rabbitmq_bootstrap_approle
#
# RabbitMQ creates its user only on the first start (empty rabbitmq_rabbitmq_data volume).

$ErrorActionPreference = "Stop"
$scriptDir = $PSScriptRoot
$bootstrapPolicyFile = Join-Path $scriptDir "rabbitmq-bootstrap-policy.hcl"
$backendPolicyFile = Join-Path $scriptDir "uni-journey-backend-policy.hcl"
$secretPath = "secret/uni-journey/rabbitmq"
$approleVolume = "rabbitmq_bootstrap_approle"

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
# 1. secret/uni-journey/rabbitmq
# ------------------------------------------------------------
if (-not (Get-KvData $secretPath)) {
    Write-Host "🔐 Generating the RabbitMQ user in $secretPath..."
    $bytes = [byte[]]::new(32)
    [System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
    $credentials = [ordered]@{
        RABBITMQ_STOMP_USERNAME = "uni-journey-backend"
        # base64url: no characters that rabbitmq.conf or STOMP headers would need escaped
        RABBITMQ_STOMP_PASSWORD = [Convert]::ToBase64String($bytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")
    }
    Invoke-Vault -Arguments @("kv", "put", $secretPath, "-") -InputText ($credentials | ConvertTo-Json -Compress) | Out-Null
    Assert-LastExitCode "vault kv put $secretPath"
} else {
    Write-Host "✅ $secretPath already present."
}

# ------------------------------------------------------------
# 2. Policy + AppRole for the rabbitmq-secrets agent
# ------------------------------------------------------------
Write-Host "🔐 Writing policy and AppRole rabbitmq-bootstrap..."
Invoke-Vault -Arguments @("policy", "write", "rabbitmq-bootstrap", "-") -InputText (Get-Content -Raw $bootstrapPolicyFile) | Out-Null
Assert-LastExitCode "vault policy write rabbitmq-bootstrap"

Invoke-Vault @("write", "auth/approle/role/rabbitmq-bootstrap",
    "token_policies=rabbitmq-bootstrap", "token_ttl=5m", "token_max_ttl=10m", "secret_id_ttl=0") | Out-Null
Assert-LastExitCode "vault write auth/approle/role/rabbitmq-bootstrap"

# ------------------------------------------------------------
# 3. Let the backend read the same credentials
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
$env:RABBITMQ_BOOTSTRAP_ROLE_ID = (Invoke-Vault @("read", "-field=role_id", "auth/approle/role/rabbitmq-bootstrap/role-id"))
Assert-LastExitCode "read role-id"

docker volume create $approleVolume | Out-Null
$hasSecretId = docker run --rm --user root -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c "test -s /approle/secret-id && echo yes"
try {
    if ($hasSecretId -ne "yes") {
        $env:RABBITMQ_BOOTSTRAP_SECRET_ID = (Invoke-Vault @("write", "-f", "-field=secret_id", "auth/approle/role/rabbitmq-bootstrap/secret-id"))
        Assert-LastExitCode "generate secret-id"
    }

    Write-Host "🔐 Writing AppRole credentials into the $approleVolume volume..."
    # The agent runs as the image's `vault` user (uid 100).
    docker run --rm --user root -e RABBITMQ_BOOTSTRAP_ROLE_ID -e RABBITMQ_BOOTSTRAP_SECRET_ID -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c (
        'umask 077; printf %s "$RABBITMQ_BOOTSTRAP_ROLE_ID" > /approle/role-id; ' +
        'if [ -n "$RABBITMQ_BOOTSTRAP_SECRET_ID" ]; then printf %s "$RABBITMQ_BOOTSTRAP_SECRET_ID" > /approle/secret-id; fi; ' +
        'chown -R 100:1000 /approle'
    )
    Assert-LastExitCode "write AppRole volume"
}
finally {
    Remove-Item Env:\RABBITMQ_BOOTSTRAP_ROLE_ID, Env:\RABBITMQ_BOOTSTRAP_SECRET_ID -ErrorAction SilentlyContinue
}

Write-Host "✅ RabbitMQ credentials are served by Vault. Start the stack with .\start.ps1"
