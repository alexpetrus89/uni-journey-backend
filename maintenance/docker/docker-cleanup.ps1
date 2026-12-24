#Requires -RunAsAdministrator
<#
.SYNOPSIS
    Cleans up Docker Desktop (WSL 2 backend) and compacts its virtual disk, giving the freed space
    back to Windows.

.DESCRIPTION
    Docker Desktop keeps images, containers and volumes in one dynamically expanding virtual disk,
    docker_data.vhdx. The file grows when Linux writes to blocks it never used, and never shrinks
    by itself: what Linux frees stays inside the file (README.md in this folder, "Why the virtual
    disk only grows"). Giving that space back takes two steps, in this order:

      a. free it inside Linux    (prune what Docker no longer needs)
      b. compact the file        (drop the blocks that are now free, with the disk detached)

    The script:
      1. shows what uses space (images, containers, volumes)              - always
      2. prunes stopped containers, unused networks, build cache and
         dangling images                                                  - unless -ReportOnly
      3. optionally removes every unused image (-Aggressive), every
         unused volume (-PruneVolumes) or Loki's logs (-ResetLoki)
      4. stops Docker Desktop and WSL, so that nothing holds the file
      5. compacts docker_data.vhdx: Optimize-VHD when the Hyper-V module is
         installed (Windows Pro), diskpart otherwise (Windows Home too)
      6. starts Docker Desktop again and prints the size before and after

    Compaction removes only blocks that are free inside Linux: run it after fixing what keeps
    rewriting data (docker-disk-report.ps1 shows the churn), or the file grows back.

    Requires an elevated PowerShell 7 (Run as administrator): diskpart and Mount-VHD need it.
    Docker Desktop itself is started again WITHOUT elevation (through explorer.exe).

.EXAMPLE
    .\maintenance\docker\docker-cleanup.ps1 -ReportOnly
    Only shows what is using space, changes nothing (docker-disk-report.ps1 does more, without admin).

.EXAMPLE
    .\maintenance\docker\docker-cleanup.ps1
    Safe cleanup + compaction: stopped containers, unused networks, build cache, dangling images.

.EXAMPLE
    .\maintenance\docker\docker-cleanup.ps1 -ResetLoki -Aggressive
    Also wipes Loki's logs and removes every image not used by a container.
#>
[CmdletBinding()]
param(
    # Remove ALL images not used by at least one container, not only the dangling ones (untagged
    # layers left by rebuilds). They are downloaded again at the next `compose up`.
    [switch]$Aggressive,

    # Remove ALL unused volumes, named ones included. Careful: a volume is "unused" when no
    # container, running or stopped, refers to it. The Kafka cluster's volumes (kafka_ha_*) while
    # running the single node, or the data of a project whose containers were removed, would go:
    # data in them is lost for good.
    [switch]$PruneVolumes,

    # Wipe the content of the Loki data volume: the log history is lost, Loki starts empty.
    [switch]$ResetLoki,
    [string]$LokiContainer = 'unijourney-loki',
    [string]$LokiVolume    = 'observability_loki_data',

    # Only print the space report, change nothing
    [switch]$ReportOnly,

    # Prune but do not stop Docker nor compact the disk
    [switch]$SkipCompact,
    # Leave Docker Desktop stopped after the compaction
    [switch]$NoRestart,

    # The virtual disk, when it is not in one of the default places (Get-DockerVhdx)
    [string]$VhdxPath,
    [int]$StartupTimeoutSec = 240
)

# Native commands (docker, wsl, diskpart) write progress to stderr: with 'Stop' PowerShell would
# treat that as an error. Their exit code ($LASTEXITCODE) is checked instead.
$ErrorActionPreference = 'Continue'

# ---------------------------------------------------------------- helpers

function Write-Step([string]$msg) { Write-Host "`n==> $msg" -ForegroundColor Cyan }
function Write-Warn([string]$msg) { Write-Host "    $msg" -ForegroundColor Yellow }

function Format-Size([long]$bytes) {
    if ($bytes -ge 1GB) { return '{0:N2} GB' -f ($bytes / 1GB) }
    if ($bytes -ge 1MB) { return '{0:N2} MB' -f ($bytes / 1MB) }
    return '{0:N0} KB' -f ($bytes / 1KB)
}

# "9.845GB" -> bytes, only to sort the lists below (Docker prints decimal units, read here as
# binary: close enough for an order).
function ConvertTo-Bytes([string]$s) {
    if ($s -match '^\s*([\d\.]+)\s*([kKMGT]?B)\s*$') {
        $n = [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture)
        switch ($Matches[2].ToUpper()) {
            'B'  { return [long]$n }
            'KB' { return [long]($n * 1KB) }
            'MB' { return [long]($n * 1MB) }
            'GB' { return [long]($n * 1GB) }
            'TB' { return [long]($n * 1TB) }
        }
    }
    return 0
}

# Where Docker Desktop keeps its disk: docker_data.vhdx in current versions, ext4.vhdx (the old
# docker-desktop-data distribution) in older ones.
function Get-DockerVhdx {
    if ($VhdxPath) {
        if (Test-Path $VhdxPath) { return $VhdxPath }
        throw "VHDX not found: $VhdxPath"
    }
    $base = Join-Path $env:LOCALAPPDATA 'Docker\wsl'
    foreach ($p in @("$base\disk\docker_data.vhdx", "$base\data\ext4.vhdx")) {
        if (Test-Path $p) { return $p }
    }
    throw "Docker VHDX not found under $base. Pass -VhdxPath explicitly."
}

function Test-DockerRunning {
    docker info *> $null
    return ($LASTEXITCODE -eq 0)
}

function Start-DockerDesktop {
    if (Test-DockerRunning) { return }
    Write-Host '    Starting Docker Desktop...'
    docker desktop start *> $null
    if ($LASTEXITCODE -ne 0) {
        $exe = Join-Path $env:ProgramFiles 'Docker\Docker\Docker Desktop.exe'
        # Through explorer.exe, so that Docker Desktop does NOT inherit this elevated session:
        # running it as administrator would leave files and sockets owned by the admin token.
        Start-Process explorer.exe -ArgumentList "`"$exe`""
    }
    $sw = [Diagnostics.Stopwatch]::StartNew()
    while (-not (Test-DockerRunning)) {
        if ($sw.Elapsed.TotalSeconds -gt $StartupTimeoutSec) {
            throw "Docker did not become ready within $StartupTimeoutSec seconds."
        }
        Start-Sleep -Seconds 3
    }
    Write-Host '    Docker is up.'
}

# The .vhdx can be compacted only when nothing has it open: Docker Desktop's processes AND the WSL
# virtual machine that mounts it. `wsl --shutdown` stops every WSL distribution, not only Docker's.
function Stop-DockerDesktop {
    Write-Host '    Stopping Docker Desktop...'
    docker desktop stop *> $null
    if ($LASTEXITCODE -ne 0) {
        Get-Process 'Docker Desktop', 'com.docker.backend', 'com.docker.build', 'com.docker.proxy' -ErrorAction SilentlyContinue |
            Stop-Process -Force -ErrorAction SilentlyContinue
    }
    Start-Sleep -Seconds 3
    Write-Host '    Shutting down WSL...'
    wsl --shutdown
    Start-Sleep -Seconds 3
}

# Waits until the file can be opened exclusively (FileShare None): proof that no process holds it.
function Wait-FileUnlocked([string]$path, [int]$timeoutSec = 90) {
    $sw = [Diagnostics.Stopwatch]::StartNew()
    while ($true) {
        try {
            $fs = [IO.File]::Open($path, 'Open', 'ReadWrite', 'None')
            $fs.Close()
            return
        } catch {
            if ($sw.Elapsed.TotalSeconds -gt $timeoutSec) {
                throw "VHDX is still locked after $timeoutSec s: $path. Close Docker Desktop manually and retry."
            }
            Start-Sleep -Seconds 2
        }
    }
}

# diskpart reads its commands from a file (/s): written to %TEMP%, removed afterwards.
function Invoke-Diskpart([string]$script) {
    $tmp = Join-Path $env:TEMP "diskpart-$([guid]::NewGuid()).txt"
    Set-Content -Path $tmp -Value $script -Encoding ASCII
    try { diskpart /s $tmp } finally { Remove-Item $tmp -ErrorAction SilentlyContinue }
}

# Both tools attach the disk READ-ONLY (Linux's ext4 inside is never modified) and drop from the
# file the blocks that are unused: those never written and, with -Mode Full / compact vdisk, those
# that ext4 has trimmed. Optimize-VHD is the Hyper-V cmdlet (Windows Pro, Hyper-V module
# installed); diskpart is on every edition.
function Compress-Vhdx([string]$path) {
    if (Get-Command Optimize-VHD -ErrorAction SilentlyContinue) {
        Write-Host '    Using Optimize-VHD (Hyper-V)...'
        Mount-VHD -Path $path -ReadOnly -ErrorAction Stop
        try     { Optimize-VHD -Path $path -Mode Full -ErrorAction Stop }
        finally { Dismount-VHD -Path $path -ErrorAction SilentlyContinue }
    } else {
        Write-Host '    Using diskpart (this can take a while, do not close the window)...'
        try {
            Invoke-Diskpart @"
select vdisk file="$path"
attach vdisk readonly
compact vdisk
detach vdisk
exit
"@
        } finally {
            # make sure the disk is detached even if compact failed: an attached .vhdx would keep
            # Docker Desktop from starting
            Invoke-Diskpart @"
select vdisk file="$path"
detach vdisk
exit
"@ | Out-Null
        }
    }
}

# What uses space now: Docker's own summary, then the largest volumes and the largest writable
# layers of containers (what a container wrote outside its volumes).
function Show-SpaceReport {
    docker system df

    Write-Host "`n    Top volumes:" -ForegroundColor Gray
    $json = docker system df -v --format '{{json .Volumes}}' 2>$null
    if ($LASTEXITCODE -eq 0 -and $json) {
        try {
            $json | ConvertFrom-Json |
                Sort-Object { ConvertTo-Bytes $_.Size } -Descending |
                Select-Object -First 8 Name, Size, Links |
                Format-Table -AutoSize | Out-String | Write-Host
        } catch { Write-Warn 'Could not parse volume list.' }
    }

    Write-Host '    Top containers (writable layer):' -ForegroundColor Gray
    docker ps -a --size --format '{{.Names}}|{{.Size}}|{{.Status}}' |
        ForEach-Object {
            $n, $s, $st = $_ -split '\|'
            [pscustomobject]@{
                Name   = $n
                Size   = ($s -split ' ')[0]
                Bytes  = ConvertTo-Bytes (($s -split ' ')[0])
                Status = $st
            }
        } |
        Sort-Object Bytes -Descending |
        Select-Object -First 8 Name, Size, Status |
        Format-Table -AutoSize | Out-String | Write-Host
}

# ---------------------------------------------------------------- main

$vhdx       = Get-DockerVhdx
$sizeBefore = (Get-Item $vhdx).Length
Write-Host "VHDX: $vhdx"
Write-Host "Size before: $(Format-Size $sizeBefore)" -ForegroundColor White

Write-Step 'Making sure Docker is running'
Start-DockerDesktop

Write-Step 'Space report (before)'
Show-SpaceReport

if ($ReportOnly) { return }

# a. Free space inside Linux. Safe: nothing here holds data. Stopped containers include the
#    one-shot Vault agents (unijourney-*-secrets, "Exited (0)"): the next `compose up` recreates them.
Write-Step 'Pruning stopped containers, unused networks, build cache'
docker container prune -f
docker network prune -f
docker builder prune -a -f

if ($Aggressive) {
    Write-Step 'Removing ALL images not used by a container'
    docker image prune -a -f
} else {
    Write-Step 'Removing dangling images'
    docker image prune -f
}

if ($PruneVolumes) {
    Write-Step 'Removing ALL unused volumes (named included)'
    Write-Warn 'Only volumes not attached to any container are removed.'
    docker volume prune -a -f
}

# Loki's volume emptied from a throwaway container (Loki itself is distroless: no shell inside),
# with Loki stopped so that it does not write while its files go.
if ($ResetLoki) {
    Write-Step "Wiping Loki volume '$LokiVolume'"
    docker volume inspect $LokiVolume *> $null
    if ($LASTEXITCODE -ne 0) {
        Write-Warn "Volume '$LokiVolume' not found, skipping."
    } else {
        docker stop $LokiContainer *> $null
        # the three globs: normal files, hidden files, and names starting with two dots
        docker run --rm -v "${LokiVolume}:/data" alpine sh -c 'rm -rf /data/* /data/.[!.]* /data/..?*'
        if ($LASTEXITCODE -eq 0) { Write-Host '    Loki data wiped.' } else { Write-Warn 'Wipe failed.' }
        docker start $LokiContainer *> $null
    }
}

Write-Step 'Space report (after prune)'
docker system df

# b. Give the freed blocks back to Windows.
if (-not $SkipCompact) {
    Write-Step 'Stopping Docker and WSL'
    Stop-DockerDesktop
    Wait-FileUnlocked $vhdx

    Write-Step 'Compacting VHDX'
    Compress-Vhdx $vhdx

    if (-not $NoRestart) {
        Write-Step 'Restarting Docker Desktop'
        Start-DockerDesktop
    }
}

$sizeAfter = (Get-Item $vhdx).Length
Write-Host ''
Write-Host "Size before : $(Format-Size $sizeBefore)"
Write-Host "Size after  : $(Format-Size $sizeAfter)"
Write-Host "Reclaimed   : $(Format-Size ($sizeBefore - $sizeAfter))" -ForegroundColor Green
