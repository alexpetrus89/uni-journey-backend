# start-backend.ps1
# Avvia Postgres, Redis, Kafka (+ Kafka UI), Nginx e lo stack di observability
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

    $running = docker ps --filter "name=$ContainerName" --filter "status=running" --format "{{.Names}}"

    if ($running -eq $ContainerName) {
        Write-Host "✅ $ContainerName is already up and running."
    } else {
        if (-not (Test-Path $ComposeFile)) {
            Write-Host "❌ Compose file not found: $ComposeFile"
            exit 1
        }

        Write-Host "🟢 Starting $ContainerName..."
        docker compose --env-file "$scriptDir\.env" -f $ComposeFile up -d $ServiceName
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

Write-Host "🚀 Checking infrastructure containers..."

Start-ContainerIfNeeded -ContainerName "unijourney-vault-proxy" -ComposeFile "$scriptDir\docker\vault\docker-compose.yml" -ServiceName "vault-proxy"

$vaultProxyOk = Wait-ForHealthy -Label "Vault Proxy" -Check {
    try {
        $response = Invoke-WebRequest `
            -Uri "http://localhost:8100/v1/sys/health" `
            -UseBasicParsing `
            -TimeoutSec 3

        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

if (-not $vaultProxyOk) {
    Write-Host "🛑 Vault Proxy is not healthy. Cannot retrieve PostgreSQL credentials."
    exit 1
}

Get-VaultDatabaseSecrets

Start-ContainerIfNeeded -ContainerName "unijourney-postgres" -ComposeFile "$scriptDir\docker\postgres\docker-compose.yml" -ServiceName "postgres"
Start-ContainerIfNeeded -ContainerName "unijourney-redis" -ComposeFile "$scriptDir\docker\redis\docker-compose.yml" -ServiceName "redis"
Start-ContainerIfNeeded -ContainerName "unijourney-kafka" -ComposeFile "$scriptDir\docker\kafka\docker-compose.yml" -ServiceName "kafka"
Start-ContainerIfNeeded -ContainerName "kafka-kafka-ui-1" -ComposeFile "$scriptDir\docker\kafka\docker-compose.yml" -ServiceName "kafka-ui"
Start-ContainerIfNeeded -ContainerName "unijourney-nginx" -ComposeFile "$scriptDir\docker\nginx\docker-compose.yml" -ServiceName "nginx"


Write-Host ""
Write-Host "🚀 Checking observability containers..."

$observabilityCompose = "$scriptDir\docker\observability\docker-compose.yml"

Start-ContainerIfNeeded -ContainerName "unijourney-loki" -ComposeFile $observabilityCompose -ServiceName "loki"
Start-ContainerIfNeeded -ContainerName "unijourney-promtail" -ComposeFile $observabilityCompose -ServiceName "promtail"
Start-ContainerIfNeeded -ContainerName "unijourney-prometheus" -ComposeFile $observabilityCompose -ServiceName "prometheus"
Start-ContainerIfNeeded -ContainerName "unijourney-cadvisor" -ComposeFile $observabilityCompose -ServiceName "cadvisor"
Start-ContainerIfNeeded -ContainerName "unijourney-grafana" -ComposeFile $observabilityCompose -ServiceName "grafana"

Write-Host ""
Write-Host "🔎 Running health checks..."

$postgresOk = Wait-ForHealthy -Label "Postgres" -Check {
    $status = docker exec unijourney-postgres pg_isready 2>$null
    return $status -match "accepting connections"
}

$redisOk = Wait-ForHealthy -Label "Redis" -Check {
    $pong = docker exec unijourney-redis redis-cli ping 2>$null
    return $pong -eq "PONG"
}

$kafkaOk = Wait-ForHealthy -Label "Kafka" -Check {
    $result = Test-NetConnection -ComputerName localhost -Port 29092 -WarningAction SilentlyContinue
    return $result.TcpTestSucceeded
}

$nginxOk = Wait-ForHealthy -Label "Nginx" -Check {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost" -UseBasicParsing -TimeoutSec 3
        return $response.StatusCode -lt 500
    } catch {
        return $_.Exception.Response -ne $null
    }
}

$lokiOk = Wait-ForHealthy -Label "Loki" -Check {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:3100/ready" -UseBasicParsing -TimeoutSec 3
        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

$prometheusOk = Wait-ForHealthy -Label "Prometheus" -Check {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:9091/-/ready" -UseBasicParsing -TimeoutSec 3
        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

$cadvisorOk = Wait-ForHealthy -Label "cAdvisor" -Check {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:8085/healthz" -UseBasicParsing -TimeoutSec 3
        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

$grafanaOk = Wait-ForHealthy -Label "Grafana" -Check {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:3000/api/health" -UseBasicParsing -TimeoutSec 3
        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

# Promtail non espone una porta pubblicata di default nel compose: qui ci limitiamo
# a verificare che il container sia effettivamente in stato "running" via Docker.
$promtailOk = Wait-ForHealthy -Label "Promtail" -Check {
    $running = docker ps --filter "name=unijourney-promtail" --filter "status=running" --format "{{.Names}}"
    return $running -eq "unijourney-promtail"
}

if (-not ($postgresOk -and $redisOk -and $kafkaOk -and $nginxOk -and $lokiOk -and $prometheusOk -and $cadvisorOk -and $grafanaOk -and $promtailOk -and $vaultProxyOk)) {
    Write-Host ""
    Write-Host "🛑 One or more services are not healthy. Aborting before starting Spring Boot."
    exit 1
}

Write-Host ""
Write-Host "🟢 All infrastructure is healthy. Starting Spring Boot..."
mvn clean spring-boot:run -X -e -debug