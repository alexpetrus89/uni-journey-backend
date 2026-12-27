<#
.SYNOPSIS
    Postgres restore drill: restores a pgBackRest backup into a throwaway container and measures
    how long it takes (the RTO you really have).

.DESCRIPTION
    Never touches the live database. The steps:

    1. a new empty volume, restored by pgBackRest from repo1 (default) or repo2 (-Repo 2, the
       encrypted off-site copy on Garage), to the end of the archive or to -Target;
    2. a throwaway Postgres on that volume, recovering the WAL from the same repository:
       - archive_mode=off (pgBackRest's --archive-mode=off): the copy must never push WAL into the
         real repository, or it would start a timeline that competes with the live database;
       - listen_addresses='' and no published port: reachable only through its own socket, so the
         backend can never connect to it by mistake;
       - repo1 read-only; with -Repo 2 only the off-site repository is mounted (as if the laptop's
         volume were lost) and the container joins the Compose network to reach s3-tls;
    3. checks: recovery finished, the key tables counted (as restore.ps1 does), -Assert true;
    4. the total time, a line for docs/runbooks/restore-drills.md, then everything is removed
       (-KeepRunning: the copy stays up, to copy data out of it after a human error).

    Needs the stack's volumes (start.ps1 -InfraOnly has run once); the live containers may be
    running or not.

.EXAMPLE
    .\docker\postgres\pgbackrest\drill.ps1                       # newest backup + every WAL, repo1
    .\docker\postgres\pgbackrest\drill.ps1 -Repo 2               # the same from the off-site copy
    .\docker\postgres\pgbackrest\drill.ps1 -Target "2026-12-25 21:00:00+01"
    .\docker\postgres\pgbackrest\drill.ps1 -Target "2026-12-25 21:00:00+01" -Assert "select count(*) = 1 from drill.probe"
    .\docker\postgres\pgbackrest\drill.ps1 -Target "2026-12-25 21:00:00+01" -KeepRunning   # copy data out of it
#>
[CmdletBinding()]
param(
    [ValidateSet(1, 2)] [int] $Repo = 1,
    # point in time, "YYYY-MM-DD HH:MM:SS[.mmm][+HH]" (no zone = local time of the container,
    # UTC: write +00 or +01 for Italian winter time); empty = replay every archived WAL
    [string] $Target,
    # a backup label (pgbackrest info) to start from instead of the newest one
    [string] $Set,
    # SQL that must return true on the restored database, e.g. a sentinel row of a PITR test
    [string] $Assert,
    [string] $Database = ($env:DB_NAME ? $env:DB_NAME : 'uni_journey'),
    # the bootstrap superuser of the live database (POSTGRES_USER of its first start)
    [string] $SuperUser = 'postgres',
    [ValidateRange(30, 7200)] [int] $RecoveryTimeoutSeconds = 900,
    # leave the restored copy running (to copy data out of it), with the commands to remove it
    [switch] $KeepRunning,
    # defaults: the names of docker/postgres/compose.yaml and docker/backup/compose.yaml
    [string] $Image = 'unijourney/postgres:18-pgbackrest',
    [string] $RepoVolume = 'postgres_pgbackrest_repo',
    [string] $OffsiteConfigVolume = 'backup_pgbackrest_offsite',
    [string] $Network = 'unijourney_default'
)

$ErrorActionPreference = 'Stop'
$conf = Join-Path $PSScriptRoot 'pgbackrest.conf'
$caCert = Join-Path $PSScriptRoot '..' '..' 'tls' 'ca.crt'
$stamp = Get-Date -Format 'yyyyMMddHHmmss'
$name = "unijourney-pg-drill-$stamp"
$volume = "pg_drill_$stamp"
$socket = '/tmp'
# pg1-path of pgbackrest.conf: the layout of the postgres:18 image (volume on /var/lib/postgresql,
# data in <major>/docker). A backup taken by an older major restores there too, with -Image of
# that major.
$pgData = '/var/lib/postgresql/18/docker'

function Invoke-Docker {
    docker @args
    if ($LASTEXITCODE -ne 0) { throw "docker $($args[0]) failed (exit $LASTEXITCODE)" }
}

function Invoke-Sql([string] $sql) {
    $out = docker exec -u postgres $name psql -h $socket -U $SuperUser -d $Database -X -A -t -v ON_ERROR_STOP=1 -c $sql
    if ($LASTEXITCODE -ne 0) { throw "query failed: $sql" }
    return ($out -join "`n").Trim()
}

if (-not (docker volume ls -q --filter "name=^$RepoVolume$") -and $Repo -eq 1) {
    throw "Volume $RepoVolume not found: start the stack once (.\start.ps1 -InfraOnly)."
}
if ($Repo -eq 2 -and -not (docker volume ls -q --filter "name=^$OffsiteConfigVolume$")) {
    throw "Volume $OffsiteConfigVolume not found: the off-site copy is not set up (docker\backup\setup-offsite.ps1)."
}

# Options shared by the restore and the recovering server. Locks and the async queue go to /tmp:
# the real spool volume belongs to the live database and stays untouched.
$common = @(
    '-u', 'postgres',
    '-e', 'PGBACKREST_STANZA=uni_journey',
    '-e', 'PGBACKREST_SPOOL_PATH=/tmp/pgbackrest',
    '-e', 'PGBACKREST_LOCK_PATH=/tmp/pgbackrest',
    '-e', 'PGBACKREST_ARCHIVE_ASYNC=n',
    '-v', "${conf}:/etc/pgbackrest/pgbackrest.conf:ro",
    '-v', "${volume}:/var/lib/postgresql"
)
if ($Repo -eq 1) {
    $common += @('--network', 'none', '-v', "${RepoVolume}:/var/lib/pgbackrest:ro")
} else {
    if (-not (Test-Path $caCert)) { throw "$caCert not found: run docker\tls\new-dev-certs.ps1." }
    $common += @('--network', $Network,
        '-v', "${OffsiteConfigVolume}:/etc/pgbackrest/conf.d:ro",
        '-v', "${caCert}:/etc/pgbackrest/tls/ca.crt:ro")
}

$restoreArgs = @("--repo=$Repo", '--archive-mode=off')
if ($Target) { $restoreArgs += @('--type=time', "--target=$Target", '--target-action=promote') }
if ($Set) { $restoreArgs += "--set=$Set" }

$clock = [Diagnostics.Stopwatch]::StartNew()
$result = 'FAILED'
try {
    Write-Host "Drill: repo$Repo, target $(if ($Target) { $Target } else { 'end of the archive' })$(if ($Set) { ", set $Set" })"
    Invoke-Docker volume create $volume | Out-Null
    # a new volume is owned by root: Postgres wants its data directory owned by postgres, mode 0700
    Invoke-Docker run --rm -u root -v "${volume}:/var/lib/postgresql" --entrypoint sh $Image -c `
        "install -d -o postgres -g postgres -m 700 $pgData && chown postgres:postgres /var/lib/postgresql"

    Write-Host 'Restoring the files ...'
    Invoke-Docker run --rm @common --entrypoint pgbackrest $Image @restoreArgs restore
    $restored = $clock.Elapsed

    Write-Host 'Starting the copy and replaying the WAL ...'
    Invoke-Docker run -d --name $name @common --entrypoint postgres $Image `
        -D $pgData -c "listen_addresses=" -c "unix_socket_directories=$socket" | Out-Null

    $deadline = (Get-Date).AddSeconds($RecoveryTimeoutSeconds)
    do {
        Start-Sleep -Seconds 2
        if (-not (docker ps -q --filter "name=^$name$")) {
            docker logs --tail 30 $name
            throw 'The restored server stopped (log above).'
        }
        docker exec -u postgres $name pg_isready -q -h $socket 2>$null
        $inRecovery = if ($LASTEXITCODE -eq 0) { Invoke-Sql 'select pg_is_in_recovery()' } else { 't' }
        if ((Get-Date) -gt $deadline) { throw "Recovery not finished after $RecoveryTimeoutSeconds s." }
    } while ($inRecovery -ne 'f')
    $ready = $clock.Elapsed

    Write-Host ''
    Write-Host 'Recovery log:'
    docker logs $name 2>&1 | Select-String -Pattern 'recovery stopping|redo done|selected new timeline|archive recovery complete|consistent recovery state' |
        ForEach-Object { "  $($_.Line)" }
    Write-Host ''
    if ((Invoke-Sql "select to_regclass('auth.users') is not null") -eq 't') {
        (Invoke-Sql @"
select 'accounts: ' || count(*) from auth.users
union all select 'students: ' || count(*) from people.students
union all select 'courses: ' || count(*) from academic.courses
union all select 'audit records: ' || count(*) from audit.audit_event
union all select 'newest audit record: ' || coalesce(max(occurred_at)::text, '-') from audit.audit_event
"@) -split "`n" | ForEach-Object { "  $_" }
    } else {
        Write-Host "  (no UniJourney tables in $Database)"
    }
    if ($Assert) {
        $answer = Invoke-Sql $Assert
        if ($answer -ne 't') { throw "Assertion not true (got '$answer'): $Assert" }
        Write-Host "  assertion true: $Assert"
    }
    $result = 'OK'
} finally {
    $clock.Stop()
    if ($KeepRunning -and $result -eq 'OK') {
        Write-Host ''
        Write-Host "The restored copy keeps running (socket only, no network):" -ForegroundColor Yellow
        Write-Host "  docker exec -it -u postgres $name psql -h $socket -U $SuperUser -d $Database"
        Write-Host "  docker exec -u postgres $name pg_dump -h $socket -U $SuperUser -d $Database -Fc -t <schema.table> -f /tmp/table.dump"
        Write-Host "  docker cp ${name}:/tmp/table.dump .   # then pg_restore it into the live database"
        Write-Host "Remove it when done: docker rm -f $name; docker volume rm $volume"
    } else {
        docker rm -f $name 2>&1 | Out-Null
        docker volume rm $volume 2>&1 | Out-Null
    }
}

$total = [int]$clock.Elapsed.TotalSeconds
Write-Host ''
Write-Host ("Drill {0}: files restored in {1:n0} s, database open in {2:n0} s (measured RTO, without the human part)." -f `
    $result, $restored.TotalSeconds, $ready.TotalSeconds) -ForegroundColor Green
Write-Host 'Line for docs/runbooks/restore-drills.md:'
Write-Host ("| {0} | pgBackRest drill.ps1 | repo{1} | {2} | {3} s | {4} | |" -f (Get-Date -Format 'yyyy-MM-dd'), $Repo,
    $(if ($Target) { $Target } elseif ($Set) { $Set } else { 'latest' }), $total, $result)
