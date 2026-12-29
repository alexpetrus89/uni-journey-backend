# start.ps1
# Brings up the local stack (single Compose project "unijourney", see docker/compose.yaml),
# waits for every service to be healthy, then starts Spring Boot on the host.
#
#   .\start.ps1                     # Vault, Postgres, Redis, Kafka(+UI), RabbitMQ, Mailpit, Nginx, observability, Spring Boot
#   .\start.ps1 -SkipObservability  # same, without Loki/Alloy/Tempo/Prometheus/cAdvisor/Grafana/redis-exporter
#   .\start.ps1 -InfraOnly          # containers only, don't start Spring Boot
#   .\start.ps1 -Fast               # skip "mvn clean": incremental build, faster. Only when nothing
#                                   # else (IDE, a pull deleting or renaming classes or migrations)
#                                   # has touched target/ since the last full build
#   .\start.ps1 -HA                 # high availability: Kafka as a 3-node cluster (replication 3,
#                                   # min.insync.replicas 2) instead of a single node; own volumes.
#                                   # See docs/runbooks/kafka-ha.md
#
# Vault is never unsealed automatically: if it's sealed the script tells you how and exits.

param(
    [switch]$SkipObservability,
    [switch]$InfraOnly,
    [switch]$Fast,
    [switch]$HA
)

$scriptDir = $PSScriptRoot
$projectName = "unijourney"
$composeFile = "$scriptDir\docker\compose.yaml"
$envFile = "$scriptDir\.env"
$vaultSecretUrl = "http://127.0.0.1:8101/v1/secret/data/uni-journey/backend"
$waitTimeoutSeconds = 180

# 🔐 Application secrets come from HashiCorp Vault. .env, when present, only feeds
# Compose variable interpolation (e.g. DB_NAME, GRAFANA_ADMIN_PASSWORD).
$composeArgs = @("compose", "-f", $composeFile)
if (Test-Path $envFile) {
    $composeArgs += @("--env-file", $envFile)
}
if (-not $SkipObservability) {
    $composeArgs += @("--profile", "observability")
}

# Kafka topology, read by docker/kafka/compose.yaml, docker/backend/compose.yaml and
# application.properties. Set in both modes: $env: values outlive the script in this PowerShell
# session, so a run without -HA must put the single-node values back.
if ($HA) {
    $composeArgs += @("--profile", "ha")
    $env:KAFKA_QUORUM_VOTERS = "1@kafka:9093,2@kafka-2:9093,3@kafka-3:9093"
    $env:KAFKA_REPLICATION_FACTOR = "3"
    $env:KAFKA_MIN_INSYNC_REPLICAS = "2"
    $env:KAFKA_DATA_VOLUME = "kafka_ha_1_data"
    $env:KAFKA_INTERNAL_BOOTSTRAP = "kafka:9092,kafka-2:9092,kafka-3:9092"
    $env:KAFKA_BOOTSTRAP_SERVERS = "localhost:29092,localhost:29093,localhost:29094"
} else {
    $env:KAFKA_QUORUM_VOTERS = "1@kafka:9093"
    $env:KAFKA_REPLICATION_FACTOR = "1"
    $env:KAFKA_MIN_INSYNC_REPLICAS = "1"
    $env:KAFKA_DATA_VOLUME = "kafka_kafka_data"
    $env:KAFKA_INTERNAL_BOOTSTRAP = "kafka:9092"
    $env:KAFKA_BOOTSTRAP_SERVERS = "localhost:29092"
}
# the backend on the host reads the topic settings under these names (application.properties)
$env:KAFKA_TOPIC_REPLICATION_FACTOR = $env:KAFKA_REPLICATION_FACTOR
$env:KAFKA_TOPIC_MIN_INSYNC_REPLICAS = $env:KAFKA_MIN_INSYNC_REPLICAS
if (-not $HA) {
    # back from a -HA run: the other two cluster nodes would keep looking for their quorum.
    # Their containers go, their volumes stay (the next -HA run finds the cluster's data again).
    & docker @composeArgs --profile ha rm --stop --force kafka-2 kafka-3 2>$null | Out-Null
}

