# load-test.ps1
# Load tests with k6, the same on a developer's machine and in CI:
#
#   .\maintenance\load\load-test.ps1                        # builds the image, "smoke": does it all work?
#   .\maintenance\load\load-test.ps1 -Scenario expected     # a normal day, 10 requests/s for 10 minutes
#   .\maintenance\load\load-test.ps1 -Scenario opening      # the bookings open, 50 requests/s
#   .\maintenance\load\load-test.ps1 -SkipBuild             # again, with the image of the last run
#
# It starts a throwaway stack (compose.yaml, Compose project "unijourney-load"), fills it with 5,000
# students, runs the scenario and removes everything. The address under test is fixed in the k6 script
# and exists only in that stack: the local stack cannot be hit by mistake. Stop that one first, the two
# together need about 9 GB of memory: docker compose -f docker/compose.yaml stop
#
# Exit code 1 = an objective missed, bookings lost, or a test that did not send its load. The figures are
# in target/load/<time>-<scenario>/. How to read them: maintenance/load/README.md

param(
    [ValidateSet("smoke", "expected", "opening")]
    [string]$Scenario = "smoke",
    [switch]$SkipBuild,
    # leaves the stack running, to look into a result
    [switch]$Keep
)

$ErrorActionPreference = "Stop"
$repository = (Resolve-Path "$PSScriptRoot/../..").Path
$composeFile = Join-Path $PSScriptRoot "compose.yaml"

function Assert-LastExitCode([string]$What) {
    if ($LASTEXITCODE -ne 0) { throw "$What failed (exit code $LASTEXITCODE)." }
}

function Get-BookingCount {
    $count = docker compose -f $composeFile exec -T postgres psql -U postgres -d uni_journey -At -c "select count(*) from academic.examination_appeal_registers"
    Assert-LastExitCode "Counting the bookings"
    return [int]$count
}

# Empty on a host with the old cgroups (v1): the table then says so
function ConvertFrom-CpuStat([string[]]$Lines) {
    $stat = @{}
    foreach ($line in $Lines | Where-Object { $_ }) { $name, $value = $line -split " "; $stat[$name] = [double]$value }
    return $stat
}

function Get-CpuStat([string]$Service) {
    $lines = docker compose -f $composeFile exec -T $Service sh -c "cat /sys/fs/cgroup/cpu.stat 2>/dev/null || true"
    Assert-LastExitCode "Reading the CPU figures of $Service"
    return ConvertFrom-CpuStat $lines
}

# The largest value of an expression during the test
function Get-Peak([string]$Expression, [int]$Seconds) {
    $query = [uri]::EscapeDataString("max_over_time(($Expression)[$($Seconds)s:5s])")
    $answer = docker compose -f $composeFile exec -T prometheus wget -qO- "http://127.0.0.1:9090/api/v1/query?query=$query"
    Assert-LastExitCode "Asking Prometheus"
    $result = @(($answer | ConvertFrom-Json).data.result)
    if (-not $result) { throw "Prometheus has no data for '$Expression'." }
    return [double]::Parse($result[0].value[1], [cultureinfo]::InvariantCulture)
}

docker info --format '{{.ServerVersion}}' *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker is not running: start Docker Desktop and try again." }

$results = Join-Path $repository "target/load/$(Get-Date -Format 'yyyyMMdd-HHmmss')-$Scenario"
New-Item -ItemType Directory $results | Out-Null
# k6's user is not the one who runs this script
if (-not $IsWindows) { chmod 777 $results }
$env:LOAD_RESULTS = $results
$env:LOAD_SCENARIO = $Scenario
# asked for by the security scan's file, which this stack extends
$env:DAST_MFA_KEY = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:DAST_FRONTEND = "unused"
$failed = @()

