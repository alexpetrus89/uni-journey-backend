# verify-image.ps1
# Is this published image really ours? To run before starting one:
#
#   .\maintenance\release\verify-image.ps1 -Version 1.5.0                   # backend
#   .\maintenance\release\verify-image.ps1 -Version 1.5.0 -Image frontend
#   .\maintenance\release\verify-image.ps1 -Version 1.5.0 -Start            # backend: verify, pull, start
#
# The signature must say: these bytes were built by release.yml of our repository, for the tag
# v<Version>. An image that is unsigned, modified, built elsewhere, or an older signed release passed
# off as this version is refused: exit code 1, and nothing is pulled or started.
#
# A tag can be moved to another image at any time, a digest cannot: the tag is read once, and from
# there on the digest is what gets verified, pulled and started.
#
# -Start replaces the backend container and needs the stack without Spring Boot on the host
# (.\start.ps1 -InfraOnly). It needs Docker only: cosign runs in a throwaway container. How it works: docs/RELEASING.md

param(
    [Parameter(Mandatory)][ValidatePattern('^\d+\.\d+\.\d+$')][string]$Version,
    [ValidateSet("backend", "frontend")][string]$Image = "backend",
    [switch]$Start
)

$ErrorActionPreference = "Stop"
# the exit codes are read below, one by one
$PSNativeCommandUseErrorActionPreference = $false
if ($Start -and $Image -ne "backend") { throw "-Start is for the backend only: the local stack has no frontend container." }

$cosign = "gcr.io/projectsigstore/cosign:v3.1.7@sha256:14c59b6bf8c81a92558aef3628978860e0ca4997797cff8d1bb363d61266134d"
$name = "ghcr.io/alexpetrus89/uni-journey-$Image"
$signer = "https://github.com/alexpetrus89/uni-journey-$Image/.github/workflows/release.yml@refs/tags/v$Version"

docker info --format '{{.ServerVersion}}' *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker is not running: start Docker Desktop and try again." }

Write-Host "🔎 ${name}:$Version"
$digest = docker buildx imagetools inspect "${name}:$Version" --format '{{.Manifest.Digest}}'
if ($LASTEXITCODE -ne 0 -or $digest -notmatch '^sha256:[0-9a-f]{64}$') {
    throw "Image not found: was v$Version released, and is the package public on GitHub (docs/RELEASING.md)?"
}
$reference = "$name@$digest"
Write-Host "   $digest"

docker run --rm --memory 512m $cosign verify-attestation `
    --type slsaprovenance1 `
    --certificate-oidc-issuer "https://token.actions.githubusercontent.com" `
    --certificate-identity $signer $reference | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ NOT verified (reason above): do not start this image." -ForegroundColor Red
    exit 1
}
Write-Host "✅ Built by release.yml of uni-journey-$Image for v$Version, and not modified since."
Write-Host "   $reference"

if ($Start) {
    $compose = (Resolve-Path "$PSScriptRoot/../../docker/compose.yaml").Path
    $env:BACKEND_IMAGE = $reference
    try {
        docker pull $reference
        if ($LASTEXITCODE -ne 0) { throw "The image could not be pulled: nothing was started." }
        # --no-build: without it Compose could build the sources on disk instead
        docker compose -f $compose --profile app up -d --no-build --no-deps --wait backend
        if ($LASTEXITCODE -ne 0) { throw "The backend did not become healthy: docker logs unijourney-backend" }
    }
    finally { Remove-Item Env:BACKEND_IMAGE }
    Write-Host "✅ The backend runs from the verified image. Back to the sources: docker rm -f unijourney-backend, then start.ps1"
}
