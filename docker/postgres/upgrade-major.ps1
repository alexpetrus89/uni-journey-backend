<#
.SYNOPSIS
    Moves the local database to a new PostgreSQL major version (16 -> 18) by dump and restore,
    onto a new volume. The old volume is never written: it stays as the way back.

.DESCRIPTION
    A major version changes the on-disk format of the system catalogs, so the new server cannot
    open the old data directory (nor replay its WAL). This script takes the logical route:

    1. checks: the old server runs, the new image exists, the new volume does not, no session
       other than the script's own (stop the backend first; -Force to go on anyway);
    2. from the OLD server, over its Unix socket, with the NEW pg_dump (a newer pg_dump reads an
       older server, never the opposite):
       - pg_dumpall --globals-only, used only to carry vault_admin's SCRAM verifier: Vault rotated
         that password and nobody else knows it. The file holds password verifiers, so it lives
         only in a throwaway Docker volume and is deleted once used;
       - pg_dump -Fc of the database;
       - a fingerprint: exact row count of every table, roles and memberships (Vault's v-... users
         left out: they are not carried over), role settings, object owners, Flyway history;
    3. stops postgres, pgbackrest and postgres-backup and starts the new postgres from the current
       compose file (new image, new empty volume: initdb with data checksums, then the init
       scripts that create uni_journey_owner and vault_admin);
    4. restores the database settings, vault_admin's verifier and the dump (pg_restore
       --exit-on-error), then vacuumdb --analyze-in-stages (a dump carries no planner statistics);
    5. takes the fingerprint again and compares it line by line: any difference stops here;
    6. pgbackrest stanza-upgrade: the stanza now describes the new major and system identifier,
       so archive-push accepts the WAL waiting in pg_wal. Done only after the comparison: from
       here the old server's WAL is refused, and the way back needs one more stanza-upgrade;
    7. a full backup on repo1 (and on repo2 when the off-site copy is configured) and pgbackrest
       check, then starts pgbackrest and postgres-backup.

    The backend is not started: revoking the old Vault leases and starting it are the next steps,
    printed at the end (docs/runbooks/postgres-major-upgrade.md).

    Way back, as long as the backend has not written to the new server: stop postgres, check out
    the previous branch and start the stack again: it mounts the old volume, untouched.

.EXAMPLE
    .\docker\postgres\upgrade-major.ps1
#>
[CmdletBinding()]
param(
    [int] $TargetMajor = 18,
    [string] $Image = 'unijourney/postgres:18-pgbackrest',
    # the volume the compose file mounts for the new major; it must not exist yet
    [string] $NewVolume = 'postgres_postgres18_data',
    [string] $Database = ($env:DB_NAME ? $env:DB_NAME : 'uni_journey'),
    [string] $Container = 'unijourney-postgres',
    [string] $Network = 'unijourney_default',
    # how to reach the stack's compose project (run from the repository root)
    [string[]] $Compose = @('-f', 'docker/compose.yaml'),
    [ValidateRange(30, 1800)] [int] $TimeoutSeconds = 300,
    # go on although other sessions are connected to the old server
    [switch] $Force
)

$ErrorActionPreference = 'Stop'
$stamp = Get-Date -Format 'yyyyMMddHHmmss'
$work = "pg_upgrade_$stamp"

function Invoke-Docker {
    docker @args
    if ($LASTEXITCODE -ne 0) { throw "docker $($args[0]) failed (exit $LASTEXITCODE)" }
}

function Invoke-Compose {
    docker compose @Compose @args
    if ($LASTEXITCODE -ne 0) { throw "docker compose $($args[0]) failed (exit $LASTEXITCODE)" }
}

