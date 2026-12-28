# setup-offsite.ps1
# One-time (idempotent) setup of the off-site backup copy: Garage (S3) behind TLS, pgBackRest's
# encrypted repo2 and the rclone copy of dumps and Vault snapshots. Runbook:
# docs/runbooks/backup-and-restore.md, section "Off-site copy".
#
#   .\start.ps1 -InfraOnly                    # Vault unsealed, Postgres and pgbackrest running
#   $env:VAULT_TOKEN = '<root or admin token>'   # or the script asks for it
#   .\docker\backup\setup-offsite.ps1
#
# Requires the certificate s3 (.\docker\tls\new-dev-certs.ps1). What it does:
#   1. secret/uni-journey/offsite in Vault: Garage's RPC secret, the repo2 passphrase and the rclone
#      crypt password and salt, generated here once (kept on later runs)
#   2. policy + AppRole offsite-backup, role-id / secret-id into the volume offsite_backup_approle
#      (from then on start.ps1 starts the "offsite" profile)
#   3. starts garage and s3-tls; layout, the two buckets and one S3 key per bucket (pgbackrest,
#      offsite-copy), whose key id and secret go to the same Vault secret
#   4. renders the secrets again, creates the stanza on repo2, takes the first full backup there and
#      starts offsite-copy
#
# Secrets travel only through stdin or `-e NAME`, never on a command line, and are never printed.

