# dynamic-scan.ps1
# OWASP ZAP against the running application, the same on a developer's machine and in CI:
#
#   .\maintenance\security\dynamic-scan.ps1               # builds both images, then scans
#   .\maintenance\security\dynamic-scan.ps1 -SkipBuild    # again, with the images of the last run
#   .\maintenance\security\dynamic-scan.ps1 -EdgeOnly     # part 1 only: headers and cookies
#   .\maintenance\security\dynamic-scan.ps1 -Keep         # leaves the stack running, to look into a finding
#
# It starts a throwaway stack (zap/compose.yaml, Compose project "unijourney-dast") and removes it at
# the end: the active scan sends attacks and writes data, so it never touches the local stack. Stop
# that one first, the two together need about 10 GB of memory: docker compose -f docker/compose.yaml stop
#
#   1. edge.yaml   passive, through nginx: headers, cookies, content policy
#   2. api.yaml    active, on the backend, signed in as a student and then as a professor
#   3. the backend's log: no request may end in a 5xx, whatever ZAP sent
#
# It needs Docker and the frontend's repository on disk. Exit code 1 = findings, or a scan that did not
# reach the application: never a silent pass. What to do with a finding: maintenance/security/README.md

param(
    # the frontend's working copy; by default it is looked for next to this repository
    [string]$Frontend = "",
    [switch]$SkipBuild,
    [switch]$EdgeOnly,
    [switch]$Keep
)

$ErrorActionPreference = "Stop"
$repository = (Resolve-Path "$PSScriptRoot/../..").Path
$composeFile = Join-Path $PSScriptRoot "zap/compose.yaml"
$api = "https://127.0.0.1:18081"
# the dev seed's shared password (db/seed): these accounts exist only where the seed is loaded
$password = "UniJourney2026!"

function Assert-LastExitCode([string]$What) {
    if ($LASTEXITCODE -ne 0) { throw "$What failed (exit code $LASTEXITCODE)." }
}

