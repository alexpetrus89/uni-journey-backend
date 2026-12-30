#Requires -Version 7
<#
.SYNOPSIS
    Hands the local cluster over to Flux, which keeps it equal to what is written in Git.

.DESCRIPTION
    up            installs Flux and tells it where to look (deploy/gitops/cluster). Once: a new version of the
                  application, of the charts or of Flux itself then arrives without a command
    status        which commit runs, what is ready and what is not
    trust <name>  makes this Windows account trust the certificate of an environment's page. Once per environment
    stop <name>   turns an environment off, to free its memory (1 GB at rest, up to 4 under load). Its data stay. It is still off after a
                  restart of the cluster, until "start"
    start <name>  turns it on again, at the version that Git says now

    The cluster must be running (deploy/cluster/cluster.ps1 up). The first time, Vault needs a person too:
    docs/runbooks/kubernetes.md, "Staging".

.EXAMPLE
    .\deploy\gitops\gitops.ps1 up
.EXAMPLE
    .\deploy\gitops\gitops.ps1 trust staging
.EXAMPLE
    .\deploy\gitops\gitops.ps1 stop production
#>
param(
    [Parameter(Mandatory, Position = 0)][ValidateSet("up", "status", "trust", "stop", "start")][string]$Action,
    [Parameter(Position = 1)][ValidatePattern('^([a-z][a-z0-9-]{0,30})?$')][string]$Name = "",
    [string]$Context = "k3d-unijourney"
)

$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $false

function Stop-WithMessage([string]$Message) {
    Write-Host "❌ $Message"
    exit 1
}

function Invoke-Kubectl { kubectl --context $Context @args }

function Get-Releases([string]$Environment) {
    if (-not $Environment) { Stop-WithMessage "Which environment? .\deploy\gitops\gitops.ps1 $Action production" }
    $releases = Invoke-Kubectl -n $Environment get helmreleases -o name 2>$null
    if (-not $releases) { Stop-WithMessage "Nothing installed by Flux in ${Environment}: .\deploy\gitops\gitops.ps1 status" }
    return $releases
}

# Flux takes back what "kubectl" changes, but leaves alone who signs with another name
function Set-Suspended([string]$Environment, [string[]]$Releases, [bool]$Suspended) {
    $patch = @{ spec = @{ suspend = $Suspended } } | ConvertTo-Json -Compress
    Invoke-Kubectl -n flux-system patch kustomization.kustomize.toolkit.fluxcd.io $Environment --type=merge --field-manager=gitops -p $patch | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-WithMessage "Flux does not know the environment $Environment." }
    Invoke-Kubectl -n $Environment patch $Releases --type=merge --field-manager=gitops -p $patch | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-WithMessage "The cluster refused the change." }
}

switch ($Action) {
    "up" {
        $folder = Join-Path $PSScriptRoot "cluster"
        # Flux first: it brings the kinds of objects the second file is made of. Server-side: its definitions are too
        # long for the note that a plain "apply" leaves on each object
        Invoke-Kubectl apply --server-side --force-conflicts -f (Join-Path $folder "flux.yaml") | Out-Null
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "The cluster refused Flux. Is it running? .\deploy\cluster\cluster.ps1 up" }
        Write-Host "⏳ Flux is starting ..."
        Invoke-Kubectl wait crd -l app.kubernetes.io/part-of=flux --for=condition=Established --timeout=60s | Out-Null
        Invoke-Kubectl -n flux-system wait deployment --all --for=condition=Available --timeout=300s | Out-Null
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "Flux does not start: kubectl -n flux-system get pods" }
        Invoke-Kubectl apply --server-side --force-conflicts -f (Join-Path $folder "cluster.yaml") | Out-Null
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "The cluster refused deploy/gitops/cluster/cluster.yaml." }
        Write-Host "✅ Flux follows Git. What it is doing: .\deploy\gitops\gitops.ps1 status"
    }
    "status" {
        Invoke-Kubectl get "gitrepositories,kustomizations" -n flux-system
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "No Flux in this cluster: .\deploy\gitops\gitops.ps1 up" }
        ""
        Invoke-Kubectl get helmreleases -A
        ""
        Invoke-Kubectl get pods -A -l "app.kubernetes.io/name in (backend, edge, frontend, vault, postgres, redis, kafka, rabbitmq, mailpit, collector, intake, prometheus, loki, tempo, grafana)"
    }
    "stop" {
        # Flux first, or it would put back what the next line stops
        Set-Suspended $Name (Get-Releases $Name) $true
        Invoke-Kubectl -n $Name scale "deployment,statefulset" --all --replicas=0 | Out-Null
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "The cluster refused to stop $Name." }
        Write-Host "✅ $Name is off, its data stay. Again on: .\deploy\gitops\gitops.ps1 start $Name"
    }
    "start" {
        $releases = Get-Releases $Name
        Set-Suspended $Name $releases $false
        # Now, not at the next round. "force": the charts are the ones already installed, so by itself Flux would see nothing to do
        $now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
        Invoke-Kubectl -n $Name annotate $releases --overwrite "reconcile.fluxcd.io/requestedAt=$now" "reconcile.fluxcd.io/forceAt=$now" | Out-Null
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "The cluster refused to start $Name." }
        Write-Host "✅ $Name is starting, it takes about two minutes. Vault must be open: .\deploy\platform\vault.ps1 status"
    }
    "trust" {
        if (-not $Name) { Stop-WithMessage "Which environment? .\deploy\gitops\gitops.ps1 trust staging" }
        $encoded = Invoke-Kubectl -n $Name get secret browser-ca -o "jsonpath={.data.tls\.crt}" 2>$null
        if (-not $encoded) { Stop-WithMessage "No authority in ${Name} yet: .\deploy\gitops\gitops.ps1 status" }
        $file = Join-Path ([IO.Path]::GetTempPath()) "unijourney-$Name.crt"
        [IO.File]::WriteAllBytes($file, [Convert]::FromBase64String($encoded))
        $certificate = [Security.Cryptography.X509Certificates.X509Certificate2]::new($file)
        if (-not $IsWindows) {
            Write-Host "Add this certificate to the authorities your browser trusts: $file"
            return
        }
        $store = "Cert:\CurrentUser\Root"
        # those of clusters deleted since: nothing they signed is in use
        Get-ChildItem $store | Where-Object { $_.Subject -eq $certificate.Subject -and $_.Thumbprint -ne $certificate.Thumbprint } | Remove-Item
        if (-not (Test-Path "$store\$($certificate.Thumbprint)")) {
            Write-Host "Windows asks for a confirmation. SHA-1: $($certificate.Thumbprint)"
            Import-Certificate -FilePath $file -CertStoreLocation $store | Out-Null
        }
        Remove-Item $file
        Write-Host "✅ Trusted, for the names of this environment only. Restart the browser."
    }
}
