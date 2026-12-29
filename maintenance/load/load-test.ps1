# load-test.ps1
# Load tests with k6, the same on a developer's machine and in CI:
#
#   .\maintenance\load\load-test.ps1                        # builds the image, "smoke": does it all work?
#   .\maintenance\load\load-test.ps1 -Scenario expected     # a normal day, 10 requests/s for 10 minutes
#   .\maintenance\load\load-test.ps1 -Scenario opening      # the bookings open, 50 requests/s
#   .\maintenance\load\load-test.ps1 -Scenario capacity     # steps from 50 to 600 requests/s: where does it give in?
#   .\maintenance\load\load-test.ps1 -Scenario overload     # twice the capacity: does it refuse the excess and go on?
#   .\maintenance\load\load-test.ps1 -Scenario endurance    # a normal day for an hour: does memory stay level?
#   .\maintenance\load\load-test.ps1 -Scenario classroom    # 30 students behind one address, through nginx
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
    [ValidateSet("smoke", "expected", "opening", "capacity", "endurance", "classroom", "overload")]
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

# CPU time and memory of the containers, now. The second half of each pair is for hosts with cgroups v1
$cgroupFigures = 'cd /sys/fs/cgroup; if [ -f cpu.stat ]; then cat cpu.stat; echo memory $(cat memory.current); else cat cpu/cpu.stat; echo usage_usec $(( $(cat cpuacct/cpuacct.usage) / 1000 )); echo memory $(cat memory/memory.usage_in_bytes); fi'
function Get-Usage([hashtable]$Containers) {
    $sample = @{ At = $clock.Elapsed.TotalSeconds }
    foreach ($service in $Containers.Keys) {
        $figures = @{}
        foreach ($line in docker exec $Containers[$service] sh -c $cgroupFigures 2>$null) { $name, $value = $line -split " "; $figures[$name] = [double]$value }
        # k6 may end between two readings
        if ($figures.ContainsKey("usage_usec")) { $sample[$service] = $figures }
    }
    return $sample
}

# Cores used and share of scheduler periods in which the quota was used up, between two moments
function Get-Cpu([string]$Service, [double]$From, [double]$To) {
    $inside = @($samples | Where-Object { $_.ContainsKey($Service) -and $_.At -ge $From -and $_.At -le $To })
    if ($inside.Count -lt 2) { return $null }
    $first = $inside[0]; $last = $inside[-1]
    $periods = [Math]::Max(1, $last[$Service].nr_periods - $first[$Service].nr_periods)
    return @{
        Cores = ($last[$Service].usage_usec - $first[$Service].usage_usec) / 1e6 / ($last.At - $first.At)
        HeldBack = ($last[$Service].nr_throttled - $first[$Service].nr_throttled) / $periods
    }
}

