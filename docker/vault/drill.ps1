<#
.SYNOPSIS
    Restore drill for Vault: proves that a Raft snapshot opens with the unseal keys you keep.

.DESCRIPTION
    A snapshot is encrypted by Vault's barrier: it is worth something only together with the unseal
    keys, and the pair is never checked until a disaster. This script checks it without touching the
    real Vault:

      1. starts a throwaway Vault (own volume, no network, plain HTTP on its loopback only);
      2. initialises it with a single throwaway key, only to be allowed to restore;
      3. restores the snapshot with -force, which replaces the throwaway keyring with the one inside
         the snapshot, then restarts it: now it is sealed by the keyring of the Vault that took the
         snapshot;
      4. asks for YOUR unseal keys (hidden input, sent to the API on stdin, never on a command line) until the
         threshold is reached: "Sealed: false" = this snapshot and these keys belong together;
      5. prints the elapsed time (Vault's measured RTO) and removes container and volume.

    See docs/runbooks/backup-and-restore.md (Vault > Drill).

.PARAMETER Snapshot
    The .snap file to check. Default: the newest one in .\backups\vault.

.PARAMETER Image
    Vault image; keep it the same as docker/vault/compose.yaml.

.EXAMPLE
    .\docker\vault\drill.ps1
#>
#Requires -Version 7
[CmdletBinding()]
param(
    [string] $Snapshot,
    [string] $Image = 'hashicorp/vault:2.2.3'
)

$ErrorActionPreference = 'Stop'
$name   = 'unijourney-vault-drill'
$volume = 'unijourney_vault_drill'

if (-not $Snapshot) {
    $dir = Join-Path (Split-Path (Split-Path $PSScriptRoot)) 'backups/vault'
    $newest = Get-ChildItem -Path $dir -Filter '*.snap' -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime | Select-Object -Last 1
    if (-not $newest) { throw "No snapshot in ${dir}: pass -Snapshot <file>." }
    $Snapshot = $newest.FullName
}
if (-not (Test-Path $Snapshot)) { throw "Snapshot not found: $Snapshot" }
Write-Host "Snapshot: $Snapshot ($([math]::Round((Get-Item $Snapshot).Length / 1KB)) KB)"

# Raft storage like the real server (docker/vault/config/vault.hcl), but without TLS: the container
# has no network (--network none), so nothing but its own CLI can reach the listener.
$config = @'
storage "raft" {
  path    = "/vault/file"
  node_id = "vault-1"
}
listener "tcp" {
  address     = "127.0.0.1:8200"
  tls_disable = true
}
api_addr      = "http://127.0.0.1:8200"
cluster_addr  = "http://127.0.0.1:8201"
disable_mlock = true
'@

function Invoke-Drill([string[]] $Arguments) {
    $out = docker exec -e VAULT_ADDR=http://127.0.0.1:8200 $name @Arguments 2>&1
    [pscustomobject]@{ ExitCode = $LASTEXITCODE; Output = ($out -join "`n") }
}

function Wait-Listener {
    for ($i = 0; $i -lt 30; $i++) {
        # vault status: 0 unsealed, 2 sealed, 1 error (not up yet)
        if ((Invoke-Drill @('vault', 'status')).ExitCode -ne 1) { return }
        Start-Sleep -Seconds 1
    }
    throw "The throwaway Vault did not start: docker logs $name"
}

# `vault operator unseal` reads a key only from its argument (visible in the process list) or from a
# terminal; the API takes it from the request body, here fed through stdin.
function Send-UnsealKey([string] $Key) {
    $body = @{ key = $Key } | ConvertTo-Json -Compress
    $out = $body | docker exec -i $name sh -c 'wget -qO- --header "Content-Type: application/json" --post-file=/dev/stdin http://127.0.0.1:8200/v1/sys/unseal' 2>&1
    [pscustomobject]@{ ExitCode = $LASTEXITCODE; Output = ($out -join "`n") }
}

function Read-Status {
    (Invoke-Drill @('vault', 'status', '-format=json')).Output | ConvertFrom-Json
}

$clock = [System.Diagnostics.Stopwatch]::StartNew()
try {
    docker rm -f $name 2>$null | Out-Null
    docker volume rm $volume 2>$null | Out-Null
    docker volume create $volume | Out-Null

    # The config goes in as a command-line argument (VAULT_LOCAL_CONFIG), the snapshot by docker cp:
    # no bind mount, so the drill works the same from any folder.
    docker run -d --name $name --network none `
        -e "VAULT_LOCAL_CONFIG=$config" -v "${volume}:/vault/file" `
        $Image server | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "docker run failed" }
    Wait-Listener

    Write-Host '1/4 Throwaway init (one key, only to be allowed to restore)...'
    $init = Invoke-Drill @('vault', 'operator', 'init', '-key-shares=1', '-key-threshold=1', '-format=json')
    if ($init.ExitCode -ne 0) { throw "init failed: $($init.Output)" }
    $throwaway = $init.Output | ConvertFrom-Json
    $unseal = Send-UnsealKey $throwaway.unseal_keys_b64[0]
    if ($unseal.ExitCode -ne 0) { throw "throwaway unseal failed: $($unseal.Output)" }

    Write-Host '2/4 Restoring the snapshot...'
    docker cp $Snapshot "${name}:/tmp/drill.snap" | Out-Null
    # docker cp keeps the owner of the file on the host, and Vault does not run as root
    docker exec --user root $name chown vault:vault /tmp/drill.snap
    for ($i = 0; $i -lt 15; $i++) {    # the throwaway node needs a moment to become Raft leader
        $restore = docker exec -e VAULT_ADDR=http://127.0.0.1:8200 -e "VAULT_TOKEN=$($throwaway.root_token)" `
            $name vault operator raft snapshot restore -force /tmp/drill.snap 2>&1
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep -Seconds 1
    }
    if ($LASTEXITCODE -ne 0) { throw "restore failed: $($restore -join ' ')" }

    Write-Host '3/4 Restarting: from now on only the keys of the snapshot open it...'
    docker restart $name | Out-Null
    Wait-Listener
    $status = Read-Status
    Write-Host "    sealed: $($status.sealed), threshold: $($status.t) of $($status.n) keys"

    Write-Host '4/4 Your unseal keys (hidden input; Enter on an empty line stops):'
    while ($status.sealed) {
        $secure = Read-Host -AsSecureString "    key $($status.progress + 1) of $($status.t)"
        $key = [System.Net.NetworkCredential]::new('', $secure).Password
        if (-not $key) { break }
        $result = Send-UnsealKey $key
        $key = $null
        if ($result.ExitCode -ne 0) { Write-Warning 'key rejected (not a valid unseal key)' }
        $status = Read-Status
    }

    $clock.Stop()
    if ($status.sealed) {
        Write-Host "FAILED: still sealed. This snapshot does not open with the keys given." -ForegroundColor Red
        exit 1
    }
    Write-Host ("OK: Sealed false. Snapshot and keys belong together. Measured RTO: {0:mm\:ss}" -f $clock.Elapsed) -ForegroundColor Green
}
finally {
    docker rm -f $name 2>$null | Out-Null
    docker volume rm $volume 2>$null | Out-Null
}