function Connect-Account([string]$Username) {
    $web = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $common = @{ WebSession = $web; SkipCertificateCheck = $true }
    Invoke-RestMethod "$api/api/v1/csrf" @common | Out-Null
    $csrf = $web.Cookies.GetCookies($api)["__Host-XSRF-TOKEN"].Value
    Invoke-RestMethod "$api/api/v1/auth/login" @common -Method Post -ContentType "application/json" `
        -Headers @{ "X-XSRF-TOKEN" = $csrf } -Body (@{ username = $Username; password = $password } | ConvertTo-Json) | Out-Null
    $cookies = $web.Cookies.GetCookies($api)
    return @{ Web = $web; Session = $cookies["__Host-SESSION"].Value; Csrf = $cookies["__Host-XSRF-TOKEN"].Value }
}

function Get-Id($Account, [string]$Path, [string]$Relation, [int]$Index = 0) {
    $answer = Invoke-RestMethod "$api/api/v1/$Path" -WebSession $Account.Web -SkipCertificateCheck
    $item = @($answer._embedded.$Relation)[$Index]
    if (-not $item) { throw "The seed has too few '$Relation' at $Path for this account: the scan would not reach the operations on them." }
    return $item.id
}

# The API description cut down to what the role may call (paths-by-role-mappings.json, so a new
# endpoint is scanned without touching this script), with values that exist in the seed
function Write-ApiDescription([string]$Role, [hashtable]$Examples, [string]$Target) {
    $mappings = (Get-Content "$repository/src/main/resources/path/paths-by-role-mappings.json" -Raw | ConvertFrom-Json).unijourney.security.paths
    $allowed = @($mappings.publicUrls) + @($mappings.authenticatedUrls) + @($mappings."$($Role)Urls") | Where-Object { $_ -like "/api/*" } | ForEach-Object {
        "^" + [regex]::Escape($_).Replace("/\*\*", "(/.*)?").Replace("\*", "[^/]+") + "$"
    }
    # left out: they end or change the session or lock the account the scan works with, and profile
    # redirects to the frontend's public address
    $leftOut = "^/api/v1/(auth/(login|active-role|profile)|password/(forgot|reset))$"
    $description = (Invoke-WebRequest "$api/v3/api-docs" -SkipCertificateCheck).Content | ConvertFrom-Json -AsHashtable -Depth 100
    foreach ($path in @($description.paths.Keys)) {
        if ($path -match $leftOut -or -not ($allowed | Where-Object { $path -match $_ })) { $description.paths.Remove($path); continue }
        foreach ($operation in $description.paths[$path].Values) {
            foreach ($parameter in $operation.parameters) {
                $name = $parameter.name
                if ($Examples.ContainsKey("$path#$name")) { $parameter.example = $Examples["$path#$name"] }
                elseif ($Examples.ContainsKey($name)) { $parameter.example = $Examples[$name] }
            }
        }
    }
    $description | ConvertTo-Json -Depth 100 | Set-Content $Target
}

function Invoke-Zap([string]$Plan) {
    docker compose -f $composeFile run --rm --no-deps -T zap zap.sh -cmd -silent -autorun "/zap/wrk/$Plan.yaml" *> "$work/$Plan.log"
    $code = $LASTEXITCODE
    if (-not (Test-Path "$work/$Plan.json")) {
        Get-Content "$work/$Plan.log" -Tail 30 | Write-Host
        throw "ZAP produced no report for '$Plan' (exit code $code): nothing was checked."
    }
    $alerts = @((Get-Content "$work/$Plan.json" -Raw | ConvertFrom-Json).site.alerts | Where-Object { $_ -and [int]$_.riskcode -ge 1 })
    foreach ($alert in $alerts) {
        $where = @($alert.instances)[0]
        Write-Host "❌ $Plan [$($alert.riskdesc)] $($alert.alertRef) $($alert.alert): $($alert.count) time(s), e.g. $($where.method) $($where.uri) $($where.param)"
    }
    # a plan can also fail without alerts: an address that did not answer as expected
    $problems = @(Get-Content "$work/$Plan.log" | Select-String -Pattern "^Automation plan (failures|warnings):" -Context 0, 10)
    if ($code -ne 0 -and -not $alerts) { $problems | Out-String | Write-Host }
    $script:rows += "| $Plan | $(@($alerts | Where-Object riskcode -eq 3).Count) | $(@($alerts | Where-Object riskcode -eq 2).Count) | $(@($alerts | Where-Object riskcode -eq 1).Count) |"
    if ($code -ne 0 -or $alerts) { $script:failed += $Plan }
}

docker info --format '{{.ServerVersion}}' *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker is not running: start Docker Desktop and try again." }

if (-not $Frontend) {
    $Frontend = @("$repository/../uni-journey-frontend", "$repository/../../frontend/uni-journey-frontend") |
        Where-Object { Test-Path "$_/Dockerfile" } | Select-Object -First 1
    if (-not $Frontend) { throw "Frontend not found next to this repository: pass -Frontend <folder of uni-journey-frontend>." }
}
$env:DAST_FRONTEND = (Resolve-Path $Frontend).Path

$work = Join-Path ([System.IO.Path]::GetTempPath()) "uj-zap-$([guid]::NewGuid())"
New-Item -ItemType Directory $work | Out-Null
# the container's user is not the one who runs this script
if (-not $IsWindows) { chmod 777 $work }
$env:DAST_WORK = $work
$env:DAST_MFA_KEY = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$failed = @(); $rows = @()

try {
    # what a run that was interrupted may have left
    docker compose -f $composeFile down --volumes --remove-orphans --timeout 5 *> $null
    if (-not $SkipBuild) {
        Write-Host "🔨 Building the backend and the frontend"
        docker compose -f $composeFile build --quiet
        Assert-LastExitCode "docker compose build"
    }
    Write-Host "🚀 Starting the throwaway stack"
    docker compose --progress quiet -f $composeFile up -d --no-build --quiet-pull --wait --wait-timeout 300 edge
    if ($LASTEXITCODE -ne 0) {
        docker compose -f $composeFile logs --no-log-prefix --tail 60 backend | Write-Host
        throw "The throwaway stack did not start."
    }

    Write-Host "🔎 1/3 Edge: headers and cookies (passive)"
    Copy-Item "$PSScriptRoot/zap/edge.yaml" "$work/edge.yaml"
    Invoke-Zap "edge"

    # the student below has no curriculum in the seed: an elective slot, so that the operations on it are reached
    $slot = "5107a000-0000-4000-8000-000000000001"
    "insert into study.study_plan_slots (id, study_plan_id, position, year_of_study, semester, cfu)
     select '$slot', study_plan_id, 1, 1, 2, 6 from people.students where register = '100001'" |
        docker compose -f $composeFile exec -T postgres psql -q -v ON_ERROR_STOP=1 -U postgres -d uni_journey
    Assert-LastExitCode "The elective slot of the student"

    # two requests to change degree course: a draft for the operations that write, a closed one with a file to download,
    # which no operation can delete
    $draft = "5107a000-0000-4000-8000-000000000002"; $closed = "5107a000-0000-4000-8000-000000000003"; $file = "5107a000-0000-4000-8000-000000000004"
    "insert into academic.degree_change_requests (id, account_id, register, origin_id, destination_id, motivation, status, created_at, updated_at, submitted_at, closed_at)
     select v.id::uuid, s.account_id, s.register, s.degree_course_id, d.id, 'scan', v.status, now(), now(), v.closed, v.closed
     from people.students s, academic.degree_courses d, (values ('$draft', 'DRAFT', null), ('$closed', 'WITHDRAWN', now())) v(id, status, closed)
     where s.register = '100001' and d.name = 'INGEGNERIA INFORMATICA MAGISTRALE';
     insert into academic.degree_change_attachments (id, request_id, file_name, type, size, uploaded_at, content)
     values ('$file', '$closed', 'scan.pdf', 'PDF', 5, now(), '%PDF-')" |
        docker compose -f $composeFile exec -T postgres psql -q -v ON_ERROR_STOP=1 -U postgres -d uni_journey
    Assert-LastExitCode "The student's requests to change degree course"

    # and one of another student, in front of the professor the scan signs in as
    $submitted = "5107a000-0000-4000-8000-000000000005"; $evidence = "5107a000-0000-4000-8000-000000000006"
    "insert into people.professor_duties (degree_course_id, duty, professor_id)
     select d.id, 'DEGREE_CHANGES', p.id from academic.degree_courses d, people.professors p
     where d.name = 'INGEGNERIA GESTIONALE' and p.professor_code = 'ME42NB18';
     insert into academic.degree_change_requests
       (id, account_id, register, origin_id, destination_id, curriculum, motivation, status, created_at, updated_at, submitted_at)
     select '$submitted', s.account_id, s.register, s.degree_course_id, d.id, 'Industriale', 'scan', 'SUBMITTED', now(), now(), now()
     from people.students s, academic.degree_courses d where s.register = '100003' and d.name = 'INGEGNERIA GESTIONALE';
     insert into academic.degree_change_attachments (id, request_id, file_name, type, size, uploaded_at, content)
     values ('$evidence', '$submitted', 'scan.pdf', 'PDF', 5, now(), '%PDF-')" |
        docker compose -f $composeFile exec -T postgres psql -q -v ON_ERROR_STOP=1 -U postgres -d uni_journey
    Assert-LastExitCode "The request in front of the professor"

    # and the credits already earned of a student enrolled in a second master (V1027)
    $credits = "5107a000-0000-4000-8000-000000000007"
    "insert into people.professor_duties (degree_course_id, duty, professor_id)
     select d.id, 'CREDIT_RECOGNITIONS', p.id from academic.degree_courses d, people.professors p
     where d.name = 'INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE' and p.professor_code = 'ME42NB18';
     insert into academic.credit_recognitions (id, account_id, register, degree_course_id, status, opened_at)
     select '$credits', account_id, register, degree_course_id, 'OPEN', now() from people.students where register = '100019'" |
        docker compose -f $composeFile exec -T postgres psql -q -v ON_ERROR_STOP=1 -U postgres -d uni_journey
    Assert-LastExitCode "The credits already earned in front of the professor"

    # the university of the seed has neither a logo nor notices: an image of one pixel, and a notice to read
    "update academic.institution set logo = decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAAAAAA6fptVAAAACklEQVR4nGNgAAAAAgABSK+kcQAAAABJRU5ErkJggg==', 'base64'),
       logo_type = 'image/png', logo_version = 'scan';
     insert into academic.institution_notices (id, level, text_it, text_en, starts_on, ends_on)
     values (gen_random_uuid(), 'INFO', 'scan', 'scan', current_date, current_date + 1)" |
        docker compose -f $composeFile exec -T postgres psql -q -v ON_ERROR_STOP=1 -U postgres -d uni_journey
    Assert-LastExitCode "The logo and the notice of the university"

    $roles = [ordered]@{
        student   = @{
            Username = "brant.bjork@unijourney.test"
            Examples = {
                param($account)
                $outcome = Get-Id $account "examination-outcome" "outcomes"
                @{
                    "/api/v1/examination-appeal/{id}/booking#id"  = Get-Id $account "examination-appeal/available" "appeals"
                    "/api/v1/examination-outcome/{id}#id"         = $outcome
                    "/api/v1/examination-outcome/{id}/resolve#id" = $outcome
                    "/api/v1/student/degree-changes/{id}#id"             = $draft
                    "/api/v1/student/degree-changes/{id}/submission#id"  = $draft
                    "/api/v1/student/degree-changes/{id}/withdrawal#id"  = $draft
                    "/api/v1/student/degree-changes/{id}/confirmation#id" = $draft
                    "/api/v1/student/degree-changes/{id}/attachments#id" = $draft
                    "/api/v1/student/degree-changes/{id}/attachments/{attachmentId}#id" = $closed
                    attachmentId = $file
                    outcomeId = $outcome; slotId = $slot; register = "100001"; type = "transcript"; lang = "it"
                    degreeCourse = "INGEGNERIA GESTIONALE MAGISTRALE"; degreeCourseName = "INGEGNERIA GESTIONALE"
                    replacing = "lean production"; replacingDegreeCourse = "INGEGNERIA GESTIONALE MAGISTRALE"
                }
            }
        }
        professor = @{
            Username = "marco.esposito@unijourney.test"
            Examples = {
                param($account)
                # two different ones: the operation on "id" may delete it
                # (the draft and the duty that opens it are in the seed, V1024)
                @{ "/api/v1/teaching/curricula/{id}/draft#id" = "77777777-0000-4000-8000-000000000001"
                   "/api/v1/teaching/degree-changes/{id}#id" = $submitted
                   "/api/v1/teaching/degree-changes/{id}/acceptance#id" = $submitted
                   "/api/v1/teaching/degree-changes/{id}/rejection#id" = $submitted
                   "/api/v1/teaching/degree-changes/{id}/attachments/{attachmentId}#id" = $submitted
                   "/api/v1/teaching/credit-recognitions/{id}#id" = $credits
                   "/api/v1/teaching/credit-recognitions/{id}/recognition#id" = $credits
                   "/api/v1/teaching/credit-recognitions/{id}/rejection#id" = $credits
                   attachmentId = $evidence
                   id = Get-Id $account "teaching/appeals" "appeals" 1; appealId = Get-Id $account "teaching/appeals" "appeals"; register = "100001"; degreeCourse = "INGEGNERIA GESTIONALE"; degreeCourseName = "INGEGNERIA GESTIONALE" }
            }
        }
    }
    foreach ($role in @($roles.Keys | Where-Object { -not $EdgeOnly })) {
        Write-Host "🔎 2/3 API: attacks as a $role (a few minutes)"
        $account = Connect-Account $roles[$role].Username
        Write-ApiDescription $role (& $roles[$role].Examples $account) "$work/$role-api.json"
        (Get-Content "$PSScriptRoot/zap/api.yaml" -Raw).Replace("@ROLE@", $role).Replace("@SESSION@", $account.Session).Replace("@CSRF@", $account.Csrf) |
            Set-Content "$work/$role.yaml"
        Invoke-Zap $role

        # Before attacking, ZAP called every operation once: a read that fails there means that the attacks
        # on it stopped at the door, and "no findings" would say nothing about it
        $calls = @((Get-Content "$work/$role.har" -Raw | ConvertFrom-Json).log.entries | Where-Object { $_.request.url -like "*/api/v1/*" })
        $unread = @($calls | Where-Object { $_.request.method -eq "GET" -and $_.response.status -ne 200 })
        $unread | ForEach-Object { Write-Host "❌ $role could not read $($_.request.url) ($($_.response.status)): give its parameters a value in dynamic-scan.ps1" }
        Write-Host "   $($calls.Count) operations called, $(@($calls | Where-Object { $_.response.status -lt 300 }).Count) succeeded before the attacks"
        if ($unread -or $calls.Count -eq 0) { $failed += "$role coverage" }
    }

    Write-Host "🔎 3/3 Server errors in the backend's log"
    # an attacker's input is the caller's mistake (4xx): a 5xx, or an ERROR, is a case the code did not expect
    $errors = @(docker compose -f $composeFile logs --no-log-prefix --no-color backend | Select-String -CaseSensitive -Pattern "^\S+ \S+ .* ERROR | -> 5\d\d ")
    Assert-LastExitCode "docker compose logs"
    if ($errors) {
        $errors | ForEach-Object { $_.Line -replace "^\S+ \S+ (\[[^\]]*\] )*", "" -replace "/\d+", "/N" } | Group-Object | Sort-Object Count -Descending |
            Select-Object -First 20 | ForEach-Object { Write-Host "❌ $($_.Count) x $($_.Name.Substring(0, [Math]::Min(220, $_.Name.Length)))" }
        $failed += "server errors"
    }
    $rows += "| server errors | $($errors.Count) | | |"
}
finally {
    # the plans hold the session of a stack that is about to disappear
    Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue
    if ($Keep) { Write-Host "ℹ️ The stack is still running: docker compose -p unijourney-dast down --volumes" }
    else { docker compose -f $composeFile down --volumes --remove-orphans --timeout 5 *> $null }
}

$table = @("| Scan | High | Medium | Low |", "|---|---|---|---|") + $rows
$table | Write-Host
if ($env:GITHUB_STEP_SUMMARY) { $table | Add-Content $env:GITHUB_STEP_SUMMARY }
if ($failed) {
    Write-Host "🛑 Findings in: $($failed -join ', '). See maintenance/security/README.md"
    exit 1
}
Write-Host "✅ No findings."
