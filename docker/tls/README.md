# Development TLS material

This folder holds the development TLS material of the local stack, issued by `new-dev-certs.ps1`.
Everything here except this README and `new-dev-certs.ps1` is ignored by git: private keys never go
into the repository. Each container mounts only the files it needs.

| File                    | What it is                                                                 | Used by |
|-------------------------|----------------------------------------------------------------------------|---------|
| `ca.crt`                | public certificate of the dev CA (never its key)                           | every TLS client |
| `edge.crt`, `.key`      | server, `localhost`, `127.0.0.1`, `::1`                                    | nginx (`https://localhost`) |
| `backend.crt`, `.key`   | server, `localhost`, `backend`, `unijourney-backend`, `host.docker.internal`, `127.0.0.1` | Spring Boot (profile `tls`) |
| `vault.crt`, `.key`     | server, `vault`, `unijourney-vault`, `localhost`, `127.0.0.1`              | Vault |
| `vault-proxy.crt`, `.key` | server, `vault-proxy`, `unijourney-vault-proxy`, `localhost`, `127.0.0.1` | Vault Proxy (listener 8100) |
| `vault-client.crt`, `.key`, `.p12` | client (`clientAuth`), the backend's identity towards Vault Proxy (mutual TLS) | Spring Cloud Vault |
| `vault-client.env`      | `VAULT_CLIENT_KEYSTORE_PASSWORD`, random password of `vault-client.p12`     | `start.ps1`, the `app` container |
| `postgres.crt`, `.key`  | server, `postgres`, `unijourney-postgres`, `localhost`, `127.0.0.1`        | Postgres (copied with mode 0600 by `docker/postgres/tls-entrypoint.sh`) |
| `redis.crt`, `.key`     | server, `redis-1..3`, `unijourney-redis-1..3`, `localhost`, `127.0.0.1`, `172.29.83.11..13` | the three Redis nodes (one identity: Sentinel may promote any) |
| `redis-sentinel.crt`, `.key` | server, `sentinel-1..3`, `unijourney-sentinel-1..3`, `localhost`, `127.0.0.1`, `172.29.83.21..23` | the three Sentinels |
| `kafka.crt`, `.key`     | server and client (the nodes talk to each other), `kafka`, `kafka-2`, `kafka-3`, `unijourney-kafka(-2,-3)`, `localhost`, `127.0.0.1` | every Kafka node (key store built on a tmpfs by `docker/kafka/tls-entrypoint.sh`) |
| `kafka-backend.crt`, `.key` | client, the backend's identity towards Kafka (mutual TLS)               | Spring Boot (profile `tls`) |
| `kafka-ui.crt`, `.key`, `.pem` | client, Kafka UI's identity towards Kafka; `.pem` holds key and certificate together | Kafka UI |
| `rabbitmq.crt`, `.key`  | server, `rabbitmq`, `unijourney-rabbitmq`, `localhost`, `127.0.0.1`        | RabbitMQ: STOMP 61614, management 15671, metrics 15691 (key copied with mode 0600 by `docker/rabbitmq/tls-entrypoint.sh`) |
| `s3.crt`, `.key`        | server, `s3.unijourney.internal`, `s3-tls`, `unijourney-s3-tls`, `localhost`, `127.0.0.1` | `s3-tls` (nginx in front of Garage, port 3443): pgBackRest repo2 and rclone, off-site backup copy |

Server certificates carry the extended key usage `serverAuth`, the client ones `clientAuth`: a
server certificate is not accepted where a client one is required. Only `kafka` has both. The private keys are not
encrypted (the services read them at start): what protects them is who can read this folder. The
same goes for the password of `vault-client.p12`, needed only because Java loads no private key
from a password-less PKCS#12 file.

## How it fits together

A private development CA, created once per machine, signs short-lived leaf certificates. The
operating system and Node trust the CA, so every certificate it signs is trusted too, and renewing
a leaf needs no change to any trust store.

The CA lives **outside** the repository, in `$HOME\.unijourney\pki` (`ca.key` encrypted with a
passphrase, readable only by your user). It can sign leaf certificates only (`pathlen:0`).

Another folder (still outside any repository, never a synchronised one such as OneDrive) works
too: set the user variable `UNIJOURNEY_PKI` to it, and `new-dev-certs.ps1` uses it instead of the
default. Moving an existing CA: move the folder, then point `UNIJOURNEY_PKI` and
`NODE_EXTRA_CA_CERTS` to the new place (the copy in the Windows trust store does not move).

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