function Invoke-Compose {
    param([string[]]$Arguments)

    & docker @composeArgs @Arguments

    if ($LASTEXITCODE -ne 0) {
        Write-Host "❌ 'docker compose $($Arguments -join ' ')' failed (exit code $LASTEXITCODE)."
        Write-Host "   Inspect with: docker compose -f docker\compose.yaml ps -a"
        exit 1
    }
}

function Wait-Until {
    param(
        [string]$Label,
        [scriptblock]$Check,
        [int]$Retries = 15,
        [int]$DelaySeconds = 2
    )

    for ($i = 1; $i -le $Retries; $i++) {
        if (& $Check) {
            return $true
        }
        Start-Sleep -Seconds $DelaySeconds
    }

    Write-Host "❌ $Label not ready after $($Retries * $DelaySeconds)s."
    return $false
}

function Get-VaultStatus {
    # Vault publishes no host port (the UI goes through nginx, super admin only): ask the CLI in
    # its container. `vault status` exits 0 = unsealed, 2 = sealed or uninitialized (both with the
    # JSON status), anything else = Vault unreachable.
    $json = docker exec unijourney-vault vault status -format=json 2>$null
    $code = $LASTEXITCODE
    if (($code -ne 0 -and $code -ne 2) -or -not $json) {
        return [pscustomobject]@{ Reachable = $false }
    }
    try {
        $response = ($json -join "`n") | ConvertFrom-Json
    }
    catch {
        return [pscustomobject]@{ Reachable = $false }
    }
    return [pscustomobject]@{
        Reachable   = $true
        Initialized = [bool]$response.initialized
        Sealed      = [bool]$response.sealed
        Threshold   = $response.t
        Shares      = $response.n
        Progress    = $response.progress
    }
}

function Test-VaultProxySecretAccess {
    # 8100 asks for the backend's client certificate (mTLS): check from inside the proxy container,
    # through its loopback-only listener.
    docker exec unijourney-vault-proxy wget -q -O /dev/null $vaultSecretUrl 2>$null
    return $LASTEXITCODE -eq 0
}

function Remove-LegacyContainers {
    # Before the single "unijourney" project every area (vault, postgres, kafka, ...) was its own
    # Compose project. Same container names => those containers must go before the first `up`.
    # Data is safe: the named volumes are reused as-is by docker/compose.yaml.
    # @(...): with a single match the pipeline returns a plain string, and `docker rm -f @legacy`
    # would then pass it one character at a time ("multiple IDs found with provided prefix").
    $legacy = @(docker ps -a --filter "name=unijourney-" --format '{{.Names}}|{{.Label "com.docker.compose.project"}}' |
        Where-Object { $_ } |
        ForEach-Object {
            $name, $project = $_.Split('|')
            if ($name.StartsWith("unijourney-") -and $project -ne $projectName) { $name }
        })

    if ($legacy.Count -eq 0) {
        return
    }

    Write-Host ""
    Write-Host "⚠️ Found containers from the old per-service Compose projects:"
    $legacy | ForEach-Object { Write-Host "   - $_" }
    Write-Host "   They will be removed and recreated in the '$projectName' project."
    Write-Host "   Volumes (Postgres, Vault, Kafka, Grafana, ...) are kept. Vault will start SEALED."

    [string] $answer = Read-Host "Remove them now? [y/N]"   # string: no input at all must mean no
    if ($answer -notmatch '^(y|yes|s|si)$') {
        Write-Host "🛑 Aborted. Nothing was changed."
        exit 1
    }

    docker rm -f @legacy | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "❌ Unable to remove the legacy containers."
        exit 1
    }

    Write-Host "✅ Legacy containers removed. Optional cleanup of the old networks: docker network prune"
}


# ============================================================
# PRE-FLIGHT
# ============================================================

docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ Docker is not running. Start Docker Desktop and retry."
    exit 1
}

Remove-LegacyContainers


# ============================================================
# VAULT
# ============================================================

Write-Host ""
Write-Host "🔐 Starting HashiCorp Vault..."

