<#
.SYNOPSIS
    Monthly offline copy of the backups, encrypted with age, onto a disk that is then unplugged.

.DESCRIPTION
    The "1 offline" of the 3-2-1-1-0 rule. The off-site copy on Garage is online: ransomware or a
    mistake made with the right credentials can reach it. A disk that sits in a drawer cannot.

    Into <Destination>\unijourney-offline\<yyyy-MM-dd_HHmm>\ it writes, each encrypted with age
    for the public keys of -Recipients (whoever holds only those keys can encrypt, not read):
      - the newest pg_dump (backups\postgres) and the newest Vault snapshot (backups\vault);
      - the whole pgBackRest repository repo1 (backups + WAL archive: point-in-time recovery);
      - the folder of the dev CA and the break-glass file (.unijourney), without age's own
        private key, which must live in the password manager and never next to the copy;
      - manifest.txt: size and SHA-256 of every file, read back from the disk after writing
        (the "0 errors" of 3-2-1-1-0: a copy that was not verified is a hope).
    The newest -Keep copies stay on the disk, older ones are removed.

    Decrypting needs age's private key: docs/runbooks/disaster-recovery.md, "From the offline copy".

.EXAMPLE
    .\docker\backup\offline-copy.ps1 -Destination E:\
    .\docker\backup\offline-copy.ps1 -Destination E:\ -Keep 6
#>
[CmdletBinding()]
param(
    # the root (or a folder) of the external disk
    [Parameter(Mandatory)] [string] $Destination,
    # public keys only (age1...), one per line: committed in the repository on purpose
    [string] $Recipients = (Join-Path $PSScriptRoot 'age-recipients.txt'),
    # the folder holding pki\ and break-glass\ (default: the parent of UNIJOURNEY_PKI)
    [string] $SecretsDir = ($env:UNIJOURNEY_PKI ? (Split-Path $env:UNIJOURNEY_PKI -Parent) : (Join-Path $HOME '.unijourney')),
    [ValidateRange(1, 24)] [int] $Keep = 3,
    [string] $RepoVolume = 'postgres_pgbackrest_repo',
    [string] $Image = 'unijourney/postgres:18-pgbackrest'
)

$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '..' '..')

