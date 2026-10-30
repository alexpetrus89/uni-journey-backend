# start-backend.ps1
# Avvia Vault, Postgres, Redis, Kafka (+ Kafka UI), Nginx e lo stack di observability
# (Loki, Promtail, Prometheus, cAdvisor, Grafana) via Docker (se non già attivi),
# verifica che siano davvero pronti, poi avvia Spring Boot con Maven

$scriptDir = $PSScriptRoot
$maxRetries = 10
$retryDelaySeconds = 2

# 🔐 I segreti applicativi vengono forniti da HashiCorp Vault.
# Il file .env non viene caricato nell'ambiente del processo Spring.
$envFile = "$scriptDir\.env"
$postgresSecretsDir = "$scriptDir\docker\postgres"
$postgresUsernameFile = "$postgresSecretsDir\postgres_username"
$postgresPasswordFile = "$postgresSecretsDir\postgres_password"

if (Test-Path $envFile) {
    Write-Host "ℹ️ .env found. Application secrets are managed by HashiCorp Vault."
} else {
    Write-Host "ℹ️ .env not found. Application secrets are managed by HashiCorp Vault."
}

function Get-VaultDatabaseSecrets {
    Write-Host "🔐 Reading PostgreSQL credentials from Vault..."

    try {
        $response = Invoke-RestMethod `
            -Uri "http://localhost:8100/v1/secret/data/uni-journey/backend" `
            -Method Get `
            -TimeoutSec 5
    }
    catch {
        Write-Host "❌ Unable to read PostgreSQL credentials from Vault."
        Write-Host $_.Exception.Message
        exit 1
    }

    $dbUsername = $response.data.data.DB_USERNAME
    $dbPassword = $response.data.data.DB_PASSWORD

    if ([string]::IsNullOrWhiteSpace($dbUsername)) {
        Write-Host "❌ DB_USERNAME is missing from Vault."
        exit 1
    }

    if ([string]::IsNullOrWhiteSpace($dbPassword)) {
        Write-Host "❌ DB_PASSWORD is missing from Vault."
        exit 1
    }

    Set-Content `
        -Path $postgresUsernameFile `
        -Value $dbUsername `
        -NoNewline

    Set-Content `
        -Path $postgresPasswordFile `
        -Value $dbPassword `
        -NoNewline

    Write-Host "✅ PostgreSQL credentials loaded from Vault."
}

function Start-ContainerIfNeeded {
    param(
        [string]$ContainerName,
        [string]$ComposeFile,
        [string]$ServiceName
    )

    $running = docker ps `
        --filter "name=^/$ContainerName$" `
        --filter "status=running" `
        --format "{{.Names}}"

    if ($running -eq $ContainerName) {
        Write-Host "✅ $ContainerName is already up and running."
    } else {
        if (-not (Test-Path $ComposeFile)) {
            Write-Host "❌ Compose file not found: $ComposeFile"
            exit 1
        }

        Write-Host "🟢 Starting $ContainerName..."

        docker compose `
            --env-file "$scriptDir\.env" `
            -f $ComposeFile `
            up -d $ServiceName

        if ($LASTEXITCODE -ne 0) {
            Write-Host "❌ docker compose failed for $ContainerName (exit code $LASTEXITCODE)."
            exit 1
        }

        Write-Host "✅ $ContainerName started."
    }
}

function Wait-ForHealthy {
    param(
        [string]$Label,
        [scriptblock]$Check
    )

    Write-Host "⏳ Waiting for $Label to be ready..."

    for ($i = 1; $i -le $maxRetries; $i++) {
        if (& $Check) {
            Write-Host "✅ $Label is ready."
            return $true
        }

        Start-Sleep -Seconds $retryDelaySeconds
    }

    Write-Host "❌ $Label did not become ready after $($maxRetries * $retryDelaySeconds)s."
    return $false
}

function Get-VaultStatus {
    # sys/seal-status risponde 200 anche se Vault è sealed o non inizializzato:
    # un'eccezione qui significa davvero che Vault non è raggiungibile.
    try {
        $response = Invoke-RestMethod `
            -Uri "http://localhost:8200/v1/sys/seal-status" `
            -Method Get `
            -TimeoutSec 3

        return [pscustomobject]@{
            Reachable   = $true
            Initialized = [bool]$response.initialized
            Sealed      = [bool]$response.sealed
            Threshold   = $response.t          # chiavi necessarie per lo unseal
            Shares      = $response.n          # chiavi totali
            Progress    = $response.progress   # chiavi già inserite
        }
    }
    catch {
        return [pscustomobject]@{
            Reachable   = $false
            Initialized = $false
            Sealed      = $null
            Threshold   = $null
            Shares      = $null
            Progress    = 0
        }
    }
}

function Test-VaultUnsealed {
    try {
        $response = Invoke-RestMethod `
            -Uri "http://localhost:8200/v1/sys/seal-status" `
            -Method Get `
            -TimeoutSec 3

        return $response.initialized -and (-not $response.sealed)
    }
    catch {
        return $false
    }
}

function Test-VaultProxySecretAccess {
    try {
        $response = Invoke-WebRequest `
            -Uri "http://localhost:8100/v1/secret/data/uni-journey/backend" `
            -UseBasicParsing `
            -TimeoutSec 3

        return $response.StatusCode -eq 200
    }
    catch {
        return $false
    }
}


# ============================================================
# VAULT
# ============================================================

Write-Host ""
Write-Host "🔐 Checking HashiCorp Vault..."

$vaultCompose = "$scriptDir\docker\vault\docker-compose.yml"

# ------------------------------------------------------------
# Vault Server
# ------------------------------------------------------------

Start-ContainerIfNeeded `
    -ContainerName "unijourney-vault" `
    -ComposeFile $vaultCompose `
    -ServiceName "vault"

$vaultServerOk = Wait-ForHealthy -Label "Vault Server" -Check {
    (Get-VaultStatus).Reachable
}

if (-not $vaultServerOk) {
    Write-Host ""
    Write-Host "🛑 Vault Server is not reachable on http://localhost:8200."
    Write-Host "   Check the container logs: docker logs unijourney-vault"
    exit 1
}

if (-not $vaultServerOk) {
    Write-Host ""
    Write-Host "🛑 Vault Server is not reachable."
    exit 1
}

# ------------------------------------------------------------
# Vault seal status
# ------------------------------------------------------------

Write-Host "🔎 Checking Vault seal status..."

$vault = Get-VaultStatus

if (-not $vault.Initialized) {
    Write-Host ""
    Write-Host "⚠️ Vault is reachable but NOT initialized."
    Write-Host ""
    Write-Host "If this is a fresh volume, initialize it once (and store the keys and the root token safely):"
    Write-Host ""
    Write-Host "docker exec -e VAULT_ADDR=http://127.0.0.1:8200 unijourney-vault vault operator init"
    exit 1
}

if ($vault.Sealed) {
    Write-Host ""
    Write-Host "🔒 Vault is SEALED (unseal progress: $($vault.Progress)/$($vault.Threshold))."
    Write-Host ""
    Write-Host "The script will not automatically unseal Vault."
    Write-Host ""
    Write-Host "Run the command below $($vault.Threshold) times, with $($vault.Threshold) different unseal keys (out of $($vault.Shares)):"
    Write-Host ""
    Write-Host "docker exec -it -e VAULT_ADDR=http://127.0.0.1:8200 unijourney-vault vault operator unseal"
    Write-Host ""
    Write-Host "Then restart this script."
    exit 1
}

Write-Host "🔓 Vault is UNSEALED (initialized and ready)."

# ------------------------------------------------------------
# Vault Proxy
# ------------------------------------------------------------

Start-ContainerIfNeeded `
    -ContainerName "unijourney-vault-proxy" `
    -ComposeFile $vaultCompose `
    -ServiceName "vault-proxy"

# ------------------------------------------------------------
# Verify that the Proxy can actually read the application secret
# ------------------------------------------------------------

$vaultProxyOk = Wait-ForHealthy -Label "Vault Proxy secret access" -Check {
    Test-VaultProxySecretAccess
}

if (-not $vaultProxyOk) {
    Write-Host ""
    Write-Host "🛑 Vault Proxy cannot access the application secrets."
    Write-Host ""
    Write-Host "The Proxy may need to re-authenticate with Vault."
    Write-Host ""
    Write-Host "Check:"
    Write-Host "  - Vault AppRole"
    Write-Host "  - Role ID"
    Write-Host "  - Secret ID"
    Write-Host "  - Vault policy"
    Write-Host ""
    exit 1
}

Write-Host "✅ Vault Proxy can access application secrets."

# ------------------------------------------------------------
# Retrieve PostgreSQL credentials
# ------------------------------------------------------------

Get-VaultDatabaseSecrets


# ============================================================
# APPLICATION INFRASTRUCTURE
# ============================================================

Write-Host ""
Write-Host "🚀 Checking infrastructure containers..."

Start-ContainerIfNeeded `
    -ContainerName "unijourney-postgres" `
    -ComposeFile "$scriptDir\docker\postgres\docker-compose.yml" `
    -ServiceName "postgres"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-redis" `
    -ComposeFile "$scriptDir\docker\redis\docker-compose.yml" `
    -ServiceName "redis"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-kafka" `
    -ComposeFile "$scriptDir\docker\kafka\docker-compose.yml" `
    -ServiceName "kafka"

Start-ContainerIfNeeded `
    -ContainerName "kafka-kafka-ui-1" `
    -ComposeFile "$scriptDir\docker\kafka\docker-compose.yml" `
    -ServiceName "kafka-ui"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-nginx" `
    -ComposeFile "$scriptDir\docker\nginx\docker-compose.yml" `
    -ServiceName "nginx"


# ============================================================
# OBSERVABILITY
# ============================================================

Write-Host ""
Write-Host "🚀 Checking observability containers..."

$observabilityCompose = "$scriptDir\docker\observability\docker-compose.yml"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-loki" `
    -ComposeFile $observabilityCompose `
    -ServiceName "loki"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-promtail" `
    -ComposeFile $observabilityCompose `
    -ServiceName "promtail"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-prometheus" `
    -ComposeFile $observabilityCompose `
    -ServiceName "prometheus"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-cadvisor" `
    -ComposeFile $observabilityCompose `
    -ServiceName "cadvisor"

Start-ContainerIfNeeded `
    -ContainerName "unijourney-grafana" `
    -ComposeFile $observabilityCompose `
    -ServiceName "grafana"


# ============================================================
# HEALTH CHECKS
# ============================================================

Write-Host ""
Write-Host "🔎 Running health checks..."

# ------------------------------------------------------------
# Postgres
# ------------------------------------------------------------

$postgresOk = Wait-ForHealthy -Label "Postgres" -Check {
    $status = docker exec unijourney-postgres pg_isready 2>$null
    return $status -match "accepting connections"
}

# ------------------------------------------------------------
# Redis
# ------------------------------------------------------------

$redisOk = Wait-ForHealthy -Label "Redis" -Check {
    $pong = docker exec unijourney-redis redis-cli ping 2>$null
    return $pong -eq "PONG"
}

# ------------------------------------------------------------
# Kafka
# ------------------------------------------------------------

$kafkaOk = Wait-ForHealthy -Label "Kafka" -Check {
    $result = Test-NetConnection `
        -ComputerName localhost `
        -Port 29092 `
        -WarningAction SilentlyContinue

    return $result.TcpTestSucceeded
}

# ------------------------------------------------------------
# Nginx
# ------------------------------------------------------------

$nginxOk = Wait-ForHealthy -Label "Nginx" -Check {
    try {
        $response = Invoke-WebRequest `
            -Uri "http://localhost" `
            -UseBasicParsing `
            -TimeoutSec 3

        return $response.StatusCode -lt 500
    }
    catch {
        return $_.Exception.Response -ne $null
    }
}

