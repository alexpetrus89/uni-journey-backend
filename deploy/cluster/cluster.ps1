#Requires -Version 7
<#
.SYNOPSIS
    The local Kubernetes cluster: creates or starts it, stops it, deletes it, reports its memory.

.DESCRIPTION
    up      creates the cluster, or starts it again if it exists; waits until it is ready
    stop    frees the memory, keeps everything
    delete  removes the cluster with ALL its data (the Compose stack's volumes are never touched)
    status  memory of the PC, of Docker, of the cluster and of each pod

    The cluster and the Compose stack use the same ports and more memory together than a laptop has:
    "up" refuses to start while the Compose stack runs.

    Needs Docker and PowerShell 7. k3d itself is downloaded once into deploy/cluster/bin, at a fixed
    version, and used only if its SHA-256 is the one written here.

.EXAMPLE
    .\deploy\cluster\cluster.ps1 up
#>
param(
    [Parameter(Mandatory, Position = 0)][ValidateSet("up", "stop", "delete", "status")][string]$Action,
    # more arguments for "k3d cluster create", for machines that need them
    [string[]]$K3dArgs = @()
)

$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $false

$cluster = "unijourney"
$node = "k3d-$cluster-server-0"
$k3dVersion = "v5.9.0"
$k3dSha256 = @{
    "windows-amd64.exe" = "49d0b9c796f5b8ba6f58a1dd5469e8b7b34bf9b6ce9078633eedb2789680a034"
    "linux-amd64"       = "06d8f25bc3a971c4eb29e0ff08429b180402db0f4dec838c9eac427e296800a0"
}

# the images inside it are scanned by maintenance/security/security-check.ps1
$certManagerVersion = "v1.22.0"
$certManagerSha256 = "31988d40b809e2a07393c3fbcb954601bc262fb50e2c6bfb394f8acf57a348fd"

function Stop-WithMessage([string]$Message) {
    Write-Host "❌ $Message"
    exit 1
}

function Get-K3d {
    $platform = $IsWindows ? "windows-amd64.exe" : "linux-amd64"
    $path = Join-Path $PSScriptRoot "bin" "k3d-$k3dVersion-$platform"
    if (-not (Test-Path $path)) {
        Write-Host "⬇️ k3d $k3dVersion"
        New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
        $ProgressPreference = "SilentlyContinue"
        Invoke-WebRequest "https://github.com/k3d-io/k3d/releases/download/$k3dVersion/k3d-$platform" -OutFile "$path.part"
        Move-Item "$path.part" $path
    }
    # at every run, not only after the download: the file stays on the disk
    if ((Get-FileHash $path -Algorithm SHA256).Hash -ne $k3dSha256[$platform]) {
        Remove-Item $path
        Stop-WithMessage "k3d is not the file its authors published: deleted. Run the script again."
    }
    if (-not $IsWindows) { chmod +x $path }
    return $path
}

function Get-DockerInfo {
    $json = docker info --format '{{json .}}' 2>$null
    if ($LASTEXITCODE -ne 0 -or -not $json) { Stop-WithMessage "Docker does not answer. Start Docker Desktop and try again." }
    return $json | ConvertFrom-Json
}

# "" = no such cluster, otherwise the state of its container (running, exited ...)
function Get-NodeState { return [string](docker ps -a --filter "name=^/$node$" --format '{{.State}}') }

function Invoke-Kubectl { docker exec $node kubectl @args }

# k3s, starting again, sometimes loses the node's name in the cluster's DNS, which does not start without it, until the
# node next changes: up to 5 minutes. This changes it
function Repair-Dns {
    if (-not (Invoke-Kubectl -n kube-system get configmap coredns -o "jsonpath={.data.NodeHosts}" 2>$null)) {
        Invoke-Kubectl annotate node $node "unijourney/started=$(Get-Date -Format yyyyMMddHHmmss)" --overwrite *> $null
    }
}

function Wait-Cluster {
    # Traefik arrives last: k3s installs it with a job, after the node is ready
    $deadline = (Get-Date).AddMinutes(5)
    foreach ($deployment in "coredns", "metrics-server", "traefik") {
        while ($true) {
            Invoke-Kubectl -n kube-system rollout status "deployment/$deployment" --timeout=10s *> $null
            if ($LASTEXITCODE -eq 0) { break }
            if ((Get-Date) -gt $deadline) {
                Invoke-Kubectl get pods -A
                Invoke-Kubectl get events -A --field-selector type=Warning
                Stop-WithMessage "$deployment is not ready after 5 minutes."
            }
            if ($deployment -eq "coredns") { Repair-Dns }
            Start-Sleep -Seconds 2
        }
    }
}

# Traefik as we want it (traefik.yaml). At every "up": a cluster made before a change gets it too
function Set-Edge {
    Get-Content "$PSScriptRoot/traefik.yaml" -Raw | docker exec -i $node kubectl apply -f - | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-WithMessage "Traefik's settings were refused (deploy/cluster/traefik.yaml)." }
    # k3s restarts Traefik with them: ready when Traefik has taken charge of its class
    foreach ($i in 1..60) {
        if ((Invoke-Kubectl get gatewayclass traefik -o "jsonpath={.status.conditions[?(@.type=='Accepted')].status}" 2>$null) -eq "True") { return }
        Start-Sleep -Seconds 2
    }
    Stop-WithMessage "Traefik does not serve the Gateway API after 2 minutes: kubectl logs -n kube-system deployment/traefik"
}