# --- preconditions -------------------------------------------------------------------------------
if (-not (Get-Command age -ErrorAction SilentlyContinue)) {
    throw 'age not found: install it (winget install FiloSottile.age), then open a new terminal.'
}
if (-not (Test-Path $Recipients) -or -not (Select-String -Path $Recipients -Pattern '^age1' -Quiet)) {
    throw "No age public key in $Recipients. Create the key pair once (docs/runbooks/disaster-recovery.md, 'Offline copy')."
}
if (-not (Test-Path $Destination -PathType Container)) { throw "$Destination not found: is the disk plugged in?" }
$destinationFull = (Resolve-Path $Destination).Path
if ($destinationFull.StartsWith($root.Path, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'The destination is inside the repository: pick the external disk.'
}
if ($IsWindows -and [IO.Path]::GetPathRoot($destinationFull) -eq "$env:SystemDrive\") {
    Write-Warning "$destinationFull is on the system disk: this is not an offline copy if the disk dies."
}

$base = Join-Path $destinationFull 'unijourney-offline'
$name = Get-Date -Format 'yyyy-MM-dd_HHmm'
$target = Join-Path $base $name
$partial = "$target.partial"
$staging = Join-Path ([IO.Path]::GetTempPath()) "unijourney-offline-$name"
New-Item -ItemType Directory -Force $partial, $staging | Out-Null

function Protect-File([string] $source, [string] $fileName) {
    age -R $Recipients -o (Join-Path $partial "$fileName.age") $source
    if ($LASTEXITCODE -ne 0) { throw "age failed on $source (a post-quantum key, age1pq1..., needs age 1.3 or later)" }
    Write-Host "  $fileName.age"
}

function Get-Newest([string] $folder, [string] $filter) {
    Get-ChildItem -Path (Join-Path $root $folder) -Filter $filter -File -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
}

try {
    Write-Host "Offline copy -> $target"
    $missing = @()

    $dump = Get-Newest 'backups/postgres' '*.dump'
    if ($dump) { Protect-File $dump.FullName $dump.Name } else { $missing += 'pg_dump (backups\postgres)' }

    $snap = Get-Newest 'backups/vault' '*.snap'
    if ($snap) { Protect-File $snap.FullName $snap.Name } else { $missing += 'Vault snapshot (backups\vault)' }

    if (docker volume ls -q --filter "name=^$RepoVolume$") {
        # read-only mount: a copy taken while pgBackRest writes is still consistent for its backups
        # (each one is complete only once its manifest is written; restore uses complete ones only)
        docker run --rm -u root --network none -v "${RepoVolume}:/repo:ro" -v "${staging}:/out" `
            --entrypoint tar $Image -C /repo -cf /out/pgbackrest-repo1.tar .
        if ($LASTEXITCODE -ne 0) { throw 'Could not read the pgBackRest repository.' }
        Protect-File (Join-Path $staging 'pgbackrest-repo1.tar') 'pgbackrest-repo1.tar'
    } else { $missing += "pgBackRest repository (volume $RepoVolume)" }

    if (Test-Path $SecretsDir -PathType Container) {
        $leaf = Split-Path $SecretsDir -Leaf
        tar -C (Split-Path $SecretsDir -Parent) --exclude 'age.key' --exclude '*.age.key' `
            -cf (Join-Path $staging 'unijourney-secrets.tar') $leaf
        if ($LASTEXITCODE -ne 0) { throw "tar failed on $SecretsDir" }
        Protect-File (Join-Path $staging 'unijourney-secrets.tar') 'unijourney-secrets.tar'
    } else { $missing += "CA and break-glass folder ($SecretsDir)" }

    # --- verify: read every file back from the disk ---------------------------------------------
    $files = Get-ChildItem $partial -File -Filter '*.age'
    if (-not $files) { throw 'Nothing to copy.' }
    $lines = @(
        "UniJourney offline copy $name",
        "commit $(git -C $root rev-parse --short HEAD 2>$null)",
        "encrypted for: $((Get-Content $Recipients | Where-Object { $_ -match '^age1' }) -join ', ')",
        ''
    )
    foreach ($file in $files) {
        $header = [Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes($file.FullName)[0..20])
        if (-not $header.StartsWith('age-encryption.org/v1')) { throw "$($file.Name) is not an age file." }
        $hash = (Get-FileHash $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
        $lines += '{0}  {1,12}  {2}' -f $hash, $file.Length, $file.Name
    }
    $lines | Set-Content -Path (Join-Path $partial 'manifest.txt') -Encoding utf8
    Move-Item $partial $target

    # --- keep the newest -Keep copies ------------------------------------------------------------
    Get-ChildItem $base -Directory | Where-Object Name -Match '^\d{4}-\d{2}-\d{2}_\d{4}$' |
        Sort-Object Name -Descending | Select-Object -Skip $Keep |
        ForEach-Object { Remove-Item $_.FullName -Recurse -Force; Write-Host "  removed old copy $($_.Name)" }

    Write-Host ''
    Write-Host ("Offline copy done: {0} files, {1:n1} MB, verified." -f $files.Count, (($files | Measure-Object Length -Sum).Sum / 1MB)) -ForegroundColor Green
    foreach ($item in $missing) { Write-Warning "Not included: $item" }
    Write-Host 'Now eject the disk (Explorer > Eject) and put it away: plugged in, it is just another online copy.' -ForegroundColor Yellow
} finally {
    Remove-Item $staging -Recurse -Force -ErrorAction SilentlyContinue
    if (Test-Path $partial) { Remove-Item $partial -Recurse -Force -ErrorAction SilentlyContinue }
}
