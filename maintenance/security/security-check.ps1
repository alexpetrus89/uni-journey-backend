# security-check.ps1
# Static security checks of this repository, the same on a developer's machine and in CI:
#
#   .\maintenance\security\security-check.ps1                 # secrets + code
#   .\maintenance\security\security-check.ps1 -Only secrets   # gitleaks: the whole Git history (seconds)
#   .\maintenance\security\security-check.ps1 -Only code      # Semgrep: the files as they are on disk
#   .\maintenance\security\security-check.ps1 -InstallHook    # gitleaks before every commit
#   .\maintenance\security\security-check.ps1 -Only images    # Trivy: known vulnerabilities in the stack's images
#
# "images" is not part of the default run: it reads about 20 images from their registries (nothing is
# kept on disk). CI runs it every week and when docker/ changes.
#
# It needs Docker only: each tool runs in a throwaway container (pinned by digest, limited memory,
# repository mounted read-only) and nothing stays running. Semgrep downloads its rules from
# semgrep.dev at every run; the code never leaves the machine (--metrics=off, no login).
# Exit code 1 = findings, or a tool that could not run (the message says which): never a silent pass. What to do with a finding: maintenance/security/README.md

param(
    [ValidateSet("all", "secrets", "code", "images")][string]$Only = "all",
    # CI: report only the findings that are not in this commit already (a new rule published on
    # semgrep.dev must not fail an unrelated pull request)
    [string]$Baseline = "",
    [switch]$InstallHook
)

$ErrorActionPreference = "Stop"
$gitleaks = "zricethezav/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f"
$semgrep = "semgrep/semgrep:1.190.0@sha256:7addb2e70ff1a67e571b3b5ace219c6148b3cb0ba533008a6e1cf5d6ef164402"
$trivy = "aquasec/trivy:0.77.0@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36"
$repository = (Resolve-Path "$PSScriptRoot/../..").Path

if ($InstallHook) {
    git -C $repository config core.hooksPath .githooks
    if ($LASTEXITCODE -ne 0) { throw "git config failed." }
    Write-Host "✅ gitleaks now checks the staged changes before every commit (undo: git config --unset core.hooksPath)."
    return
}

docker info --format '{{.ServerVersion}}' *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker is not running: start Docker Desktop and try again." }

# safe.directory: inside the container the files belong to another user, Git would refuse them
$gitTrust = @("-e", "GIT_CONFIG_COUNT=1", "-e", "GIT_CONFIG_KEY_0=safe.directory", "-e", "GIT_CONFIG_VALUE_0=*")
$failed = @()

if ($Only -in "all", "secrets") {
    Write-Host "🔎 Secrets in the Git history (gitleaks)"
    docker run --rm --network none --memory 1g @gitTrust -v "${repository}:/src:ro" $gitleaks git /src --redact --no-banner --exit-code 3
    if ($LASTEXITCODE -eq 3) { $failed += "secrets" }
    elseif ($LASTEXITCODE -ne 0) { throw "gitleaks could not run (exit code $LASTEXITCODE): nothing was checked." }
}

if ($Only -in "all", "code") {
    Write-Host "🔎 Code and configuration (Semgrep)"
    $options = @("scan", "--error", "--metrics=off", "--disable-version-check", "--jobs", "2")
    $options += @("--config", "p/java", "--config", "p/owasp-top-ten", "--config", "p/security-audit", "--config", "p/dockerfile")
    # Rules that do not fit nginx.conf, reviewed one by one on 2026-12-28 (reasons in the README)
    $options += @(
        "--exclude-rule", "generic.nginx.security.request-host-used.request-host-used",
        "--exclude-rule", "generic.nginx.security.missing-internal.missing-internal",
        "--exclude-rule", "generic.nginx.security.missing-ssl-version.missing-ssl-version",
        "--exclude-rule", "generic.nginx.security.possible-h2c-smuggling.possible-nginx-h2c-smuggling"
    )
    # Semgrep checks the baseline out into a temporary worktree, so .git must be writable then
    $mount = "${repository}:/src:ro"
    if ($Baseline) {
        $options += @("--baseline-commit", $Baseline)
        $mount = "${repository}:/src"
    }
    docker run --rm --memory 3g @gitTrust -v $mount -w /src $semgrep semgrep @options .
    if ($LASTEXITCODE -eq 1) { $failed += "code" }
    elseif ($LASTEXITCODE -ne 0) { throw "Semgrep could not run (exit code $LASTEXITCODE): is semgrep.dev reachable?" }
}