# A newer Vault changes its data at the first start, with no way back: that goes through a script that
# takes a copy first. (No container yet = first start, nothing to protect.)
$vaultRunning = docker inspect -f '{{.Config.Image}}' unijourney-vault 2>$null
$vaultWanted = docker compose -f $composeFile config --images vault
if ($vaultRunning -and $vaultWanted -and $vaultRunning -ne $vaultWanted) {
    Write-Host ""
    Write-Host "⚠️ Vault changes version: $vaultRunning -> $vaultWanted. Run once, with Vault up and unsealed:"
    Write-Host ""
    Write-Host "   .\docker\vault\upgrade.ps1"
    Write-Host ""
    Write-Host "   (docs/runbooks/vault-upgrade.md. If Vault is not running: docker start unijourney-vault, then unseal it.)"
    exit 1
}

# No --wait here: Vault's healthcheck only passes once unsealed, which is a manual step.
Invoke-Compose @("up", "-d", "vault")

$vaultReachable = Wait-Until -Label "Vault Server" -Check { (Get-VaultStatus).Reachable }
if (-not $vaultReachable) {
    Write-Host "🛑 Vault is not reachable (docker exec unijourney-vault vault status). Check: docker logs unijourney-vault"
    exit 1
}

$vault = Get-VaultStatus

if (-not $vault.Initialized) {
    # Vault moved from the "file" storage (vault_vault_data) to Raft (vault_raft_data): an empty Raft
    # volume next to the old one means "migrate", never "initialize" (that would start an empty Vault).
    docker volume inspect vault_vault_data *> $null
    if ($LASTEXITCODE -eq 0) {
        Write-Host ""
        Write-Host "⚠️ Vault now uses Raft storage and your data is still in the old volume (vault_vault_data)."
        Write-Host "   Do NOT initialize: migrate it once (same unseal keys and root token afterwards):"
        Write-Host ""
        Write-Host "   .\docker\vault\migrate-to-raft.ps1"
        exit 1
    }
    Write-Host ""
    Write-Host "⚠️ Vault is reachable but NOT initialized. On a fresh volume initialize it once"
    Write-Host "   (and store the unseal keys and the root token in a password manager):"
    Write-Host ""
    Write-Host "   docker exec unijourney-vault vault operator init"
    exit 1
}

if ($vault.Sealed) {
    Write-Host ""
    Write-Host "🔒 Vault is SEALED (unseal progress: $($vault.Progress)/$($vault.Threshold))."
    Write-Host "   Run this $($vault.Threshold) times, with $($vault.Threshold) different unseal keys (out of $($vault.Shares)),"
    Write-Host "   then run this script again:"
    Write-Host ""
    Write-Host "   docker exec -it unijourney-vault vault operator unseal"
    exit 1
}

Write-Host "🔓 Vault is unsealed."

# The one-shot agents and the Proxy log in with AppRoles whose role-id / secret-id live in Docker
# volumes written by the setup scripts: without them `compose up` stops at "external volume not found".
$approleSetup = [ordered]@{
    "vault_proxy_approle"        = "the role-id / secret-id of the uni-journey-backend AppRole (README.md, First start on a new machine)"
    "postgres_bootstrap_approle" = ".\docker\vault\setup-postgres-bootstrap.ps1"
    "redis_bootstrap_approle"    = ".\docker\vault\setup-redis.ps1"
    "rabbitmq_bootstrap_approle" = ".\docker\vault\setup-rabbitmq.ps1"
    "vault_backup_approle"       = ".\docker\vault\setup-vault-operations.ps1"
}
foreach ($volume in $approleSetup.Keys) {
    docker volume inspect $volume *> $null
    if ($LASTEXITCODE -ne 0) {
        Write-Host ""
        Write-Host "🛑 The Docker volume $volume is missing. Run once (it asks for a Vault admin token):"
        Write-Host ""
        Write-Host "   $($approleSetup[$volume])"
        exit 1
    }
}

