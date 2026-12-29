#Requires -Version 7
<#
.SYNOPSIS
    Issues or renews the development TLS certificates in docker/tls, signed by the local dev CA.
 
.DESCRIPTION
    Idempotent: a certificate is (re)issued only when it is missing, expires within -RenewDays
    days, no longer chains to the dev CA, or -Force is given. Otherwise nothing changes.
 
    The dev CA lives outside the repository (default $env:UNIJOURNEY_PKI, else $HOME\.unijourney\pki,
    created once by hand:
    see README.md). Its private key never leaves that folder: OpenSSL reads it only to sign and
    asks for its passphrase. Only the public ca.crt is copied here, for containers that must
    trust the CA.
 
.EXAMPLE
    .\docker\tls\new-dev-certs.ps1            # issue what is missing or about to expire
    .\docker\tls\new-dev-certs.ps1 -Force     # reissue everything
#>
[CmdletBinding()]
param(
    [string] $PkiDir = ($env:UNIJOURNEY_PKI ? $env:UNIJOURNEY_PKI : (Join-Path $HOME '.unijourney' 'pki')),
    [ValidateRange(1, 397)] [int] $Days = 180,
    [ValidateRange(1, 180)] [int] $RenewDays = 30,
    [switch] $Force
)
 
$ErrorActionPreference = 'Stop'
 
# Leaf certificates: name -> subjectAltName entries and extended key usage. A serverAuth
# certificate proves a server's name to its clients; a clientAuth one proves a client's identity to
# a server that asks for it (mutual TLS). The two are kept apart: a server's certificate is not
# accepted as a client one, and vice versa.
$Certificates = [ordered]@{
    edge                = @{ San = 'DNS:localhost, IP:127.0.0.1, IP:::1'; Usage = 'serverAuth' }
    backend             = @{ San = 'DNS:localhost, DNS:host.docker.internal, DNS:backend, DNS:unijourney-backend, IP:127.0.0.1'; Usage = 'serverAuth' }
    postgres            = @{ San = 'DNS:postgres, DNS:unijourney-postgres, DNS:localhost, IP:127.0.0.1'; Usage = 'serverAuth' }
    redis               = @{ San = 'DNS:redis-1, DNS:redis-2, DNS:redis-3, DNS:unijourney-redis-1, DNS:unijourney-redis-2, DNS:unijourney-redis-3, DNS:localhost, IP:127.0.0.1, IP:172.29.83.11, IP:172.29.83.12, IP:172.29.83.13'; Usage = 'serverAuth' }
    'redis-sentinel'    = @{ San = 'DNS:sentinel-1, DNS:sentinel-2, DNS:sentinel-3, DNS:unijourney-sentinel-1, DNS:unijourney-sentinel-2, DNS:unijourney-sentinel-3, DNS:localhost, IP:127.0.0.1, IP:172.29.83.21, IP:172.29.83.22, IP:172.29.83.23'; Usage = 'serverAuth' }
    # Every Kafka node, single or cluster (start.ps1 -HA): the nodes check each other's names too,
    # and are each other's clients (replication, quorum): hence both uses.
    kafka               = @{ San = 'DNS:kafka, DNS:kafka-2, DNS:kafka-3, DNS:unijourney-kafka, DNS:unijourney-kafka-2, DNS:unijourney-kafka-3, DNS:localhost, IP:127.0.0.1'; Usage = 'serverAuth, clientAuth' }
    # Who connects to Kafka (mutual TLS): the subject, CN=<name>, is what docker/kafka/acls.sh grants rights to.
    'kafka-backend'     = @{ San = 'DNS:uni-journey-backend'; Usage = 'clientAuth' }
    'kafka-ui'          = @{ San = 'DNS:kafka-ui'; Usage = 'clientAuth'; Pem = $true }
    # STOMP (broker relay), management UI and metrics of RabbitMQ (HTTPS phase C5).
    rabbitmq            = @{ San = 'DNS:rabbitmq, DNS:unijourney-rabbitmq, DNS:localhost, IP:127.0.0.1'; Usage = 'serverAuth' }
    # The S3 endpoint of the off-site backup copy (Garage behind nginx, docker/backup).
    s3                  = @{ San = 'DNS:s3.unijourney.internal, DNS:s3-tls, DNS:unijourney-s3-tls, DNS:localhost, IP:127.0.0.1'; Usage = 'serverAuth' }
    vault               = @{ San = 'DNS:vault, DNS:unijourney-vault, DNS:localhost, IP:127.0.0.1'; Usage = 'serverAuth' }
    'vault-proxy'       = @{ San = 'DNS:vault-proxy, DNS:unijourney-vault-proxy, DNS:localhost, IP:127.0.0.1'; Usage = 'serverAuth' }
    # The backend's identity towards Vault Proxy (HTTPS phase C1.3). Java reads it from a PKCS#12
    # file, whose password goes to vault-client.env for start.ps1 and the app container.
    'vault-client'      = @{ San = 'DNS:uni-journey-backend'; Usage = 'clientAuth'; Pkcs12 = $true }
}
 
$TlsDir = $PSScriptRoot
$CaCrt = Join-Path $PkiDir 'ca.crt'
$CaKey = Join-Path $PkiDir 'ca.key'
 
