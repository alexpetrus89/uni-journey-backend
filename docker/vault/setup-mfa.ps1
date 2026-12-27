# setup-mfa.ps1
# One-time (idempotent) setup of the key that encrypts the administrators' TOTP secrets:
#
#   $env:VAULT_TOKEN = '<root or admin token>'   # or the script asks for it
#   .\docker\vault\setup-mfa.ps1
#
# Requires Vault up and unsealed. Adds MFA_ENCRYPTION_KEY (32 random bytes, Base64: AES-256) to
# secret/uni-journey/backend, next to the values already there. An existing key is never replaced:
# the TOTP secrets in the database could not be read any more. Then restart the backend.

$ErrorActionPreference = "Stop"
$path = "secret/uni-journey/backend"
$name = "MFA_ENCRYPTION_KEY"

if (-not $env:VAULT_TOKEN) {
    $secure = Read-Host "Vault root/admin token" -AsSecureString
    $env:VAULT_TOKEN = [System.Net.NetworkCredential]::new("", $secure).Password
}

# Vault's own answer is shown on failure: "permission denied" = a wrong or stale token.
$tokenCheck = docker exec -e VAULT_TOKEN unijourney-vault vault token lookup 2>&1
if ($LASTEXITCODE -ne 0) {
    throw ("Vault token check failed (exit code $LASTEXITCODE): " + (($tokenCheck | Out-String).Trim()) +
        "`nThe token is taken from `$env:VAULT_TOKEN: set it to a valid root/admin token, or run" +
        " Remove-Item Env:VAULT_TOKEN to be asked for it.")
}

$json = docker exec -e VAULT_TOKEN unijourney-vault vault kv get -format=json $path
if ($LASTEXITCODE -ne 0) {
    throw "$path cannot be read (exit code $LASTEXITCODE): nothing changed."
}
$data = ($json | Out-String | ConvertFrom-Json).data.data
if ($data.PSObject.Properties.Name -contains $name) {
    Write-Host "✅ $name already present in $path."
    return
}

$bytes = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
# patch, not put: the other values stay. The key travels on stdin, never on a command line.
@{ $name = [Convert]::ToBase64String($bytes) } | ConvertTo-Json -Compress |
    docker exec -i -e VAULT_TOKEN unijourney-vault vault kv patch $path - | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "vault kv patch $path failed (exit code $LASTEXITCODE)."
}
Write-Host "✅ $name added to $path. Restart the backend to use it."