# Off-site backup copy (docker/backup): optional, on once its setup script has run.
docker volume inspect offsite_backup_approle *> $null
if ($LASTEXITCODE -eq 0) {
    $composeArgs += @("--profile", "offsite")
} else {
    Write-Host "ℹ️ Off-site backup copy not set up (optional): .\docker\backup\setup-offsite.ps1"
}

Invoke-Compose @("up", "-d", "--wait", "--wait-timeout", "$waitTimeoutSeconds", "vault-proxy")

$proxyOk = Wait-Until -Label "Vault Proxy secret access" -Check { Test-VaultProxySecretAccess } -Retries 60   # 120s: after an unseal, auto-auth may need a while
if (-not $proxyOk) {
    Write-Host ""
    Write-Host "🛑 Vault Proxy cannot read secret/uni-journey/backend. Check the AppRole role-id /"
    Write-Host "   secret-id in the vault_proxy_approle volume and the Vault policy."
    Write-Host "   Logs: docker logs unijourney-vault-proxy"
    exit 1
}

Write-Host "✅ Vault Proxy can access application secrets."



# Kafka asks every client who it is (docker/kafka/acls.sh). Docker would mount a missing certificate as
# an empty folder, and nodes with a certificate for servers only would refuse each other.
$kafkaReady = $true
foreach ($file in "kafka.crt", "kafka-backend.crt", "kafka-ui.pem") {
    if (-not (Test-Path (Join-Path $scriptDir "docker\tls\$file") -PathType Leaf)) { $kafkaReady = $false }
}
if ($kafkaReady) {
    $kafkaCrt = [System.Security.Cryptography.X509Certificates.X509Certificate2]::CreateFromPem(
        (Get-Content (Join-Path $scriptDir "docker\tls\kafka.crt") -Raw))
    $usages = $kafkaCrt.Extensions | Where-Object { $_.Oid.Value -eq "2.5.29.37" } | ForEach-Object { $_.EnhancedKeyUsages.Value }
    $kafkaReady = $usages -contains "1.3.6.1.5.5.7.3.2"   # clientAuth
}
if (-not $kafkaReady) {
    Write-Host ""
    Write-Host "🛑 Kafka's client certificates are missing. Issue them once (it asks for the dev CA's passphrase):"
    Write-Host ""
    Write-Host "   .\docker\tls\new-dev-certs.ps1"
    exit 1
}

# ============================================================
# EVERYTHING ELSE
# ============================================================

Write-Host ""
Write-Host "🚀 Starting the rest of the stack and waiting until it's healthy..."

# --remove-orphans: containers of services that no longer exist (e.g. the former single "redis",
# now redis-1..3 + sentinels) would otherwise keep running and hold their ports.
Invoke-Compose @("up", "-d", "--wait", "--wait-timeout", "$waitTimeoutSeconds", "--remove-orphans")

# The audit trail belongs to a role the backend is not a member of. Postgres runs the init scripts on an
# empty volume only: applied here as well (idempotent), an existing database gets the role before the
# backend's migrations look for it.
Get-Content -Raw (Join-Path $scriptDir "docker\postgres\init\02-audit-owner.sql") |
    docker exec -i unijourney-postgres sh -c 'psql -q -v ON_ERROR_STOP=1 -U "$(cat /run/secrets/postgres/username)" -d "$POSTGRES_DB"'
if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ docker\postgres\init\02-audit-owner.sql failed (exit code $LASTEXITCODE)."
    exit 1
}

Write-Host ""
Write-Host "✅ All containers are healthy:"
Write-Host "   Nginx (app)   http://localhost"
Write-Host "   Kafka UI      http://localhost/observability/kafka/ (admins only)"
Write-Host ("   Kafka         " + $(if ($HA) { "3-node cluster (kafka, kafka-2, kafka-3)" } else { "single node" }))
Write-Host "   RabbitMQ UI   http://localhost/observability/rabbitmq/"
Write-Host "   Mailpit       http://localhost:8025 (every e-mail sent in dev)"
Write-Host "   Vault UI      http://localhost/vault/ (super admin only, then the Vault login)"
if (-not $SkipObservability) {
    Write-Host "   Monitoring    http://localhost/user_admin/monitoring (sign in as admin)"
}

