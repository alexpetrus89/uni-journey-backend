#Requires -Version 7
<#
.SYNOPSIS
    The cluster's Vault: first start, unsealing after a restart, the secrets of an environment.

.DESCRIPTION
    init                 once: creates Vault's keys and SHOWS THEM ONCE, turns the audit log on, lets the
                         cluster's pods sign in with their Kubernetes identity
    unseal               after every restart of the cluster or of Vault: asks for the unseal key
    environment <name>   the secrets of one environment (= one namespace): generates what is missing, never
                         replaces what is there. The data chart must be installed: until this runs, its
                         pods wait
    grafana              the password of Grafana's administrator: generates it the first time, then SHOWS IT. The
                         observability chart must be installed: until this runs, Grafana waits
    set <name> <KEY>     asks for one of the backend's secrets, such as GOOGLE_CLIENT_SECRET, and stores it
    status               sealed or not

    "init", "environment" and "grafana" are safe to repeat. The unseal key and the root token are asked for, or read from
    VAULT_UNSEAL_KEY and VAULT_TOKEN. They travel on standard input, never on a command line.

.EXAMPLE
    .\deploy\platform\vault.ps1 unseal
.EXAMPLE
    .\deploy\platform\vault.ps1 environment staging
#>
param(
    [Parameter(Mandatory, Position = 0)][ValidateSet("init", "unseal", "environment", "grafana", "set", "status")][string]$Action,
    # what follows becomes part of names in Vault and in Kubernetes
    [Parameter(Position = 1)][ValidatePattern('^([a-z][a-z0-9-]{0,30})?$')][string]$Name = "",
    [Parameter(Position = 2)][ValidatePattern('^([A-Z][A-Z0-9_]*)?$')][string]$Key = "",
    [string]$Context = "k3d-unijourney",
    # where the chart deploy/platform is installed
    [string]$Namespace = "platform"
)

$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $false
$policies = Join-Path $PSScriptRoot ".." ".." "docker" "vault"

function Stop-WithMessage([string]$Message) {
    Write-Host "❌ $Message"
    exit 1
}

# Runs a script in Vault's pod. Its first line of input is the token; what follows, if anything, is for the command.
# tr: PowerShell on Windows ends lines with CR LF, and the CR would become part of the token
function Invoke-Vault([string]$Command, [string]$InputText = "") {
    "$token`n$InputText" | kubectl --context $Context -n $namespace exec -i vault-0 -c vault -- `
        sh -c "tr -d '\r' | { IFS= read -r VAULT_TOKEN; export VAULT_TOKEN; $Command; }"
    if ($LASTEXITCODE -ne 0) { Stop-WithMessage "Vault refused: $Command" }
}

function Get-VaultStatus {
    $json = kubectl --context $Context -n $namespace exec vault-0 -c vault -- vault status -format=json 2>$null
    # exit code 2 = sealed, with a full answer all the same
    if (-not $json) { Stop-WithMessage "Vault does not answer: kubectl -n $namespace get pods" }
    return $json | ConvertFrom-Json
}

function Read-Secret([string]$Prompt, [string]$Variable) {
    $value = [Environment]::GetEnvironmentVariable($Variable)
    if ($value) { return $value.Trim() }
    return [System.Net.NetworkCredential]::new("", (Read-Host $Prompt -AsSecureString)).Password.Trim()
}

function New-RandomBytes { return [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32) }
# base64url: no character that a configuration file or an address would need escaped
function New-Password { return [Convert]::ToBase64String((New-RandomBytes)).TrimEnd("=").Replace("+", "-").Replace("/", "_") }

function Open-Vault([string]$UnsealKey) {
    $status = "$UnsealKey`n" | kubectl --context $Context -n $namespace exec -i vault-0 -c vault -- `
        sh -c 'IFS= read -r key; printf %s "$key" | tr -d "\r" | vault write -format=json sys/unseal key=-'
    if ($LASTEXITCODE -ne 0 -or ($status | ConvertFrom-Json).sealed) { Stop-WithMessage "Vault is still sealed: wrong key?" }
    Write-Host "✅ Vault is open. What was waiting for it starts within a minute."
}

# Public: how the pods recognise Vault. They wait for it
function Publish-VaultAuthority([string]$Target) {
    $authority = kubectl --context $Context -n $namespace get secret vault-tls -o "jsonpath={.data.ca\.crt}"
    @{
        apiVersion = "v1"; kind = "ConfigMap"; metadata = @{ name = "vault-ca"; namespace = $Target }
        data = @{ "ca.crt" = [Text.Encoding]::ASCII.GetString([Convert]::FromBase64String($authority)) }
    } | ConvertTo-Json | kubectl --context $Context apply -f - | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-WithMessage "The cluster refused the ConfigMap vault-ca in $Target." }
}