function Invoke-OpenSsl {
    # Runs openssl and fails on a non-zero exit code (native commands do not throw by themselves).
    & openssl @args
    if ($LASTEXITCODE -ne 0) { throw "openssl $($args[0]) failed (exit code $LASTEXITCODE)." }
}
 
function Test-CertificateValid([string] $Crt, [string] $Usage) {
    # True when the certificate exists, chains to the dev CA, is meant for $Usage and is valid for at
    # least $RenewDays more days.
    if (-not (Test-Path $Crt)) { return $false }
    & openssl verify -CAfile $CaCrt $Crt *> $null
    if ($LASTEXITCODE -ne 0) { return $false }
    $names = @{ serverAuth = 'TLS Web Server Authentication'; clientAuth = 'TLS Web Client Authentication' }
    $wanted = ($Usage -split ', ' | ForEach-Object { $names[$_] }) -join ', '
    if ((& openssl x509 -in $Crt -noout -ext extendedKeyUsage | Select-Object -Last 1).Trim() -ne $wanted) { return $false }
    & openssl x509 -in $Crt -noout -checkend ($RenewDays * 86400) *> $null
    return $LASTEXITCODE -eq 0
}
 
if (-not (Get-Command openssl -ErrorAction SilentlyContinue)) {
    throw 'openssl was not found on PATH.'
}
foreach ($file in $CaCrt, $CaKey) {
    if (-not (Test-Path $file)) { throw "Missing $file. Create the dev CA first (docker/tls/README.md)." }
}
 
Copy-Item $CaCrt (Join-Path $TlsDir 'ca.crt') -Force
 
$issued = @()
$work = New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) "unijourney-tls-$([guid]::NewGuid())")
try {
    foreach ($name in $Certificates.Keys) {
        $key = Join-Path $TlsDir "$name.key"
        $crt = Join-Path $TlsDir "$name.crt"
 
        $spec = $Certificates[$name]
        $p12 = Join-Path $TlsDir "$name.p12"
        $envFile = Join-Path $TlsDir "$name.env"
        $pem = Join-Path $TlsDir "$name.pem"
        $bundleReady = (-not $spec.Pkcs12 -or ((Test-Path $p12) -and (Test-Path $envFile))) -and (-not $spec.Pem -or (Test-Path $pem))
 
        if (-not $Force -and $bundleReady -and (Test-CertificateValid $crt $spec.Usage)) {
            $notAfter = (& openssl x509 -in $crt -noout -enddate) -replace '^notAfter=', ''
            Write-Host "$name.crt is valid until ${notAfter}: nothing to do."
            continue
        }
 
        Write-Host "Issuing $name.crt ($Days days, $($spec.Usage), SAN $($spec.San))..."
        $ext = Join-Path $work "$name.ext"
        $csr = Join-Path $work "$name.csr"
        @(
            'basicConstraints       = critical, CA:FALSE'
            'keyUsage               = critical, digitalSignature'
            "extendedKeyUsage       = $($spec.Usage)"
            'subjectKeyIdentifier   = hash'
            'authorityKeyIdentifier = keyid, issuer'
            "subjectAltName         = $($spec.San)"
        ) | Set-Content -Path $ext -Encoding ascii
 
        # A fresh key at every renewal: a leaked old key is useless once its certificate expires.
        Invoke-OpenSsl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out $key
        $cn = if ($spec.Usage -match 'clientAuth') { $name } else { 'localhost' }
        Invoke-OpenSsl req -new -key $key -subj "/CN=$cn" -out $csr
        Invoke-OpenSsl x509 -req -in $csr -CA $CaCrt -CAkey $CaKey -CAcreateserial `
            -CAserial (Join-Path $PkiDir 'ca.srl') -days $Days -sha256 -extfile $ext -out $crt
        Invoke-OpenSsl verify -CAfile $CaCrt $crt
 
        if ($spec.Pem) {
            # Kafka's clients want key and certificate chain in one file
            Get-Content $key, $crt | Set-Content -Path $pem -Encoding ascii
        }

        if ($spec.Pkcs12) {
            # Java's KeyStore loads no private key from a password-less PKCS#12 file. The password
            # is random and written next to the file: like the PEM keys here, what protects the
            # key is who can read docker/tls, not the password. It goes to OpenSSL through an
            # environment variable, not the command line, which other processes can read.
            $env:UNIJOURNEY_P12_PASSWORD = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
            try {
                Invoke-OpenSsl pkcs12 -export -in $crt -inkey $key -name $name `
                    -passout env:UNIJOURNEY_P12_PASSWORD -out $p12
                "VAULT_CLIENT_KEYSTORE_PASSWORD=$env:UNIJOURNEY_P12_PASSWORD" |
                    Set-Content -Path $envFile -Encoding ascii -NoNewline
            }
            finally {
                Remove-Item Env:UNIJOURNEY_P12_PASSWORD -ErrorAction SilentlyContinue
            }
        }
        $issued += $name
    }
}
finally {
    Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue
}
 
if ($issued) {
    Write-Host "Issued: $($issued -join ', '). nginx reads certificates at start: docker restart unijourney-nginx"
}