# Development TLS material

This folder holds the TLS certificates nginx serves on `https://localhost`. Everything here except
this README and `new-dev-certs.ps1` is ignored by git: private keys never go into the repository.

| File        | What it is                                                         |
|-------------|--------------------------------------------------------------------|
| `edge.key`  | private key of the edge certificate (EC P-256, unencrypted: nginx reads it at start) |
| `edge.crt`  | edge certificate for `localhost`, `127.0.0.1`, `::1`, signed by the dev CA |
| `ca.crt`    | public certificate of the dev CA (never its key)                   |

## How it fits together

A private development CA, created once per machine, signs short-lived leaf certificates. The
operating system and Node trust the CA, so every certificate it signs is trusted too, and renewing
a leaf needs no change to any trust store.

The CA lives **outside** the repository, in `$HOME\.unijourney\pki` (`ca.key` encrypted with a
passphrase, readable only by your user). It can sign leaf certificates only (`pathlen:0`).

## First setup on a new machine (once)

Requirements: PowerShell 7, OpenSSL 3.x or later on `PATH`.

1. Create the dev CA (asks for a passphrase: keep it in your password manager):

   ```powershell
   $pki = "$HOME\.unijourney\pki"
   New-Item -ItemType Directory -Force $pki | Out-Null
   Set-Location $pki
   openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -aes-256-cbc -out ca.key
   openssl req -x509 -new -key ca.key -sha256 -days 3650 -out ca.crt `
     -subj "/O=UniJourney (dev)/CN=UniJourney Dev Root CA" `
     -addext "basicConstraints=critical,CA:TRUE,pathlen:0" `
     -addext "keyUsage=critical,keyCertSign,cRLSign" `
     -addext "subjectKeyIdentifier=hash"
   icacls ca.key /inheritance:r /grant:r "${env:USERNAME}:R"
   ```

2. Trust it for your Windows user (browsers, `curl.exe`) and for Node (`ng serve` proxy, Playwright):

   ```powershell
   Import-Certificate -FilePath "$HOME\.unijourney\pki\ca.crt" -CertStoreLocation Cert:\CurrentUser\Root
   [Environment]::SetEnvironmentVariable('NODE_EXTRA_CA_CERTS', "$HOME\.unijourney\pki\ca.crt", 'User')
   ```

   Open a new terminal afterwards so it sees the variable.

3. Issue the certificates, from the repository root:

   ```powershell
   .\docker\tls\new-dev-certs.ps1
   ```

## Renewal

Run `.\docker\tls\new-dev-certs.ps1` again any time: it reissues a certificate only when it is
missing, expires within 30 days or is not signed by the dev CA (`-Force` reissues anyway), with a
new key each time. Then `docker restart unijourney-nginx`.

## Checks

```powershell
openssl verify -CAfile docker\tls\ca.crt docker\tls\edge.crt                # edge.crt: OK
openssl x509 -in docker\tls\edge.crt -noout -enddate -ext subjectAltName
curl.exe --ssl-no-revoke -I https://localhost/                                 # HTTP/1.1 200
```

`--ssl-no-revoke`: Windows' curl (Schannel) checks revocation by default, and the dev CA
publishes no revocation list.
