# HTTPS: from the local stack to production

Every hop of UniJourney is TLS. This page sums up how that is set up locally and what changes in a
production deployment, then gives the checklist to run before going live.

## Where TLS is

| Hop | Port | Protocols | Certificate (local) | Verified by |
|-----|------|-----------|---------------------|-------------|
| Browser -> nginx (edge) | 443 (80 only redirects) | TLS 1.2 + 1.3 (Mozilla intermediate) | `edge` | the browser |
| nginx -> backend | 8081 | TLS 1.3 | `backend` | nginx (`proxy_ssl_verify`) |
| Prometheus -> actuator | 8082 | TLS 1.3 | `backend` | Prometheus |
| Backend -> Vault Proxy | 8100 | TLS 1.3, mutual | `vault-proxy`, client `vault-client` | both sides |
| Vault Proxy / agents -> Vault | 8200 | TLS 1.3 | `vault` | the clients |
| Backend -> Postgres | 5432 | TLS 1.3, `verify-full` | `postgres` | JDBC driver |
| Backend -> Redis / Sentinel | 6379 / 26379 | TLS 1.3 | `redis`, `redis-sentinel` | Lettuce |
| Backend -> Kafka, broker <-> broker | 9092, 29092+, 9093 | TLS 1.3, mutual | `kafka`, client `kafka-backend` (Kafka UI: `kafka-ui`) | both sides |
| Backend -> RabbitMQ (STOMP relay) | 61614 | TLS 1.3 | `rabbitmq` | Reactor Netty |
| nginx -> RabbitMQ UI, Prometheus -> metrics | 15671, 15691 | TLS 1.3 | `rabbitmq` | nginx, Prometheus |

Locally every certificate comes from the development CA in `$HOME\.unijourney\pki`, issued and
renewed by `docker/tls/new-dev-certs.ps1` (180 days, renewed under 30 days left; `docker/tls/README.md`).
Each client checks the chain *and* the name: a certificate our CA issued to another service is
refused (tested for Redis, Kafka and RabbitMQ by their integration tests).

## Production

### Edge certificate (public)

The browser must trust the edge certificate without any local setup, so it comes from a public CA
through ACME (RFC 8555), e.g. Let's Encrypt with certbot or acme.sh:

- validation `http-01` (nginx already serves port 80, which only redirects: add
  `location /.well-known/acme-challenge/ { root /var/www/acme; }` before the redirect), or
  `dns-01` when port 80 is not reachable from the Internet;
- the certificate and key go where `docker/nginx/tls.conf` reads them (`edge.crt`, `edge.key`, mounted
  read-only), and the renewal hook runs `docker exec unijourney-nginx nginx -s reload`: nginx re-reads
  them without dropping connections;
- renewal must be automatic: since 15 March 2026 public certificates last at most 200 days, and the
  limit keeps shrinking (100 days in 2027, 47 in 2029; CA/Browser Forum ballot SC-081). A manual
  renewal is a guaranteed outage.

Publish a CAA record (RFC 8659) so that only the chosen CA may issue for the domain:

```
example.org.  IN  CAA  0 issue "letsencrypt.org"
example.org.  IN  CAA  0 iodef "mailto:security@example.org"
```

### HSTS

nginx sends `Strict-Transport-Security` with the policy in `NGINX_HSTS`
(`docker/nginx/templates/hsts.conf.template`); Spring's own header is off, so there is one owner.

| Deployment | `NGINX_HSTS` |
|------------|--------------|
| local (default) | `max-age=300`: HSTS binds the whole host name, and `localhost` also serves the dev server, Vault, Grafana |
| production | `max-age=63072000; includeSubDomains` (2 years) |
| production, after preload | `max-age=63072000; includeSubDomains; preload` |

`preload` puts the domain into the browsers' built-in list (hstspreload.org): the very first visit
is already HTTPS, closing the window that plain HSTS leaves open (RFC 6797 §14.6). It is hard to undo
(removal takes months to reach the browsers), so submit only a public domain whose subdomains all
serve HTTPS, after a few weeks with the 2-year policy and no complaints.