param(
    # Garage only uses it to weigh nodes; with a single node any value works.
    [string]$Capacity = "20G"
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path (Split-Path $PSScriptRoot)
$composeFile = Join-Path $repoRoot "docker/compose.yaml"
$policyFile = Join-Path $repoRoot "docker/vault/offsite-backup-policy.hcl"
$approleVolume = "offsite_backup_approle"
$secretPath = "secret/uni-journey/offsite"
$buckets = [ordered]@{
    # bucket                  key name        consumer
    "unijourney-pgbackrest" = @{ Key = "pgbackrest";   Field = "pgbackrest" }
    "unijourney-files"      = @{ Key = "offsite-copy"; Field = "files" }
}

function Assert-LastExitCode([string]$Step) {
    if ($LASTEXITCODE -ne 0) { throw "$Step failed (exit code $LASTEXITCODE)." }
}

function Invoke-Vault {
    param([string[]]$Arguments, [string]$InputText)
    if ($PSBoundParameters.ContainsKey("InputText")) {
        $InputText | docker exec -i -e VAULT_TOKEN unijourney-vault vault @Arguments
    } else {
        docker exec -e VAULT_TOKEN unijourney-vault vault @Arguments
    }
}

function Invoke-Compose([string[]]$Arguments) {
    docker compose -f $composeFile --profile offsite @Arguments
    Assert-LastExitCode "docker compose $($Arguments -join ' ')"
}

# Garage's CLI logs to stderr; stdout carries the answer.
function Invoke-Garage([string[]]$Arguments) {
    $out = docker exec unijourney-garage /garage @Arguments 2>$null
    [pscustomobject]@{ ExitCode = $LASTEXITCODE; Output = ($out -join "`n") }
}

function New-Secret {
    # 32 random bytes as hex: safe inside pgBackRest's conf, shell quotes and JSON
    $bytes = [byte[]]::new(32)
    [System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
    ($bytes | ForEach-Object { $_.ToString("x2") }) -join ""
}

function Read-OffsiteSecret {
    $json = Invoke-Vault @("kv", "get", "-format=json", $secretPath) 2>$null
    if ($LASTEXITCODE -ne 0 -or -not $json) { return @{} }
    $data = (($json -join "`n") | ConvertFrom-Json).data.data
    $table = @{}
    foreach ($p in $data.PSObject.Properties) { $table[$p.Name] = $p.Value }
    $table
}

function Write-OffsiteSecret([hashtable]$Data) {
    Invoke-Vault -Arguments @("kv", "put", $secretPath, "-") -InputText ($Data | ConvertTo-Json -Compress) | Out-Null
    Assert-LastExitCode "vault kv put $secretPath"
}

# ------------------------------------------------------------
# 0. Preconditions
# ------------------------------------------------------------
foreach ($file in @("s3.crt", "s3.key", "ca.crt")) {
    if (-not (Test-Path (Join-Path $repoRoot "docker/tls/$file"))) {
        throw "docker/tls/$file is missing: run .\docker\tls\new-dev-certs.ps1 first (certificate s3)."
    }
}

if (-not $env:VAULT_TOKEN) {
    $secure = Read-Host "Vault root/admin token" -AsSecureString
    $env:VAULT_TOKEN = [System.Net.NetworkCredential]::new("", $secure).Password
}
$tokenCheck = docker exec -e VAULT_TOKEN unijourney-vault vault token lookup 2>&1
if ($LASTEXITCODE -ne 0) {
    throw ("Vault token check failed: " + (($tokenCheck | Out-String).Trim()) +
        "`nSet `$env:VAULT_TOKEN to a valid root/admin token, or Remove-Item Env:VAULT_TOKEN to be asked for it.")
}

# ------------------------------------------------------------
# 1. Secrets generated once
# ------------------------------------------------------------
$secret = Read-OffsiteSecret
$created = @()
foreach ($field in @("garage_rpc_secret", "pgbackrest_cipher_pass", "rclone_crypt_password", "rclone_crypt_salt")) {
    if (-not $secret[$field]) {
        $secret[$field] = New-Secret
        $created += $field
    }
}
if ($created) {
    Write-OffsiteSecret $secret
    Write-Host "🔐 Generated in Vault ($secretPath): $($created -join ', ')"
} else {
    Write-Host "✅ Secrets already in Vault ($secretPath)."
}

# ------------------------------------------------------------
# 2. Policy + AppRole + volume
# ------------------------------------------------------------
Write-Host "🔐 Writing policy and AppRole offsite-backup..."
Invoke-Vault -Arguments @("policy", "write", "offsite-backup", "-") -InputText (Get-Content -Raw $policyFile) | Out-Null
Assert-LastExitCode "vault policy write offsite-backup"
Invoke-Vault @("write", "auth/approle/role/offsite-backup",
    "token_policies=offsite-backup", "token_ttl=5m", "token_max_ttl=10m", "secret_id_ttl=0") | Out-Null
Assert-LastExitCode "vault write auth/approle/role/offsite-backup"

$env:OFFSITE_ROLE_ID = (Invoke-Vault @("read", "-field=role_id", "auth/approle/role/offsite-backup/role-id"))
Assert-LastExitCode "read role-id"
docker volume create $approleVolume | Out-Null
$hasSecretId = docker run --rm --user root -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c "test -s /approle/secret-id && echo yes"
try {
    if ($hasSecretId -ne "yes") {
        $env:OFFSITE_SECRET_ID = (Invoke-Vault @("write", "-f", "-field=secret_id", "auth/approle/role/offsite-backup/secret-id"))
        Assert-LastExitCode "generate secret-id"
    }
    docker run --rm --user root -e OFFSITE_ROLE_ID -e OFFSITE_SECRET_ID -v "${approleVolume}:/approle" hashicorp/vault:2.2.3 sh -c (
        'umask 077; printf %s "$OFFSITE_ROLE_ID" > /approle/role-id; ' +
        'if [ -n "$OFFSITE_SECRET_ID" ]; then printf %s "$OFFSITE_SECRET_ID" > /approle/secret-id; fi; ' +
        # the agent runs as the image's vault user (uid 100, gid 1000)
        'chown -R 100:1000 /approle'
    )
    Assert-LastExitCode "write AppRole volume"
}
finally {
    Remove-Item Env:\OFFSITE_ROLE_ID, Env:\OFFSITE_SECRET_ID -ErrorAction SilentlyContinue
}

# ------------------------------------------------------------
# 3. Garage: layout, buckets, keys
# ------------------------------------------------------------
Write-Host "🚀 Starting garage and s3-tls..."
Invoke-Compose @("up", "-d", "--wait", "--wait-timeout", "120", "garage", "s3-tls")

$status = Invoke-Garage @("status")
if ($status.Output -match "NO ROLE ASSIGNED") {
    $nodeId = ((Invoke-Garage @("node", "id", "-q")).Output -split "@")[0].Trim()
    $version = 0
    if ((Invoke-Garage @("layout", "show")).Output -match "Current cluster layout version: (\d+)") { $version = [int]$Matches[1] }
    Write-Host "🧱 Assigning the layout (zone laptop, $Capacity) to node $($nodeId.Substring(0, 16))..."
    Invoke-Garage @("layout", "assign", "-z", "laptop", "-c", $Capacity, $nodeId) | Out-Null
    $apply = Invoke-Garage @("layout", "apply", "--version", "$($version + 1)")
    if ($apply.ExitCode -ne 0) { throw "garage layout apply failed: $($apply.Output)" }
} else {
    Write-Host "✅ Garage layout already assigned."
}

$existingBuckets = (Invoke-Garage @("bucket", "list")).Output
$changed = $false
foreach ($bucket in $buckets.Keys) {
    $keyName = $buckets[$bucket].Key
    $field = $buckets[$bucket].Field

    if ($existingBuckets -notmatch [regex]::Escape($bucket)) {
        $r = Invoke-Garage @("bucket", "create", $bucket)
        if ($r.ExitCode -ne 0) { throw "garage bucket create $bucket failed: $($r.Output)" }
        Write-Host "🪣 Bucket $bucket created."
    }

    # One key per bucket: whoever steals the pgBackRest key cannot touch the dump copies, and vice versa.
    $keyId = $secret["${field}_s3_key_id"]
    $known = $keyId -and (Invoke-Garage @("key", "info", $keyId)).ExitCode -eq 0
    if (-not $known) {
        $info = Invoke-Garage @("key", "info", $keyName, "--show-secret")
        if ($info.ExitCode -ne 0) { $info = Invoke-Garage @("key", "create", $keyName) }
        if ($info.ExitCode -ne 0) { throw "garage key create $keyName failed." }
        if ($info.Output -notmatch "Key ID:\s+(\S+)") { throw "Could not read the key id of $keyName." }
        $secret["${field}_s3_key_id"] = $Matches[1]
        if ($info.Output -notmatch "Secret key:\s+(\S+)") { throw "Could not read the secret of $keyName." }
        $secret["${field}_s3_secret"] = $Matches[1]
        $changed = $true
        Write-Host "🔑 Key $keyName ready (id $($secret["${field}_s3_key_id"]))."
    }
    $allow = Invoke-Garage @("bucket", "allow", "--read", "--write", $bucket, "--key", $secret["${field}_s3_key_id"])
    if ($allow.ExitCode -ne 0) { throw "garage bucket allow $bucket failed: $($allow.Output)" }
}
if ($changed) {
    Write-OffsiteSecret $secret
    Write-Host "🔐 S3 keys stored in Vault ($secretPath)."
}
$secret = $null

# ------------------------------------------------------------
# 4. Render again, repo2, offsite-copy
# ------------------------------------------------------------
Write-Host "🔄 Rendering the secrets again (repo2.conf, rclone.env)..."
Invoke-Compose @("up", "-d", "--force-recreate", "--no-deps", "offsite-secrets")
docker wait unijourney-offsite-secrets | Out-Null

if (docker ps --filter "name=^unijourney-pgbackrest$" --format '{{.Names}}') {
    # pgBackRest reads conf.d at every command: archive-push starts sending WAL to repo2 now.
    Write-Host "🐘 pgBackRest: stanza on repo2 and first full backup there (encrypted)..."
    docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh stanza-create
    Assert-LastExitCode "pgbackrest stanza-create"
    docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh --repo=2 --type=full backup
    Assert-LastExitCode "pgbackrest backup --repo=2"
    docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh check
    Assert-LastExitCode "pgbackrest check"
} else {
    Write-Host "ℹ️ unijourney-pgbackrest is not running: its hourly check creates the stanza and the first"
    Write-Host "   full backup on repo2 once the stack is up (.\start.ps1)."
}

Invoke-Compose @("up", "-d", "--force-recreate", "--wait", "--wait-timeout", "300", "offsite-copy")

Write-Host ""
Write-Host "✅ Off-site copy ready. From now on .\start.ps1 starts it too (profile offsite)."
Write-Host "   Put these Vault fields in your password manager as well: without them the copies are noise."
Write-Host "   docker exec -it -e VAULT_TOKEN unijourney-vault vault kv get -field=pgbackrest_cipher_pass $secretPath"
Write-Host "   (and rclone_crypt_password, rclone_crypt_salt)"
