<#
.SYNOPSIS
    Restores a UniJourney database backup, or checks that a backup can be restored.

.DESCRIPTION
    Runs pg_restore inside the unijourney-postgres-backup container, which already holds the dumps
    (./backups/postgres) and the superuser credentials (Vault-rendered volume, never on the host).

    Default: restore TEST. The dump goes into a scratch database, a few key tables are counted,
    then the scratch database is dropped. Run it regularly: a backup that was never restored is
    not a backup.

    -IntoLiveDatabase: replaces the contents of the live database. Stop the backend first.

.EXAMPLE
    .\docker\postgres\restore.ps1                                   # test the newest dump
    .\docker\postgres\restore.ps1 -File uni_journey-20261207T020000Z.dump
    .\docker\postgres\restore.ps1 -File uni_journey-20261207T020000Z.dump -IntoLiveDatabase
#>
param(
    [string]$File,
    [switch]$IntoLiveDatabase
)

$ErrorActionPreference = "Stop"
$container = "unijourney-postgres-backup"
$database = if ($env:DB_NAME) { $env:DB_NAME } else { "uni_journey" }

function Invoke-InBackupContainer([string]$script) {
    docker exec -e PGHOST=postgres $container sh -c "export PGUSER=`$(cat /run/secrets/postgres/username) PGPASSWORD=`$(cat /run/secrets/postgres/password); $script"
    if ($LASTEXITCODE -ne 0) { throw "Command failed in $container (exit $LASTEXITCODE)" }
}

if (-not (docker ps --filter "name=^$container$" --format '{{.Names}}')) {
    throw "$container is not running: start the stack first (.\start.ps1 -InfraOnly)."
}

if (-not $File) {
    $File = (docker exec $container sh -c "ls -1t /backups/$database-*.dump 2>/dev/null | head -1 | xargs -r basename").Trim()
    if (-not $File) { throw "No backup found in ./backups/postgres." }
}
Write-Host "Backup: $File"

if (-not $IntoLiveDatabase) {
    $scratch = "${database}_restore_check"
    Write-Host "Restoring into the scratch database $scratch ..."
    Invoke-InBackupContainer "dropdb --if-exists $scratch && createdb $scratch && pg_restore --no-owner --exit-on-error --dbname=$scratch /backups/$File"
    Invoke-InBackupContainer "psql --dbname=$scratch --no-align --tuples-only --command=""select 'accounts: ' || count(*) from auth.users union all select 'students: ' || count(*) from people.students union all select 'courses: ' || count(*) from academic.courses union all select 'audit records: ' || count(*) from audit.audit_event"""
    Invoke-InBackupContainer "dropdb $scratch"
    Write-Host "Restore test passed: the backup is complete and readable."
    exit 0
}

Write-Host ""
Write-Host "This REPLACES every table of '$database' with the contents of $File." -ForegroundColor Yellow
Write-Host "Stop the backend first. Type RESTORE to continue."
if ((Read-Host "Confirm") -ne "RESTORE") { Write-Host "Cancelled."; exit 1 }

Invoke-InBackupContainer "pg_restore --clean --if-exists --exit-on-error --dbname=$database /backups/$File"
Write-Host "Restored $File into $database. Start the backend again."