### Internal certificates

The development CA must not reach production: its key sits on a developer machine. In production the
internal hops get certificates from a private CA that lives on the server, with short validity and
automatic renewal: Vault's PKI secrets engine is the planned step (it already holds the other
secrets), issuing to each service through Vault Agent templates like the ones that render the
passwords today. The services already reload or are restarted per the runbooks; the backend reloads
its own certificate by itself (`reload-on-update`).

### Backend

`SPRING_PROFILES_ACTIVE=prod,tls,redis-sentinel`: profile `prod` (`application-prod.properties`) turns
off the API docs, error details and the demo data; `tls` turns on HTTPS and every TLS client. The
session and CSRF cookies are always `Secure`.

## Watching expiry

blackbox_exporter (`docker/observability/blackbox.yml`, Prometheus job `tls-certificates`) opens a
TLS connection to every endpoint of the table, checks it against the CA and the name, and exports
`probe_ssl_earliest_cert_expiry`. Grafana alert `uj-tls-expiry` fires 21 days before the earliest
expiry of any endpoint (runbook: `docs/runbooks/alerts.md#tls-expiry`). Not probed: Postgres, which
starts TLS inside its own protocol (`SSLRequest`), and Vault Proxy, which asks for a client
certificate; both certificates come from the same script run as the others.

Days left for every endpoint, in Prometheus:

```
min by (instance) ((probe_ssl_earliest_cert_expiry{job="tls-certificates"} - time()) / 86400)
```

## Checklist before going live

1. **Protocols and ciphers of the edge**: testssl.sh, overall grade A or A+, no SSLv2/SSLv3/TLS 1.0/1.1
   (RFC 8996), no vulnerability reported.

   ```powershell
   # runs in nginx's network namespace: "localhost" is nginx itself, the name in its certificate
   docker run --rm --network container:unijourney-nginx -v "$HOME\.unijourney\pki\ca.crt:/ca.crt:ro" `
     drwetter/testssl.sh:3.2 --quiet --add-ca /ca.crt --ip=127.0.0.1 https://localhost
   ```

   On a public domain: `https://www.ssllabs.com/ssltest/` too. Against the local stack with
   `NGINX_HSTS` set to the production policy the grade is A+ (testssl 3.2, December 2026); the
   only "NOT ok" is the missing CRL/OCSP address of the development CA, which a public CA provides.
2. **One HSTS header** with the production policy: `curl.exe -sI https://<host>/` and
   `curl.exe -sI https://<host>/api/v1/csrf` each show exactly one `Strict-Transport-Security`.
3. **Port 80 only redirects**: `curl.exe -sI http://<host>/login` answers `301` to `https://`.
4. **No mixed content**: the browser console on every page shows no "Mixed Content" warning; the CSP
   carries `upgrade-insecure-requests`.
5. **No key in the repository or in an image**: `git ls-files docker/tls` lists only `README.md` and
   `new-dev-certs.ps1`; `docker history --no-trunc` of the backend image shows no `.key`/`.p12`.
6. **Internal hops verified**: every client is configured to check the name (`verify-full`, SSL
   bundles, `proxy_ssl_verify`); the integration tests prove the refusal of a foreign CA and of a
   wrong name.
7. **Rotation rehearsed**: renew a certificate (`new-dev-certs.ps1 -Force`, or the ACME client's
   `--force-renewal`), reload or recreate the service, check the new serial with
   `openssl s_client -connect <host>:<port> -brief`, and that `uj-tls-expiry` sees the new date.
8. **Expiry alert wired**: Grafana > Alerting has a contact point, and `uj-tls-expiry` is evaluating
   (state Normal, not "No data" on every endpoint).
9. **Passkeys on the public domain**: `PASSKEY_RELYING_PARTY_ID` is the site's host before the first
   administrator enrolls (`docs/runbooks/second-factor.md`); one created on `localhost` does not work there.