switch ($Action) {
    "status" {
        $status = Get-VaultStatus
        "initialised: $($status.initialized)   sealed: $($status.sealed)   version: $($status.version)"
    }
    "unseal" {
        $status = Get-VaultStatus
        if (-not $status.initialized) { Stop-WithMessage "Vault has never been started: .\deploy\platform\vault.ps1 init" }
        if (-not $status.sealed) { Write-Host "✅ Vault is already open."; return }
        Open-Vault (Read-Secret "Unseal key" "VAULT_UNSEAL_KEY")
    }
    "init" {
        if ((Get-VaultStatus).initialized) {
            $token = Read-Secret "Root token" "VAULT_TOKEN"
        } else {
            # One key, not the usual five with a quorum of three: shares protect from one dishonest person among
            # several, and here one person would hold them all
            $keys = kubectl --context $Context -n $namespace exec vault-0 -c vault -- vault operator init -key-shares=1 -key-threshold=1 -format=json |
                ConvertFrom-Json
            if (-not $keys) { Stop-WithMessage "Vault did not create its keys." }
            Write-Host "🔑 Write these two down in your password manager NOW. Nobody can show them again."
            Write-Host "   Without the unseal key, everything in Vault is lost at the next restart."
            "Unseal key: $($keys.unseal_keys_b64[0])"
            "Root token: $($keys.root_token)"
            $token = $keys.root_token
            Open-Vault $keys.unseal_keys_b64[0]
        }
        Invoke-Vault "vault audit list -format=json 2>/dev/null | grep -q '`"stdout/`"' || vault audit enable -path=stdout file file_path=stdout"
        Invoke-Vault "vault auth list -format=json | grep -q '`"kubernetes/`"' || vault auth enable kubernetes"
        # Vault checks each token with the API server, using its own pod's identity
        Invoke-Vault "vault write auth/kubernetes/config kubernetes_host=https://kubernetes.default.svc"
        Write-Host "✅ Vault is ready. Next: .\deploy\platform\vault.ps1 environment <name>"
    }
    "set" {
        if (-not $Name -or -not $Key) { Stop-WithMessage "Which one? .\deploy\platform\vault.ps1 set staging GOOGLE_CLIENT_SECRET" }
        $token = Read-Secret "Root token" "VAULT_TOKEN"
        $value = [System.Net.NetworkCredential]::new("", (Read-Host $Key -AsSecureString)).Password.Trim()
        if (-not $value) { Stop-WithMessage "Empty: nothing changed." }
        Invoke-Vault "vault kv patch kv-$Name/uni-journey/backend - > /dev/null" (@{ $Key = $value } | ConvertTo-Json -Compress)
        Write-Host "✅ Stored. The backend reads it at its start: kubectl -n $Name rollout restart deployment/backend"
    }
    "grafana" {
        # the namespace of deploy/observability
        $target = $Name ? $Name : "observability"
        if ((Get-VaultStatus).sealed) { Stop-WithMessage "Vault is sealed: .\deploy\platform\vault.ps1 unseal" }
        kubectl --context $Context get namespace $target -o name 2>$null | Out-Null
        if ($LASTEXITCODE -ne 0) { Stop-WithMessage "No namespace ${target}: install the observability first." }
        $token = Read-Secret "Root token" "VAULT_TOKEN"
        $kv = "kv-$target"
        Invoke-Vault "vault secrets list -format=json | grep -q '`"$kv/`"' || vault secrets enable -path=$kv -version=2 kv"
        # never replaces the one that is there
        Invoke-Vault "vault kv metadata get $kv/uni-journey/grafana > /dev/null 2>&1 || vault kv put -cas=0 $kv/uni-journey/grafana - > /dev/null" `
            (@{ password = New-Password } | ConvertTo-Json -Compress)
        Invoke-Vault "vault policy write $target-grafana -" "path `"$kv/data/uni-journey/grafana`" { capabilities = [`"read`"] }"
        Invoke-Vault ("vault write auth/kubernetes/role/$target-grafana bound_service_account_names=grafana " +
            "bound_service_account_namespaces=$target audience=vault token_policies=$target-grafana token_ttl=5m token_max_ttl=10m")
        Publish-VaultAuthority $target
        Write-Host "🔑 Grafana, user admin. For your password manager:"
        "Password: $(Invoke-Vault "vault kv get -field=password $kv/uni-journey/grafana")"
    }
    "environment" {
        if (-not $Name) { Stop-WithMessage "Which environment? .\deploy\platform\vault.ps1 environment staging" }
        if ((Get-VaultStatus).sealed) { Stop-WithMessage "Vault is sealed: .\deploy\platform\vault.ps1 unseal" }
        $kv = "kv-$Name"
        $database = "database-$Name"

        # Made by cert-manager when the data chart is installed. Vault checks with it that it talks to this
        # environment's PostgreSQL
        $deadline = (Get-Date).AddMinutes(2)
        while (-not ($authority = kubectl --context $Context -n $Name get secret internal-ca -o "jsonpath={.data.ca\.crt}" 2>$null)) {
            if ((Get-Date) -gt $deadline) { Stop-WithMessage "No certificates in namespace ${Name}: install the data chart (deploy/data) first." }
            Start-Sleep -Seconds 2
        }
        $authority = [Text.Encoding]::ASCII.GetString([Convert]::FromBase64String($authority))
        $token = Read-Secret "Root token" "VAULT_TOKEN"

        Write-Host "🔐 Secrets of $Name"
        Invoke-Vault "vault secrets list -format=json | grep -q '`"$kv/`"' || vault secrets enable -path=$kv -version=2 kv"
        Invoke-Vault "vault secrets list -format=json | grep -q '`"$database/`"' || vault secrets enable -path=$database database"
        $generated = [ordered]@{
            "postgres-admin" = @{ username = "postgres"; password = New-Password; vault_admin_password = New-Password }
            "redis"          = @{ REDIS_USERNAME = "uni-journey-backend"; REDIS_PASSWORD = New-Password }
            "rabbitmq"       = @{ RABBITMQ_STOMP_USERNAME = "uni-journey-backend"; RABBITMQ_STOMP_PASSWORD = New-Password }
            # "not-configured": sign-in with Google or GitHub and real mail stay off until someone writes the real
            # values (docs/runbooks/kubernetes.md)
            "backend"        = @{
                MFA_ENCRYPTION_KEY = [Convert]::ToBase64String((New-RandomBytes))
                EMAIL_USERNAME = "no-reply@unijourney.test"; MAIL_USERNAME = "not-configured"; MAIL_PASSWORD = "not-configured"
                GOOGLE_CLIENT_ID = "not-configured"; GOOGLE_CLIENT_SECRET = "not-configured"
                GITHUB_CLIENT_ID = "not-configured"; GITHUB_CLIENT_SECRET = "not-configured"
            }
        }
        foreach ($secret in $generated.Keys) {
            # cas=0: Vault itself writes only if nothing is there. An existing value is never replaced
            Invoke-Vault "vault kv metadata get $kv/uni-journey/$secret > /dev/null 2>&1 || vault kv put -cas=0 $kv/uni-journey/$secret - > /dev/null" `
                ($generated[$secret] | ConvertTo-Json -Compress)
        }

        Write-Host "🐘 Short-lived users for the database"
        # No check of the connection: PostgreSQL is waiting for its own password, written just above
        $settings = @{
            plugin_name             = "postgresql-database-plugin"
            connection_url          = "postgresql://{{username}}:{{password}}@postgres.${Name}:5432/uni_journey?sslmode=verify-full"
            tls_ca                  = $authority.ReplaceLineEndings("`n")
            allowed_roles           = "uni-journey-backend"
            password_authentication = "scram-sha-256"
            username                = "vault_admin"
            password                = "@PASSWORD@"
            verify_connection       = $false
        } | ConvertTo-Json -Compress
        # The password never leaves Vault's pod. The generated ones hold no character special to sed
        Invoke-Vault "password=`$(vault kv get -field=vault_admin_password $kv/uni-journey/postgres-admin) && sed `"s|@PASSWORD@|`$password|`" | vault write $database/config/uni-journey -" $settings
        Invoke-Vault "vault write $database/roles/uni-journey-backend -" (Get-Content -Raw (Join-Path $policies "database" "uni-journey-backend-role.json"))

        Write-Host "🪪 Who may read what"
        # the policies of the Compose stack, on this environment's paths
        $policyFiles = [ordered]@{
            postgres = "postgres-bootstrap-policy.hcl"; redis = "redis-bootstrap-policy.hcl"
            rabbitmq = "rabbitmq-bootstrap-policy.hcl"; backend = "uni-journey-backend-policy.hcl"
        }
        foreach ($service in $policyFiles.Keys) {
            $policy = (Get-Content -Raw (Join-Path $policies $policyFiles[$service])).
                Replace('path "secret/', "path `"$kv/").Replace('path "database/', "path `"$database/")
            Invoke-Vault "vault policy write $Name-$service -" $policy
            # The backend's token is renewed for as long as it runs: its database users live with it. The others
            # sign in once, at the start
            $life = $service -eq "backend" ? "token_period=1h" : "token_ttl=5m token_max_ttl=10m"
            Invoke-Vault ("vault write auth/kubernetes/role/$Name-$service bound_service_account_names=$service " +
                "bound_service_account_namespaces=$Name audience=vault token_policies=$Name-$service $life")
        }

        Publish-VaultAuthority $Name
        Write-Host "✅ $Name can start: its pods stop waiting within a minute."
    }
}
