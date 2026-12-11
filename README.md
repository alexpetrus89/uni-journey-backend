# UniJourney backend

Spring Boot 4.2 / Java 25 backend of UniJourney, a university management application: students,
professors, degree courses, study plans, exam sessions, bookings, results and notifications.
The frontend (Angular) lives in `uni-journey-frontend`.

- **Architecture:** modular monolith, hexagonal modules with CQRS (command/query bus), Spring
  Modulith boundaries checked by tests, HATEOAS (HAL) APIs. Details for contributors in
  [`CLAUDE.md`](CLAUDE.md).
- **Data:** PostgreSQL with Flyway (the only source of truth for the schema), Redis (primary,
  two replicas, Sentinel failover, ACL users) for HTTP sessions, sign-in rate limits and cache.
- **Events:** transactional outbox, then Kafka, then an idempotent inbox, then e-mail and
  WebSocket notifications. WebSocket goes through RabbitMQ (STOMP relay), so it works with more
  than one instance.
- **Security:** session auth with Google/GitHub sign-in, data-driven role authorization
  ([`paths-by-role-mappings.json`](src/main/resources/path/paths-by-role-mappings.json), deny by
  default), audit trail, secrets and dynamic DB credentials from HashiCorp Vault.
- **Operations:** Prometheus metrics, Loki logs (via Alloy), Tempo traces, Grafana dashboards and
  alerts, nightly Postgres backups.

## Requirements

- JDK 25 (the Maven wrapper downloads Maven)
- Docker Desktop
- PowerShell (the local scripts are `.ps1`)

## First start on a new machine

The secrets never live in files: Vault holds them. Do these steps once:

1. Start and initialise Vault, then store the unseal keys and root token in a password manager:
   ```powershell
   docker compose -f docker/compose.yaml up -d vault
   docker exec -it unijourney-vault vault operator init
   docker exec -it unijourney-vault vault operator unseal   # 3 times, 3 different keys
   ```
2. Provision the application secrets and AppRoles. Each script asks for the Vault token without
   echoing it:
   - by hand: `secret/uni-journey/backend` (mail, OAuth2... with `vault kv put`) and the
     `vault_proxy_approle` volume (role-id / secret-id of the `uni-journey-backend` AppRole) for
     the Vault Proxy;
   - `.\docker\vault\setup-postgres-bootstrap.ps1`: the Postgres superuser, readable only by the
     Postgres bootstrap agent;
   - `.\docker\vault\setup-database-engine.ps1`: dynamic Postgres users for the backend;
   - `.\docker\vault\setup-redis.ps1`: Redis users (ACL) and Sentinel passwords;
   - `.\docker\vault\setup-rabbitmq.ps1`: the RabbitMQ user.

## Everyday

```powershell
.\start.ps1                     # whole stack + Spring Boot (-SkipObservability, -InfraOnly)
.\mvnw.cmd clean verify         # build + all tests (Docker needed for the Testcontainers ones)
```

After every restart of the Vault container, unseal it again (`start.ps1` tells you).

| What | Where |
|---|---|
| Application (through nginx) | http://localhost |
| API | http://localhost/api/v1/... (Swagger UI only with the `dev` profile: http://localhost:8081/swagger-ui.html) |
| Monitoring: Grafana, Prometheus, Alloy, RabbitMQ console | Signed in as admin: *System → Monitoring* / *Message broker* in the app |
| Kafka UI | http://localhost:9090 |
| Vault UI | http://localhost/vault/ (super admin only, then the Vault login) |

## Documentation

- [Releasing](docs/RELEASING.md): tag `vX.Y.Z`, then the pipeline builds, scans and publishes the image
- [Alerts runbook](docs/runbooks/alerts.md): what each Grafana alert means and what to check
- [Backup and restore](docs/runbooks/backup-and-restore.md)
- [Running more than one instance](docs/runbooks/multiple-instances.md)
- [Redis: ACL and Sentinel](docs/runbooks/redis-sentinel.md)