# Docker Desktop's virtual disk only grows on Windows, and nothing else watches it: the alert
# uj-disk-space sees the 1 TB disk inside the VM, not C:. The stack with its images, 35 days of metrics and
# the Kubernetes cluster fits well below this size (19 GB in December 2026).
$dockerDisk = Join-Path "$env:LOCALAPPDATA" "Docker\wsl\disk\docker_data.vhdx"
$dockerDiskWarningGB = 50
if ((Test-Path $dockerDisk) -and (Get-Item $dockerDisk).Length -gt $dockerDiskWarningGB * 1GB) {
    Write-Host ""
    Write-Host ("⚠️ Docker's virtual disk takes {0:N0} GB on Windows (expected: under {1}). What fills it, read-only:" -f ((Get-Item $dockerDisk).Length / 1GB), $dockerDiskWarningGB)
    Write-Host "   .\maintenance\docker\docker-disk-report.ps1 -Loki"
}

if ($InfraOnly) {
    Write-Host ""
    Write-Host "ℹ️ -InfraOnly: Spring Boot not started. Stop everything with:"
    Write-Host "   docker compose -f docker\compose.yaml --profile observability down"
    exit 0
}

Write-Host ""
Write-Host "🟢 Starting Spring Boot..."

Set-Location $scriptDir
# Password of the backend's Vault client keystore (docker/tls/new-dev-certs.ps1), for Spring Cloud Vault.
$vaultClientEnv = Join-Path $scriptDir "docker\tls\vault-client.env"
if (-not (Test-Path $vaultClientEnv)) { throw "Missing $vaultClientEnv. Run .\docker\tls\new-dev-certs.ps1 first." }
$env:VAULT_CLIENT_KEYSTORE_PASSWORD = ((Get-Content $vaultClientEnv -Raw) -split '=', 2)[1].Trim()
# dev: adds the demo/QA data in db/seed to the Flyway migrations.
# redis-sentinel: Redis through the three sentinels (application-redis-sentinel.properties).
if (-not $env:SPRING_PROFILES_ACTIVE) { $env:SPRING_PROFILES_ACTIVE = "dev,redis-sentinel,tls" }
# traces go to Tempo only when it runs (observability profile)
if (-not $env:TRACING_EXPORT_ENABLED) { $env:TRACING_EXPORT_ENABLED = if ($SkipObservability) { "false" } else { "true" } }
# "clean" by default: an incremental build trusts whatever is in target/. An IDE compiling into
# target/classes without the MapStruct processor leaves no *MapperImpl ("No qualifying bean of type
# UserMapper") and Maven still says "Nothing to compile"; files deleted from src/ (a bean, a Flyway
# migration) stay in target/ too. -Fast skips it when you know target/ is Maven's own.
#
# This script is also the backend's supervisor: "Restart" on the admin Server page exits with code 75,
# which mvnw reports as a plain failure, so the backend writes this marker first
# (app.system.restart-marker) and the loop starts Spring Boot again when it finds it. The next round
# skips "clean": target/ was just built by Maven. Ctrl+C or "Stop the server" ends the loop.
$restartMarker = Join-Path $scriptDir "target\.restart-requested"
$env:APP_RESTART_MARKER = $restartMarker
$firstRun = $true
do {
    # -Force: a dot file counts as hidden, and without it the marker would survive and loop forever
    Remove-Item $restartMarker -Force -ErrorAction SilentlyContinue
    # [string[]]: a single goal would otherwise collapse into a string, which @goals splits into characters
    [string[]]$goals = if ($firstRun -and -not $Fast) { @("clean", "spring-boot:run") } else { @("spring-boot:run") }
    & "$scriptDir\mvnw.cmd" @goals
    $restartRequested = Test-Path $restartMarker
    if ($restartRequested) {
        Write-Host ""
        Write-Host "🔄 Restart requested from the admin page: starting Spring Boot again..."
    }
    $firstRun = $false
} while ($restartRequested)