# Runs a shell script in a throwaway container of the NEW image that shares the volumes of the
# database container (Unix socket, bootstrap credentials rendered by Vault, pgBackRest config and
# repository) plus the work volume on /upgrade. The socket's pg_hba rule is `local trust`: no
# password travels; the superuser's name is read from the Vault-rendered file.
function Invoke-Helper([string] $script, [switch] $Root) {
    $user = if ($Root) { 'root' } else { 'postgres' }
    # On Windows git checks this file out with CRLF line ends: the here-strings would hand sh a
    # trailing \r on every line (pg_dumpall refuses "/upgrade/globals.sql\r")
    $script = $script -replace "`r", ''
    $prelude = 'set -eu; export PGHOST=/var/run/postgresql PGUSER="$(cat /run/secrets/postgres/username)" ' +
        "PGDATABASE='$Database' PGBACKREST_STANZA=uni_journey PGBACKREST_PG1_USER=`"`$(cat /run/secrets/postgres/username)`"; "
    $out = docker run --rm -u $user --network $Network --volumes-from $Container -v "${work}:/upgrade" `
        --entrypoint sh $Image -c ($prelude + $script)
    if ($LASTEXITCODE -ne 0) { throw "step failed (exit $LASTEXITCODE): $(($script -split "`n")[0]) ..." }
    return $out
}

function Wait-Healthy([string] $name) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((docker inspect -f '{{.State.Health.Status}}' $name 2>$null) -ne 'healthy') {
        if ((Get-Date) -gt $deadline) {
            docker logs --tail 40 $name
            throw "$name not healthy after $TimeoutSeconds s (log above)."
        }
        Start-Sleep -Seconds 2
    }
}

function Write-Step([string] $text) { Write-Host "`n== $text" -ForegroundColor Cyan }

