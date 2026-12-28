# security-check.ps1
# Static security checks of this repository, the same on a developer's machine and in CI:
#
#   .\maintenance\security\security-check.ps1                 # secrets + code
#   .\maintenance\security\security-check.ps1 -Only secrets   # gitleaks: the whole Git history (seconds)
#   .\maintenance\security\security-check.ps1 -Only code      # Semgrep: the files as they are on disk
#   .\maintenance\security\security-check.ps1 -InstallHook    # gitleaks before every commit
#
# It needs Docker only: each tool runs in a throwaway container (pinned by digest, limited memory,
# repository mounted read-only) and nothing stays running. Semgrep downloads its rules from
# semgrep.dev at every run; the code never leaves the machine (--metrics=off, no login).
# Exit code 1 = findings, or a tool that could not run (the message says which): never a silent pass. What to do with a finding: maintenance/security/README.md

param(
    [ValidateSet("all", "secrets", "code")][string]$Only = "all",
    # CI: report only the findings that are not in this commit already (a new rule published on
    # semgrep.dev must not fail an unrelated pull request)
    [string]$Baseline = "",
    [switch]$InstallHook
)

$ErrorActionPreference = "Stop"
$gitleaks = "zricethezav/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f"
$semgrep = "semgrep/semgrep:1.190.0@sha256:7addb2e70ff1a67e571b3b5ace219c6148b3cb0ba533008a6e1cf5d6ef164402"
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

if ($Only -ne "code") {
    Write-Host "🔎 Secrets in the Git history (gitleaks)"
    docker run --rm --network none --memory 1g @gitTrust -v "${repository}:/src:ro" $gitleaks git /src --redact --no-banner --exit-code 3
    if ($LASTEXITCODE -eq 3) { $failed += "secrets" }
    elseif ($LASTEXITCODE -ne 0) { throw "gitleaks could not run (exit code $LASTEXITCODE): nothing was checked." }
}

if ($Only -ne "secrets") {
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

if ($failed) {
    Write-Host "🛑 Findings in: $($failed -join ', '). See maintenance/security/README.md"
    exit 1
}
Write-Host "✅ No findings."
