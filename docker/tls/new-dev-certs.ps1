#Requires -Version 7
<#
.SYNOPSIS
    Issues or renews the development TLS certificates in docker/tls, signed by the local dev CA.

.DESCRIPTION
    Idempotent: a certificate is (re)issued only when it is missing, expires within -RenewDays
    days, no longer chains to the dev CA, or -Force is given. Otherwise nothing changes.

    The dev CA lives outside the repository (default $HOME\.unijourney\pki, created once by hand:
    see README.md). Its private key never leaves that folder: OpenSSL reads it only to sign and
    asks for its passphrase. Only the public ca.crt is copied here, for containers that must
    trust the CA.

.EXAMPLE
    .\docker\tls\new-dev-certs.ps1            # issue what is missing or about to expire
    .\docker\tls\new-dev-certs.ps1 -Force     # reissue everything
#>
[CmdletBinding()]
param(
    [string] $PkiDir = (Join-Path $HOME '.unijourney' 'pki'),
    [ValidateRange(1, 397)] [int] $Days = 180,
    [ValidateRange(1, 180)] [int] $RenewDays = 30,
    [switch] $Force
)

$ErrorActionPreference = 'Stop'

# Leaf certificates: name -> subjectAltName entries. Phase B adds 'backend' here.
$Certificates = [ordered]@{
    edge    = 'DNS:localhost, IP:127.0.0.1, IP:::1'
    backend = 'DNS:localhost, DNS:host.docker.internal, DNS:backend, DNS:unijourney-backend, IP:127.0.0.1'
    vault   = 'DNS:vault, DNS:unijourney-vault, DNS:localhost, IP:127.0.0.1'
}

$TlsDir = $PSScriptRoot
$CaCrt = Join-Path $PkiDir 'ca.crt'
$CaKey = Join-Path $PkiDir 'ca.key'

function Invoke-OpenSsl {
    # Runs openssl and fails on a non-zero exit code (native commands do not throw by themselves).
    & openssl @args
    if ($LASTEXITCODE -ne 0) { throw "openssl $($args[0]) failed (exit code $LASTEXITCODE)." }
}

function Test-CertificateValid([string] $Crt) {
    # True when the certificate exists, chains to the dev CA and is valid for at least $RenewDays more days.
    if (-not (Test-Path $Crt)) { return $false }
    & openssl verify -CAfile $CaCrt $Crt *> $null
    if ($LASTEXITCODE -ne 0) { return $false }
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

        if (-not $Force -and (Test-CertificateValid $crt)) {
            $notAfter = (& openssl x509 -in $crt -noout -enddate) -replace '^notAfter=', ''
            Write-Host "$name.crt is valid until ${notAfter}: nothing to do."
            continue
        }

        Write-Host "Issuing $name.crt ($Days days, SAN $($Certificates[$name]))..."
        $ext = Join-Path $work "$name.ext"
        $csr = Join-Path $work "$name.csr"
        @(
            'basicConstraints       = critical, CA:FALSE'
            'keyUsage               = critical, digitalSignature'
            'extendedKeyUsage       = serverAuth'
            'subjectKeyIdentifier   = hash'
            'authorityKeyIdentifier = keyid, issuer'
            "subjectAltName         = $($Certificates[$name])"
        ) | Set-Content -Path $ext -Encoding ascii

        # A fresh key at every renewal: a leaked old key is useless once its certificate expires.
        Invoke-OpenSsl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out $key
        Invoke-OpenSsl req -new -key $key -subj '/CN=localhost' -out $csr
        Invoke-OpenSsl x509 -req -in $csr -CA $CaCrt -CAkey $CaKey -CAcreateserial `
            -CAserial (Join-Path $PkiDir 'ca.srl') -days $Days -sha256 -extfile $ext -out $crt
        Invoke-OpenSsl verify -CAfile $CaCrt $crt
        $issued += $name
    }
}
finally {
    Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue
}

if ($issued) {
    Write-Host "Issued: $($issued -join ', '). nginx reads certificates at start: docker restart unijourney-nginx"
}