try {
    # what a run that was interrupted may have left
    docker compose -f $composeFile down --volumes --remove-orphans --timeout 5 *> $null
    if (-not $SkipBuild) {
        Write-Host "🔨 Building the backend"
        docker compose -f $composeFile build --quiet backend
        Assert-LastExitCode "docker compose build"
    }
    Write-Host "🚀 Starting the throwaway stack"
    docker compose --progress quiet -f $composeFile up -d --no-build --quiet-pull --wait --wait-timeout 300 backend prometheus
    if ($LASTEXITCODE -ne 0) {
        docker compose -f $composeFile logs --no-log-prefix --tail 60 backend | Write-Host
        throw "The throwaway stack did not start."
    }

    Write-Host "🎓 Adding 5,000 students"
    Get-Content "$PSScriptRoot/students.sql" -Raw | docker compose -f $composeFile exec -T postgres psql -q -U postgres -d uni_journey
    Assert-LastExitCode "students.sql"

    $services = "backend", "postgres", "redis", "kafka"
    $bookingsBefore = Get-BookingCount
    $cpuBefore = @{}
    foreach ($service in $services) { $cpuBefore[$service] = Get-CpuStat $service }
    $clock = [System.Diagnostics.Stopwatch]::StartNew()

    Write-Host "🏃 Scenario '$Scenario'"
    docker compose --progress quiet -f $composeFile run --rm --no-deps -T k6 *> "$results/k6.log"
    $code = $LASTEXITCODE
    $seconds = $clock.Elapsed.TotalSeconds

    if (-not (Test-Path "$results/summary.json")) {
        Get-Content "$results/k6.log" -Tail 30 | Write-Host
        throw "k6 produced no summary (exit code $code): nothing was measured."
    }
    $metrics = (Get-Content "$results/summary.json" -Raw | ConvertFrom-Json -AsHashtable).metrics
    foreach ($metric in $metrics.Keys) {
        if (-not $metrics[$metric].thresholds) { continue }
        foreach ($threshold in @($metrics[$metric].thresholds.Keys)) {
            if (-not $metrics[$metric].thresholds[$threshold].ok) { $failed += "$metric $threshold" }
        }
    }
    # what the script did not expect, by kind
    Get-Content "$results/k6.log" | Select-String -Pattern 'msg="(unexpected .*?)"' | ForEach-Object { $_.Matches[0].Groups[1].Value } |
        Group-Object | Sort-Object Count -Descending | Select-Object -First 10 | ForEach-Object { Write-Host "⚠️ $($_.Count) x $($_.Name)" }
    # 99 = a threshold was missed, already listed; anything else is k6's own failure
    if ($code -notin 0, 99) {
        Get-Content "$results/k6.log" -Tail 30 | Write-Host
        $failed += "k6 (exit code $code)"
    }

    # A counter that never counted is not in the summary
    function Get-Count([string]$Name) { if ($metrics.ContainsKey($Name)) { [int]$metrics[$Name].values.count } else { 0 } }
    $confirmed = Get-Count "bookings_confirmed"
    $saved = (Get-BookingCount) - $bookingsBefore
    if ($saved -ne $confirmed) { $failed += "bookings: $confirmed confirmed to students, $saved saved" }

    $read = $metrics["http_req_duration{phase:measure,kind:read}"].values
    $write = $metrics["http_req_duration{phase:measure,kind:write}"].values
    $rows = @(
        "| Figure | Value |", "|---|---|"
        "| Requests measured | $(Get-Count 'http_reqs{phase:measure}') |"
        "| Server errors | {0:P2} |" -f $metrics["server_errors{phase:measure}"].values.rate
        "| Reads, median / p95 / p99 | {0:N0} / {1:N0} / {2:N0} ms |" -f $read.med, $read["p(95)"], $read["p(99)"]
        "| Writes, median / p95 / p99 | {0:N0} / {1:N0} / {2:N0} ms |" -f $write.med, $write["p(95)"], $write["p(99)"]
        "| Bookings confirmed / saved | $confirmed / $saved |"
        "| Bookings refused for a concurrent one (409) | $(Get-Count 'booking_conflicts') |"
        "| Students with nothing to book | $(Get-Count 'nothing_to_book') |"
    )
    # Quotas are in compose.yaml. "Held back" = scheduler periods in which the container had used up its quota
    foreach ($service in $services + "k6") {
        $before = $cpuBefore[$service]
        $after = if ($service -eq "k6") { ConvertFrom-CpuStat (Get-Content "$results/k6-cpu.stat") } else { Get-CpuStat $service }
        if (-not $after.Count) { $rows += "| CPU of $service | not available: this Docker host has no cgroups v2 |"; continue }
        if (-not $before) { $before = @{ usage_usec = 0; nr_periods = 0; nr_throttled = 0 } }
        $periods = [Math]::Max(1, $after.nr_periods - $before.nr_periods)
        $rows += "| CPU of $service, average / held back | {0:N2} cores / {1:P0} |" -f `
            (($after.usage_usec - $before.usage_usec) / 1e6 / $seconds), (($after.nr_throttled - $before.nr_throttled) / $periods)
    }
    $window = [int]$seconds
    $rows += "| Database connections in use, peak (of {0:N0}) | {1:N0} |" -f (Get-Peak "hikaricp_connections_max" $window), (Get-Peak "hikaricp_connections_active" $window)
    $rows += "| Requests waiting for a connection, peak | {0:N0} |" -f (Get-Peak "hikaricp_connections_pending" $window)
    $rows += "| Heap in use, peak | {0:N0} MB |" -f ((Get-Peak 'sum(jvm_memory_used_bytes{area="heap"})' $window) / 1MB)
    $rows += "| Garbage collector pauses, worst minute | {0:P1} of the time |" -f (Get-Peak "sum(rate(jvm_gc_pause_seconds_sum[1m]))" $window)
    docker compose -f $composeFile logs --no-log-prefix --no-color backend > "$results/backend.log"
}
finally {
    if ($Keep) { Write-Host "ℹ️ The stack is still running: docker compose -p unijourney-load down --volumes" }
    else { docker compose -f $composeFile down --volumes --remove-orphans --timeout 5 *> $null }
}

$table = @("### Load test: $Scenario", "") + $rows
$table | Set-Content "$results/result.md"
$table | Write-Host
if ($env:GITHUB_STEP_SUMMARY) { $table | Add-Content $env:GITHUB_STEP_SUMMARY }
Write-Host "📄 $results"
if ($failed) {
    $failed | ForEach-Object { Write-Host "❌ $_" }
    Write-Host "🛑 The scenario did not pass. See maintenance/load/README.md"
    exit 1
}
Write-Host "✅ All objectives met, every confirmed booking is in the database."