# The largest value of an expression in the seconds before a moment (by default: now)
function Get-Peak([string]$Expression, [int]$Seconds, [string]$At = "") {
    $query = [uri]::EscapeDataString("max_over_time(($Expression)[$($Seconds)s:5s]$(if ($At) { " @ $At" }))")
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
    docker compose -f $composeFile --profile run --profile edge down --volumes --remove-orphans --timeout 5 *> $null
    if (-not $SkipBuild) {
        Write-Host "🔨 Building the backend"
        docker compose -f $composeFile build --quiet backend
        Assert-LastExitCode "docker compose build"
    }
    Write-Host "🚀 Starting the throwaway stack"
    docker compose --progress quiet -f $composeFile --profile edge up -d --no-build --quiet-pull --wait --wait-timeout 300 backend prometheus $(if ($Scenario -eq "classroom") { "edge" })
    if ($LASTEXITCODE -ne 0) {
        docker compose -f $composeFile logs --no-log-prefix --tail 60 backend | Write-Host
        throw "The throwaway stack did not start."
    }

    Write-Host "🎓 Adding 5,000 students"
    Get-Content "$PSScriptRoot/students.sql" -Raw | docker compose -f $composeFile exec -T postgres psql -q -U postgres -d uni_journey
    Assert-LastExitCode "students.sql"

    docker compose -f $composeFile exec -T postgres psql -q -U postgres -d uni_journey -c "create extension if not exists pg_stat_statements; select pg_stat_statements_reset()" | Out-Null
    Assert-LastExitCode "pg_stat_statements"

    $services = "backend", "postgres", "redis", "kafka"
    $containers = @{}
    foreach ($service in $services) { $containers[$service] = docker compose -f $composeFile ps -q $service }
    $bookingsBefore = Get-BookingCount

    Write-Host "🏃 Scenario '$Scenario'"
    docker compose --progress quiet -f $composeFile --profile run up -d --no-deps --quiet-pull k6
    Assert-LastExitCode "Starting k6"
    $containers["k6"] = docker compose -f $composeFile --profile run ps -a -q k6
    $started = [DateTimeOffset]::Parse((docker inspect --format '{{.State.StartedAt}}' $containers["k6"]), [cultureinfo]::InvariantCulture)
    $clock = [System.Diagnostics.Stopwatch]::StartNew()
    $samples = [System.Collections.Generic.List[hashtable]]::new()
    do {
        $samples.Add((Get-Usage $containers))
        Start-Sleep -Seconds 5
    } while ((docker inspect --format '{{.State.Running}}' $containers["k6"]) -eq "true")
    $seconds = $clock.Elapsed.TotalSeconds
    $code = [int](docker inspect --format '{{.State.ExitCode}}' $containers["k6"])
    docker logs $containers["k6"] *> "$results/k6.log"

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
    # Without a clear answer (5xx, timeout, k6 stopped while waiting) the booking may or may not have been saved.
    # Beyond the capacity that happens, and only a booking that nobody asked for or a lost one is a defect.
    $inDoubt = (Get-Count "booking_attempts") - $confirmed - (Get-Count "bookings_denied")
    $allowed = if ($Scenario -in "capacity", "overload") { $inDoubt } else { 0 }
    if ($saved -lt $confirmed -or $saved -gt $confirmed + $allowed) { $failed += "bookings: $confirmed confirmed to students, $saved saved, $inDoubt without a clear answer" }

    $read = $metrics["http_req_duration{phase:measure,kind:read}"].values
    $write = $metrics["http_req_duration{phase:measure,kind:write}"].values
    $rows = @(
        "| Figure | Value |", "|---|---|"
        "| Requests measured | $(Get-Count 'http_reqs{phase:measure}') |"
        "| Server errors | {0:P2} |" -f $metrics["server_errors{phase:measure}"].values.rate
        "| Reads, median / p95 / p99 | {0:N0} / {1:N0} / {2:N0} ms |" -f $read.med, $read["p(95)"], $read["p(99)"]
        "| Writes, median / p95 / p99 | {0:N0} / {1:N0} / {2:N0} ms |" -f $write.med, $write["p(95)"], $write["p(99)"]
        "| Bookings confirmed / saved / without a clear answer | $confirmed / $saved / $inDoubt |"
        "| Bookings refused for a concurrent one (409) | $(Get-Count 'booking_conflicts') |"
        "| Requests refused by nginx (429) / students who could not sign in | $(Get-Count 'too_many_requests') / $(Get-Count 'students_locked_out') |"
        "| Students with nothing to book | $(Get-Count 'nothing_to_book') |"
    )
    # Quotas are in compose.yaml. "Held back" = scheduler periods in which the container had used up its quota
    foreach ($service in $services + "k6") {
        $cpu = Get-Cpu $service 0 $seconds
        $memory = @($samples | Where-Object { $_.ContainsKey($service) } | ForEach-Object { $_[$service].memory })
        $rows += "| $service, CPU average / held back, memory start / end | {0:N2} cores / {1:P0}, {2:N0} / {3:N0} MB |" -f $cpu.Cores, $cpu.HeldBack, ($memory[0] / 1MB), ($memory[-1] / 1MB)
    }
    $window = [int]$seconds
    $rows += "| Database connections in use, peak (of {0:N0}) | {1:N0} |" -f (Get-Peak "hikaricp_connections_max" $window), (Get-Peak "hikaricp_connections_active" $window)
    $rows += "| Requests waiting for a connection, peak | {0:N0} |" -f (Get-Peak "hikaricp_connections_pending" $window)
    $rows += "| Heap in use, peak | {0:N0} MB |" -f ((Get-Peak 'sum(jvm_memory_used_bytes{area="heap"})' $window) / 1MB)
    $rows += "| Garbage collector pauses, worst minute | {0:P1} of the time |" -f (Get-Peak "sum(rate(jvm_gc_pause_seconds_sum[1m]))" $window)
    if ($Scenario -eq "endurance") {
        # the lowest value of a window is what stays after the garbage collector: it must not climb
        $heap = 'min_over_time(sum(jvm_memory_used_bytes{area="heap"})[10m:5s])'
        $rows += "| Heap that stays in use, first / last ten minutes | {0:N0} / {1:N0} MB |" -f ((Get-Peak $heap 5 ($started.ToUnixTimeSeconds() + 720)) / 1MB), ((Get-Peak $heap 5 ($started.ToUnixTimeSeconds() + 3660)) / 1MB)
    }

    # Capacity: the figures of each step, and the last one in a row where the objectives hold
    if ($Scenario -in "capacity", "overload") {
        $script:journey = Get-Content "$PSScriptRoot/student-journey.js" -Raw
        $setting = { param($Name) [int][regex]::Match($journey, "const $Name = (\d+)").Groups[1].Value }
        $length = & $setting "STEP_SECONDS"; $settling = & $setting "SETTLING_SECONDS"; $end = & $setting "WARM_UP_SECONDS"
        $steps = @($metrics.Keys | ForEach-Object { if ($_ -match '^http_reqs\{step:(\d+)\}$') { [int]$Matches[1] } } | Sort-Object)
        $capacity = 0; $holds = $true; $served = @{}
        $stepRows = "", "| Requests/s, asked / sent / served | Reads p95 | Writes p95 | Server errors | 409 | Backend CPU / held back | Postgres CPU / held back | k6 CPU / held back | Connections waiting, peak | Objectives |", "|---|---|---|---|---|---|---|---|---|---|"
        foreach ($step in $steps) {
            $from = $end + $settling; $end += $length
            $sent = $metrics["http_reqs{step:$step}"].values.count / ($length - $settling)
            $readP95 = $metrics["http_req_duration{step:$step,kind:read,expected_response:true}"].values["p(95)"]
            $writeP95 = $metrics["http_req_duration{step:$step,kind:write,expected_response:true}"].values["p(95)"]
            $errors = $metrics["server_errors{step:$step}"].values.rate
            $served[$step] = $sent * (1 - $errors)
            $ok = $readP95 -lt 300 -and $writeP95 -lt 1000 -and $errors -lt 0.005 -and $sent -ge 0.9 * $step
            $holds = $holds -and $ok
            if ($holds) { $capacity = $step }
            $cpu = foreach ($service in "backend", "postgres", "k6") { $c = Get-Cpu $service $from $end; if ($c) { "{0:N2} / {1:P0}" -f $c.Cores, $c.HeldBack } else { "n/a" } }
            $waiting = Get-Peak "hikaricp_connections_pending" ($length - $settling) ($started.ToUnixTimeSeconds() + $end)
            $stepRows += "| $step / {0:N0} / {10:N0} | {1:N0} ms | {2:N0} ms | {3:P2} | {4} | {5} | {6} | {7} | {8:N0} | {9} |" -f `
                $sent, $readP95, $writeP95, $errors, (Get-Count "booking_conflicts{step:$step}"), $cpu[0], $cpu[1], $cpu[2], $waiting, $(if ($ok) { "✅" } else { "❌" }), $served[$step]
        }
        $rows = @("**Capacity: $capacity requests/s**") + $stepRows + "" + $rows
        if ($Scenario -eq "overload") {
            # past the capacity the backend refuses the excess and goes on serving (OverloadFilter)
            $most = ($served.Values | Measure-Object -Maximum).Maximum
            $last = $steps[-1]
            $lastRead = $metrics["http_req_duration{step:$last,kind:read,expected_response:true}"].values["p(95)"]
            if ($served[$last] -lt 0.8 * $most) { $failed += "at $last requests/s only {0:N0} are served, against {1:N0} below that load" -f $served[$last], $most }
            if ($lastRead -ge 1000) { $failed += "at $last requests/s the reads served take {0:N0} ms (p95), more than 1 s" -f $lastRead }
        }
        # the reference load of the plan
        if ($capacity -lt 50) { $failed += "the objectives do not hold at 50 requests/s" }
    }
    docker compose -f $composeFile exec -T postgres psql -U postgres -d uni_journey -c "select round(total_exec_time) as total_ms, calls, round(mean_exec_time::numeric, 2) as mean_ms, rows, left(regexp_replace(query, '\s+', ' ', 'g'), 300) as query from pg_stat_statements order by total_exec_time desc limit 25" > "$results/queries.txt"
    docker compose -f $composeFile logs --no-log-prefix --no-color backend > "$results/backend.log"
}
finally {
    if ($Keep) { Write-Host "ℹ️ The stack is still running: docker compose -p unijourney-load down --volumes" }
    else { docker compose -f $composeFile --profile run --profile edge down --volumes --remove-orphans --timeout 5 *> $null }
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
Write-Host "✅ Every confirmed booking is in the database$(if ($Scenario -eq "capacity") { ". Capacity: $capacity requests/s" } elseif ($Scenario -eq "overload") { " and the backend goes on serving past its capacity" } else { " and the objectives are met" })."
