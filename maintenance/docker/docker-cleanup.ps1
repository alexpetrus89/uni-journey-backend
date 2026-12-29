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

      a. free it inside Linux    (prune what Docker no longer needs, then trim: ext4 tells the disk
                                  which blocks hold nothing any more)
      b. compact the file        (drop the blocks that are now free, with the disk detached)

    The script:
      1. shows what uses space (images, containers, volumes)              - always
      2. removes stray stopped containers, stray networks, build cache and
         dangling images                                                  - unless -ReportOnly
         The Compose stack and the k3d cluster are never touched, stopped or not: they take turns
         on this PC, so one of the two is always stopped.
      3. optionally removes every unused image (-Aggressive), every
         unused volume (-PruneVolumes, after a confirmation) or Loki's logs (-ResetLoki)
      4. trims the file system, so that the compaction finds the freed blocks
      5. stops Docker Desktop and WSL, so that nothing holds the file
      6. compacts docker_data.vhdx: Optimize-VHD when the Hyper-V module is
         installed (Windows Pro), diskpart otherwise (Windows Home too)
      7. starts Docker Desktop again and prints the size before and after

    Compaction removes only blocks that are free inside Linux: run it after fixing what keeps
    rewriting data (docker-disk-report.ps1 shows the churn), or the file grows back.

    Requires an elevated PowerShell 7 (Run as administrator): diskpart and Mount-VHD need it.
    Docker Desktop itself is started again WITHOUT elevation (through explorer.exe).

.EXAMPLE
    .\maintenance\docker\docker-cleanup.ps1 -ReportOnly
    Only shows what is using space, changes nothing (docker-disk-report.ps1 does more, without admin).

.EXAMPLE
    .\maintenance\docker\docker-cleanup.ps1
    Safe cleanup + compaction: stray containers and networks, build cache, dangling images.

.EXAMPLE
    .\maintenance\docker\docker-cleanup.ps1 -ResetLoki -Aggressive
    Also wipes Loki's logs and removes every image not used by a container.
#>
[CmdletBinding()]
param(
    # Remove ALL images not used by at least one container, not only the dangling ones (untagged
    # layers left by rebuilds). They are downloaded again at the next `compose up`.
    [switch]$Aggressive,

    # Remove ALL unused volumes, named ones included: they are listed first, and go only after typing
    # DELETE. Careful: a volume is "unused" when no container, running or stopped, refers to it. After
    # a `docker compose down` that is every volume of the stack, the database and its backups included.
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

# Stopped containers and unused networks that belong to nobody. Not `docker container prune`: the
# Compose stack and the k3d cluster take turns, and a prune while one is stopped deletes its
# containers (for k3d that is the whole cluster) or the network they need to start again.
# Filtered here and not with two `--filter label!=...`: Docker removes what matches EITHER of them,
# i.e. everything.
function Remove-Strays {
    $format = '{{.ID}}|{{.Label "com.docker.compose.project"}}|{{.Label "app"}}'
    $isStray = { $id, $project, $app = $_ -split '\|'; $id -and -not $project -and $app -ne 'k3d' }

    $containers = @(docker ps -a --filter status=exited --filter status=created --filter status=dead --format $format |
        Where-Object $isStray | ForEach-Object { ($_ -split '\|')[0] })
    if ($containers) { docker rm $containers }

    $networks = @(docker network ls --filter type=custom --filter dangling=true --format $format |
        Where-Object $isStray | ForEach-Object { ($_ -split '\|')[0] })
    if ($networks) { docker network rm $networks }

    Write-Host "    $($containers.Count) containers and $($networks.Count) networks removed."
}

# Tells the virtual disk which blocks ext4 has freed (FITRIM): the compaction cannot see inside ext4 and
# drops only those. The data disk is mounted without "discard", so what was pruned a moment ago may
# not have been trimmed yet. The throwaway volume is just a way in: trimming any mount point trims
# its whole file system.
function Invoke-Trim {
    docker run --rm --privileged -v /trim alpine:3.25 fstrim -v /trim
    if ($LASTEXITCODE -ne 0) { Write-Warn 'Trim failed: the compaction may give back much less.' }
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

# a. Free space inside Linux. Safe: nothing here holds data.
Write-Step 'Removing stray containers and networks, build cache'
Remove-Strays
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
    $unused = @(docker volume ls --filter dangling=true --format '{{.Name}}')
    if (-not $unused) {
        Write-Host '    No unused volume.'
    } else {
        $unused | ForEach-Object { Write-Host "    $_" }
        Write-Warn "The data in these $($unused.Count) volumes is lost for good."
        if ((Read-Host '    Type DELETE to remove them') -ceq 'DELETE') {
            docker volume rm $unused
        } else {
            Write-Host '    Kept.'
        }
    }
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
    Write-Step 'Trimming the file system'
    Invoke-Trim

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