if ($Only -eq "images") {
    Write-Host "🔎 Known vulnerabilities in the images of the local stack (Trivy)"
    # The images as Compose resolves them; those built here are left out (their bases are scanned: the
    # backend image by its own CI job, the postgres one as postgres:<version>)
    $images = docker compose -f "$repository/docker/compose.yaml" --profile "*" config --images |
        Where-Object { $_ -notmatch "^unijourney[-/]" } | Sort-Object -Unique
    if ($LASTEXITCODE -ne 0 -or -not $images) { throw "docker compose could not list the images: nothing was checked." }
    # and what only the cluster runs (deploy/): cert-manager, Reloader, Flux. The others are the same as above
    $certManager = [regex]::Match((Get-Content "$repository/deploy/cluster/cluster.ps1" -Raw), 'certManagerVersion = "(\S+)"').Groups[1].Value
    $reloader = [regex]::Match((Get-Content "$repository/deploy/data/values.yaml" -Raw), 'image: (stakater/\S+)').Groups[1].Value
    $flux = @([regex]::Matches((Get-Content "$repository/deploy/gitops/cluster/flux.yaml" -Raw), 'image: (ghcr\.io/fluxcd/\S+)') | ForEach-Object { $_.Groups[1].Value })
    if (-not $certManager -or -not $reloader -or -not $flux) { throw "The versions of cert-manager, Reloader and Flux were not found: nothing was checked." }
    $images = @($images) + $reloader + $flux + ("controller", "webhook", "cainjector" | ForEach-Object { "quay.io/jetstack/cert-manager-${_}:$certManager" })

    $reports = Join-Path ([System.IO.Path]::GetTempPath()) "uj-trivy-$([guid]::NewGuid())"
    New-Item -ItemType Directory $reports | Out-Null
    try {
        # One container for all: the vulnerability databases are downloaded once, then three images
        # at a time are read (cache in memory: the one on disk admits a single process)
        $scan = 'trivy image --quiet --download-db-only && trivy image --quiet --download-java-db-only || exit 1; ' +
            'n=0; for image in "$@"; do n=$((n+1)); echo "$n $image"; done | xargs -P 3 -n 2 sh -c ''echo "   $1"; ' +
            'trivy image --quiet --cache-backend memory --skip-db-update --skip-java-db-update --image-src remote ' +
            '--scanners vuln --severity HIGH,CRITICAL --timeout 10m --ignorefile /security/accepted-image-risks.yaml ' +
            '--show-suppressed --format json --output /reports/$0.json "$1"'''
        docker run --rm --memory 3g -v "${repository}/maintenance/security:/security:ro" -v "${reports}:/reports" `
            --entrypoint sh $trivy -c $scan scan @images
        if ($LASTEXITCODE -ne 0) { throw "Trivy could not scan every image (exit code $LASTEXITCODE)." }

        $rows = @(); $open = @()
        for ($i = 1; $i -le @($images).Count; $i++) {
            $report = Get-Content "$reports/$i.json" -Raw | ConvertFrom-Json
            $found = @($report.Results | ForEach-Object { $_.Vulnerabilities } | Where-Object { $_ })
            $accepted = @($report.Results | ForEach-Object { $_.ExperimentalModifiedFindings } | Where-Object { $_.Finding.Severity -eq "CRITICAL" })
            $critical = @($found | Where-Object { $_.Severity -eq "CRITICAL" -and $_.FixedVersion })
            $rows += "| $($report.ArtifactName) | $($critical.Count) | $($accepted.Count) | $(@($found | Where-Object { $_.Severity -eq "HIGH" -and $_.FixedVersion }).Count) | $(@($found | Where-Object { -not $_.FixedVersion }).Count) |"
            $open += $critical | ForEach-Object { "$($report.ArtifactName): $($_.VulnerabilityID) in $($_.PkgName) $($_.InstalledVersion), fixed in $($_.FixedVersion)" }
        }
    }
    finally { Remove-Item $reports -Recurse -Force -ErrorAction SilentlyContinue }

    $table = @("| Image | CRITICAL to handle | CRITICAL accepted | HIGH | without a fix |", "|---|---|---|---|---|") + $rows
    $table | Write-Host
    if ($env:GITHUB_STEP_SUMMARY) { $table | Add-Content $env:GITHUB_STEP_SUMMARY }
    if ($open) {
        $open | Sort-Object -Unique | ForEach-Object { Write-Host "❌ $_" }
        $failed += "images"
    }
}

if ($failed) {
    Write-Host "🛑 Findings in: $($failed -join ', '). See maintenance/security/README.md"
    exit 1
}
Write-Host "✅ No findings."