# cert-manager makes and renews every certificate in the cluster. At every "up", but it is downloaded only when missing
# or of another version
function Set-CertManager {
    $installed = Invoke-Kubectl -n cert-manager get deployment cert-manager-webhook -o "jsonpath={.metadata.labels.app\.kubernetes\.io/version}" 2>$null
    if ($installed -ne $certManagerVersion) {
        Write-Host "⬇️ cert-manager $certManagerVersion"
        $file = New-TemporaryFile
        try {
            $ProgressPreference = "SilentlyContinue"
            Invoke-WebRequest "https://github.com/cert-manager/cert-manager/releases/download/$certManagerVersion/cert-manager.yaml" -OutFile $file
            if ((Get-FileHash $file -Algorithm SHA256).Hash -ne $certManagerSha256) {
                Stop-WithMessage "cert-manager is not the file its authors published: nothing was installed."
            }
            # copied, not piped: PowerShell would re-encode a megabyte of text
            docker cp --quiet $file "${node}:/tmp/cert-manager.yaml"
            Invoke-Kubectl apply -f /tmp/cert-manager.yaml | Out-Null
            if ($LASTEXITCODE -ne 0) { Stop-WithMessage "The cluster refused cert-manager." }
        } finally { Remove-Item $file }
    }
    Invoke-Kubectl -n cert-manager wait deployment --all --for=condition=Available --timeout=300s | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-WithMessage "cert-manager does not start: kubectl -n cert-manager get pods" }
}

function Show-Status {
    $docker = Get-DockerInfo
    if ($IsWindows) {
        $computer = Get-CimInstance Win32_OperatingSystem
        "PC      {0:N1} GB, {1:N1} free" -f ($computer.TotalVisibleMemorySize / 1MB), ($computer.FreePhysicalMemory / 1MB)
    }
    "Docker  {0:N1} GB, {1} CPUs, cgroup v{2}" -f ($docker.MemTotal / 1GB), $docker.NCPU, $docker.CgroupVersion
    $state = Get-NodeState
    if ($state -ne "running") {
        "Cluster " + ($state ? "stopped" : "not created")
        return
    }
    $meminfo = @{}
    foreach ($line in docker exec $node cat /proc/meminfo) { if ($line -match '^(\w+):\s+(\d+)') { $meminfo[$Matches[1]] = [double]$Matches[2] } }
    "Cluster {0}" -f (docker stats --no-stream --format '{{.MemUsage}}' $node)
    "Left    {0:N1} GB available in Docker" -f ($meminfo["MemAvailable"] / 1MB)
    ""
    # the first figures come about a minute after the start
    Invoke-Kubectl top pods -A --sort-by=memory
}

switch ($Action) {
    "up" {
        $docker = Get-DockerInfo
        if ($docker.CgroupVersion -ne "2" -and -not $K3dArgs) {
            Stop-WithMessage "Docker uses cgroup v1, which Kubernetes has refused since 1.35. Update WSL (wsl --update), then restart Docker Desktop."
        }
        if (docker ps -q --filter "label=com.docker.compose.project=unijourney") {
            Stop-WithMessage "The Compose stack is running: stop it first (its data stays).`n   docker compose -f docker/compose.yaml --profile '*' stop"
        }
        if ($docker.MemTotal -lt 5GB) {
            Write-Host ("⚠️ Docker has {0:N1} GB: the empty cluster fits, the application may not (docs/runbooks/kubernetes.md)." -f ($docker.MemTotal / 1GB))
        }
        $k3d = Get-K3d
        if (Get-NodeState) { & $k3d cluster start $cluster --wait --timeout 180s }
        else { & $k3d cluster create --config "$PSScriptRoot/k3d.yaml" @K3dArgs }
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "k3d failed (exit code $LASTEXITCODE)." }
        Write-Host "⏳ Waiting for the services of the cluster (up to 5 minutes the first time, they are downloaded) ..."
        Wait-Cluster
        Set-Edge
        Set-CertManager
        Write-Host "✅ The cluster is ready."
        Show-Status
    }
    "stop" {
        if (-not (Get-NodeState)) { Write-Host "No cluster."; return }
        & (Get-K3d) cluster stop $cluster
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "k3d failed (exit code $LASTEXITCODE)." }
    }
    "delete" {
        if (-not (Get-NodeState)) { Write-Host "No cluster."; return }
        [string]$answer = Read-Host "This deletes the cluster and all the data in it. Type DELETE to continue"
        if ($answer -cne "DELETE") { Write-Host "Cancelled."; return }
        & (Get-K3d) cluster delete $cluster
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "k3d failed (exit code $LASTEXITCODE)." }
    }
    "status" { Show-Status }
}
