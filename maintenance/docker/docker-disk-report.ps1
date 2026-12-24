#Requires -Version 7
<#
.SYNOPSIS
    Read-only report on the disk space used by Docker Desktop: what the virtual disk weighs on
    Windows, what Docker really uses inside it, and who uses it.

.DESCRIPTION
    Docker Desktop (WSL 2 backend) keeps images, containers and volumes inside one virtual disk,
    docker_data.vhdx. The file grows when Linux writes to it but does not shrink when Linux frees
    space: the freed blocks stay inside the file until it is compacted. So two numbers matter:

      1. the size of the .vhdx on Windows    (what the disk of the PC loses)
      2. what Docker says it uses            (images + containers + volumes + build cache)

    The difference is "churn": space written and freed again (logs rewritten by Loki's compactor,
    Prometheus blocks, deleted images...). A large difference means that something rewrites a lot,
    not that Docker holds a lot: the fix is at the source, and compacting the disk then gives the
    space back once.

    Sections:
      - Virtual disk       size of every .vhdx under %LOCALAPPDATA%\Docker\wsl
      - Docker usage       `docker system df`: images, containers, volumes, build cache
      - Churn estimate     .vhdx size minus Docker usage
      - Largest volumes    the volumes sorted by size, with how many containers use them
      - Loki top streams   (-Loki) which service and level sent the most log bytes to Loki in the
                           last -Hours hours: the usual suspect when the volume of Loki grows

    It changes nothing: no prune, no compaction, no restart. Safe to run while the stack runs.

.PARAMETER Top
    How many volumes (and Loki streams) to list. Default 10.

.PARAMETER Loki
    Also asks Loki (through the nginx container, which is on its network) how many bytes each
    stream received. Needs the observability profile running.

.PARAMETER Hours
    The window of the Loki query, in hours. Default 24.

.EXAMPLE
    .\maintenance\docker\docker-disk-report.ps1
.EXAMPLE
    .\maintenance\docker\docker-disk-report.ps1 -Loki -Hours 6
#>
[CmdletBinding()]
param(
    [ValidateRange(1, 100)] [int] $Top = 10,
    [switch] $Loki,
    [ValidateRange(1, 720)] [int] $Hours = 24
)

$ErrorActionPreference = 'Stop'

function ConvertTo-Bytes([string] $Size) {
    # Docker prints sizes in decimal units ("9.845GB", "172kB", "0B"): 1 GB = 1000^3 bytes.
    if ($Size -notmatch '^\s*([\d.]+)\s*([kMGTP]?B)') { return 0 }
    $factor = @{ B = 1; kB = 1e3; MB = 1e6; GB = 1e9; TB = 1e12; PB = 1e15 }[$Matches[2]]
    return [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture) * $factor
}

function Format-GB([double] $Bytes) {
    return [math]::Round($Bytes / 1GB, 1)
}

function Write-Section([string] $Title) {
    Write-Host ''
    Write-Host "==> $Title" -ForegroundColor Cyan
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw 'docker was not found on PATH.'
}
& docker info --format '{{.ServerVersion}}' *> $null
if ($LASTEXITCODE -ne 0) {
    throw 'Docker is not running: start Docker Desktop first.'
}

# --- 1. The virtual disk, as Windows sees it -----------------------------------------------------
Write-Section 'Virtual disk (.vhdx) on Windows'
$wslDir = Join-Path $env:LOCALAPPDATA 'Docker\wsl'
$disks = @(Get-ChildItem $wslDir -Recurse -Filter *.vhdx -ErrorAction SilentlyContinue)
if ($disks.Count -eq 0) {
    Write-Host "No .vhdx under $wslDir (Docker Desktop with the WSL 2 backend keeps it there)."
}
else {
    $disks | Select-Object FullName, @{ n = 'GB'; e = { Format-GB $_.Length } } | Format-Table -AutoSize | Out-String -Width 4096 | Write-Host
}
$vhdxBytes = ($disks | Measure-Object Length -Sum).Sum

# --- 2. What Docker says it uses ----------------------------------------------------------------
Write-Section 'Docker usage (docker system df)'
$usage = @(& docker system df --format '{{json .}}' | ConvertFrom-Json)
$usage | Select-Object Type, TotalCount, Active, Size, Reclaimable | Format-Table -AutoSize | Out-String -Width 4096 | Write-Host
$usedBytes = ($usage | ForEach-Object { ConvertTo-Bytes $_.Size } | Measure-Object -Sum).Sum

# --- 3. Churn: space freed inside Linux but still held by the .vhdx -------------------------------
Write-Section 'Churn estimate'
if ($vhdxBytes) {
    $churn = [math]::Max([double]0, [double]$vhdxBytes - $usedBytes)
    Write-Host ("Virtual disk {0} GB - used by Docker {1} GB = about {2} GB freed but not given back to Windows" -f `
        (Format-GB $vhdxBytes), (Format-GB $usedBytes), (Format-GB $churn))
    if ($churn -gt 2 * $usedBytes) {
        Write-Host 'Most of the file is churn: find what rewrites a lot (see -Loki), fix it, then compact the disk once.' -ForegroundColor Yellow
    }
}
else {
    Write-Host "Used by Docker: $(Format-GB $usedBytes) GB (no .vhdx found to compare with)."
}

# --- 4. The largest volumes ----------------------------------------------------------------------
Write-Section "Largest volumes (top $Top)"
$volumes = (& docker system df -v --format json | ConvertFrom-Json).Volumes
$volumes |
    Sort-Object { ConvertTo-Bytes $_.Size } -Descending |
    Select-Object -First $Top Name, Size, @{ n = 'Containers'; e = { $_.Links } } |
    Format-Table -AutoSize | Out-String -Width 4096 | Write-Host
Write-Host 'Containers = 0: no container uses the volume (a candidate for removal, after checking what it holds).'

# --- 5. Optional: who sends the most logs to Loki --------------------------------------------------
if ($Loki) {
    Write-Section "Loki top streams, last $Hours h"
    # Loki has no published port: the query runs from the nginx container, which shares its network.
    # /loki/api/v1/index/volume sums the bytes received per label set, from the index only (cheap).
    $start = "$([DateTimeOffset]::UtcNow.AddHours(-$Hours).ToUnixTimeSeconds())000000000"
    $query = [uri]::EscapeDataString('{service_name=~".+"}')
    $url = "http://loki:3100/loki/api/v1/index/volume?query=$query&targetLabels=service_name,level&limit=$Top&start=$start"
    $raw = & docker exec unijourney-nginx wget -qO- $url 2>$null
    if ($LASTEXITCODE -ne 0 -or -not $raw) {
        Write-Host 'Loki did not answer: is the observability profile running (unijourney-loki, unijourney-nginx)?'
    }
    else {
        ($raw | ConvertFrom-Json).data.result |
            Select-Object @{ n = 'MB'; e = { [math]::Round([double]$_.value[1] / 1MB, 1) } },
                          @{ n = 'Stream'; e = { $_.metric | ConvertTo-Json -Compress } } |
            Sort-Object MB -Descending |
            Format-Table -AutoSize | Out-String -Width 4096 | Write-Host
        Write-Host 'GBs a day from one service, far more than its log files hold, means lines read and stored again.'
    }
}

Write-Host ''
Write-Host 'Nothing was changed. To give the churn back to Windows: stop Docker Desktop and compact the .vhdx (README.md in this folder).'