# ------------------------------------------------------------
# Loki
# ------------------------------------------------------------

$lokiOk = Wait-ForHealthy -Label "Loki" -Check {
    try {
        $response = Invoke-WebRequest `
            -Uri "http://localhost:3100/ready" `
            -UseBasicParsing `
            -TimeoutSec 3

        return $response.StatusCode -eq 200
    }
    catch {
        return $false
    }
}

# ------------------------------------------------------------
# Prometheus
# ------------------------------------------------------------

$prometheusOk = Wait-ForHealthy -Label "Prometheus" -Check {
    try {
        $response = Invoke-WebRequest `
            -Uri "http://localhost:9091/-/ready" `
            -UseBasicParsing `
            -TimeoutSec 3

        return $response.StatusCode -eq 200
    }
    catch {
        return $false
    }
}

# ------------------------------------------------------------
# cAdvisor
# ------------------------------------------------------------

$cadvisorOk = Wait-ForHealthy -Label "cAdvisor" -Check {
    try {
        $response = Invoke-WebRequest `
            -Uri "http://localhost:8085/healthz" `
            -UseBasicParsing `
            -TimeoutSec 3

        return $response.StatusCode -eq 200
    }
    catch {
        return $false
    }
}

# ------------------------------------------------------------
# Grafana
# ------------------------------------------------------------

$grafanaOk = Wait-ForHealthy -Label "Grafana" -Check {
    try {
        $response = Invoke-WebRequest `
            -Uri "http://localhost:3000/api/health" `
            -UseBasicParsing `
            -TimeoutSec 3

        return $response.StatusCode -eq 200
    }
    catch {
        return $false
    }
}

# ------------------------------------------------------------
# Promtail
# ------------------------------------------------------------

# Promtail non espone una porta pubblicata di default nel compose:
# verifichiamo che il container sia effettivamente running.

$promtailOk = Wait-ForHealthy -Label "Promtail" -Check {
    $running = docker ps `
        --filter "name=^/unijourney-promtail$" `
        --filter "status=running" `
        --format "{{.Names}}"

    return $running -eq "unijourney-promtail"
}


# ============================================================
# FINAL CHECK
# ============================================================

if (-not (
    $postgresOk -and
    $redisOk -and
    $kafkaOk -and
    $nginxOk -and
    $lokiOk -and
    $prometheusOk -and
    $cadvisorOk -and
    $grafanaOk -and
    $promtailOk -and
    $vaultServerOk -and
    $vaultProxyOk
)) {
    Write-Host ""
    Write-Host "🛑 One or more services are not healthy. Aborting before starting Spring Boot."
    exit 1
}

Write-Host ""
Write-Host "🟢 All infrastructure is healthy. Starting Spring Boot..."

mvn clean spring-boot:run -X -e -debug
```