# The fingerprint compared before and after. Each query returns sorted lines, so a plain line
# comparison finds any difference. Exact counts (count(*)), not the planner's estimates.
$fingerprint = @'
psql -X -A -t -v ON_ERROR_STOP=1 -F ' | ' <<'SQL'
\echo '-- rows per table'
select format('%I.%I', n.nspname, c.relname),
       (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from %I.%I', n.nspname, c.relname), false, true, '')))[1]::text
from pg_class c join pg_namespace n on n.oid = c.relnamespace
where c.relkind in ('r', 'p') and n.nspname not in ('pg_catalog', 'information_schema') and n.nspname not like 'pg\_toast%'
order by 1;
\echo '-- roles (Vault dynamic users left out)'
select rolname, rolsuper, rolcanlogin, rolcreaterole, rolcreatedb, rolinherit, rolbypassrls
from pg_roles where rolname !~ '^(pg_|v-)' order by 1;
\echo '-- memberships'
select r.rolname, m.rolname, a.admin_option, a.inherit_option, a.set_option
from pg_auth_members a join pg_roles r on r.oid = a.roleid join pg_roles m on m.oid = a.member
where r.rolname !~ '^(pg_|v-)' and m.rolname !~ '^(pg_|v-)' order by 1, 2;
\echo '-- role and database settings'
select coalesce(r.rolname, '*'), coalesce(d.datname, '*'), array_to_string(s.setconfig, ',')
from pg_db_role_setting s left join pg_roles r on r.oid = s.setrole left join pg_database d on d.oid = s.setdatabase
where r.rolname is null or r.rolname !~ '^v-' order by 1, 2;
\echo '-- owners (extension members left out: an extension may bring other functions on another major)'
select 'schema'::text, pg_get_userbyid(nspowner), count(*) from pg_namespace
where nspname not like 'pg\_%' and nspname <> 'information_schema' group by 2
union all
select 'relkind ' || c.relkind::text, pg_get_userbyid(c.relowner), count(*)
from pg_class c join pg_namespace n on n.oid = c.relnamespace
where n.nspname not like 'pg\_%' and n.nspname <> 'information_schema'
  and not exists (select 1 from pg_depend d where d.classid = 'pg_class'::regclass and d.objid = c.oid and d.deptype = 'e')
group by 1, 2
union all
select 'function', pg_get_userbyid(p.proowner), count(*)
from pg_proc p join pg_namespace n on n.oid = p.pronamespace
where n.nspname not like 'pg\_%' and n.nspname <> 'information_schema'
  and not exists (select 1 from pg_depend d where d.classid = 'pg_proc'::regclass and d.objid = p.oid and d.deptype = 'e')
group by 2
order by 1, 2;
\echo '-- extensions'
select extname from pg_extension order by 1;
SQL
flyway=$(psql -X -A -t -c "select format('%I.%I', schemaname, tablename) from pg_tables where tablename = 'flyway_schema_history' limit 1")
echo '-- flyway history'
if [ -n "$flyway" ]; then
  psql -X -A -t -F ' | ' -c "select installed_rank, version, description, checksum, success from $flyway order by installed_rank"
fi
'@

$switched = $false
$stanzaUpgraded = $false
try {
    Write-Step 'Checks'
    if (-not (docker ps -q --filter "name=^$Container$")) { throw "$Container is not running: start the old stack first (.\start.ps1 -InfraOnly)." }
    if (-not (docker image ls -q $Image)) {
        throw "Image $Image not found: build it with docker compose $($Compose -join ' ') build postgres"
    }
    if (docker volume ls -q --filter "name=^$NewVolume$") {
        throw "Volume $NewVolume already exists: an earlier run got past the switch. See docs/runbooks/postgres-major-upgrade.md."
    }
    Invoke-Docker volume create $work | Out-Null
    # the work volume is root-owned when new: hand it to postgres
    Invoke-Helper 'chown postgres:postgres /upgrade && chmod 700 /upgrade' -Root | Out-Null

    $old = Invoke-Helper 'psql -X -A -t -c "show server_version_num"'
    $oldMajor = [int][math]::Floor([int]($old | Select-Object -Last 1) / 10000)
    if ($oldMajor -ge $TargetMajor) { throw "The server already runs PostgreSQL $oldMajor." }
    Write-Host "  old server: PostgreSQL $oldMajor, target: $TargetMajor"

    # Not counted: the superuser's own sessions (pgbackrest, pg_dump of postgres-backup), which stop
    # with their containers, and vault_admin's: Vault keeps an idle connection open for its database
    # engine, and the v-... users it may create meanwhile are not carried over anyway
    $sessions = @(Invoke-Helper "psql -X -A -t -F ' ' -c `"select usename, coalesce(nullif(application_name, ''), '-'), client_addr from pg_stat_activity where backend_type = 'client backend' and pid <> pg_backend_pid() and usename not in (current_user, 'vault_admin')`"")
    if ($sessions.Count -gt 0) {
        $sessions | ForEach-Object { "  connected: $_" }
        if (-not $Force) { throw "$($sessions.Count) other session(s) connected: stop the backend (or pass -Force)." }
    }

    Write-Step "Dump of PostgreSQL $oldMajor (new pg_dump, through the socket)"
    Invoke-Helper @'
pg_dumpall --globals-only -f /upgrade/globals.sql
sed -n "s/^ALTER ROLE vault_admin WITH .* PASSWORD '\(SCRAM-SHA-256\$[^']*\)'.*/ALTER ROLE vault_admin WITH LOGIN PASSWORD '\1';/p" /upgrade/globals.sql > /upgrade/vault_admin.sql
rm /upgrade/globals.sql
# db_admin comes from the init scripts, which have already run on the new server
pg_dump -Fc --exclude-schema=db_admin -f /upgrade/database.dump
# settings of the database itself (ALTER DATABASE ... SET): pg_dump writes them only with --create
psql -X -A -t -v ON_ERROR_STOP=1 > /upgrade/settings.sql <<'SQL'
select format('ALTER DATABASE %I SET %I = %L;', current_database(), split_part(c, '=', 1), substr(c, strpos(c, '=') + 1))
from pg_db_role_setting s, unnest(s.setconfig) c
where s.setdatabase = (select oid from pg_database where datname = current_database()) and s.setrole = 0;
SQL
ls -l /upgrade/database.dump | awk '{print "  dump: " $5 " bytes"}'
'@
    $hasVaultAdmin = Invoke-Helper 'wc -l < /upgrade/vault_admin.sql'
    if ([int]($hasVaultAdmin | Select-Object -Last 1) -ne 1) {
        Write-Warning 'vault_admin has no SCRAM password on the old server: Vault cannot log in until docker\vault\setup-database-engine.ps1 runs again.'
    }
    $before = Invoke-Helper $fingerprint
    Write-Host "  fingerprint: $(@($before).Count) lines"

    Write-Step "Switch: old server stopped, PostgreSQL $TargetMajor started on volume $NewVolume"
    Invoke-Compose stop pgbackrest postgres-backup postgres
    $switched = $true
    Invoke-Compose up -d --no-deps postgres
    Wait-Healthy $Container
    $new = Invoke-Helper 'psql -X -A -t -c "show server_version_num" -c "show data_checksums" -c "show data_directory"'
    $newMajor = [int][math]::Floor([int]$new[0] / 10000)
    if ($newMajor -ne $TargetMajor) { throw "The new server runs PostgreSQL $newMajor, not ${TargetMajor}: check the compose file and the image." }
    Write-Host "  new server: PostgreSQL $newMajor, data checksums $($new[1]), data in $($new[2])"

    Write-Step 'Restore'
    Invoke-Helper @'
if [ -s /upgrade/vault_admin.sql ]; then psql -X -q -v ON_ERROR_STOP=1 -f /upgrade/vault_admin.sql; fi
rm -f /upgrade/vault_admin.sql
psql -X -q -v ON_ERROR_STOP=1 -f /upgrade/settings.sql
pg_restore --exit-on-error --jobs=2 -d "$PGDATABASE" /upgrade/database.dump
vacuumdb --analyze-in-stages -d "$PGDATABASE" >/dev/null
'@ | ForEach-Object { "  $_" }

    Write-Step 'Fingerprint comparison'
    $after = Invoke-Helper $fingerprint
    $diff = Compare-Object @($before) @($after)
    if ($diff) {
        $diff | ForEach-Object { "  $(if ($_.SideIndicator -eq '<=') { "only on $oldMajor" } else { "only on $TargetMajor" }): $($_.InputObject)" }
        throw 'The new database differs from the old one (above). The backend has not started: the way back is still open.'
    }
    $start = [array]::IndexOf(@($after), '-- rows per table')
    $tables = @($after | Select-Object -Skip ($start + 1) | ForEach-Object -Begin { $go = $true } -Process {
        if ($_ -like '-- *') { $go = $false }; if ($go) { $_ } }).Count
    Write-Host "  identical: $(@($after).Count) lines ($tables tables with their row counts, roles, owners, Flyway history)"

    # Only now, with the data verified: once the stanza describes the new cluster, the old server's
    # archive-push is refused (system identifier) and the way back needs one more stanza-upgrade.
    # Until then the new server's WAL waits in pg_wal and is archived right after.
    Write-Step 'pgBackRest stanza-upgrade (new major and system identifier)'
    Invoke-Helper 'pgbackrest stanza-upgrade' | ForEach-Object { "  $_" }
    $stanzaUpgraded = $true

    # Taken before the sidecar starts: its schedule finds a fresh full and leaves the repository
    # alone (two backups at once would fight for the stanza's lock).
    Write-Step 'Full backup of the new cluster'
    Invoke-Helper @'
pgbackrest --repo=1 --type=full backup
if grep -qs '^repo2-type' /etc/pgbackrest/conf.d/repo2.conf; then pgbackrest --repo=2 --type=full backup; fi
pgbackrest check
pgbackrest info
'@ | ForEach-Object { "  $_" }
    Invoke-Compose up -d --no-deps pgbackrest postgres-backup

    Write-Host "`nPostgreSQL $TargetMajor is ready, backend not started yet." -ForegroundColor Green
    Write-Host 'Next steps (docs/runbooks/postgres-major-upgrade.md):'
    Write-Host '  1. revoke the old database leases: docker exec -e VAULT_TOKEN unijourney-vault vault lease revoke -prefix database/creds/uni-journey-backend'
    Write-Host '  2. start the backend, sign in, look at a few pages'
    Write-Host '  3. .\docker\postgres\pgbackrest\drill.ps1'
    Write-Host "  4. after two quiet weeks: docker volume rm postgres_postgres_data $work"
} catch {
    Write-Host "`nUpgrade stopped: $($_.Exception.Message)" -ForegroundColor Red
    if ($switched) {
        Write-Host 'Way back to the old server (its volume was never written):' -ForegroundColor Yellow
        Write-Host "  docker compose $($Compose -join ' ') stop pgbackrest postgres-backup postgres"
        Write-Host '  git switch uni-journey-backend-v2      # or any commit before the upgrade: the old compose file'
        Write-Host '  .\start.ps1 -InfraOnly'
        if ($stanzaUpgraded) {
            Write-Host '  docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh stanza-upgrade   # the stanza back to the old cluster'
        }
        Write-Host "  docker volume rm $NewVolume            # before trying again"
    }
    if ($switched) {
        Write-Host "The dump stays in volume $work (remove it with docker volume rm $work)."
    } else {
        # the old server was not touched: the dump, if any, is not needed
        docker volume rm $work 2>&1 | Out-Null
    }
    throw
}
