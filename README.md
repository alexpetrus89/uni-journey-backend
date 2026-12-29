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
   - `.\docker\vault\setup-rabbitmq.ps1`: the RabbitMQ user;
   - `.\docker\vault\setup-vault-operations.ps1`: Vault's audit log and the AppRole of the nightly
     Raft snapshots (`./backups/vault`).

Vault keeps its data with Integrated Storage (Raft, volume `vault_raft_data`). An installation from
before December 2026 still has it in the old `file` storage (`vault_vault_data`): `start.ps1` notices
and asks you to run `.\docker\vault\migrate-to-raft.ps1` once (same unseal keys afterwards).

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
| Monitoring: Grafana, Prometheus, Alloy, Kafka UI, RabbitMQ console | Signed in as admin: *System → Monitoring* / *Message broker* in the app |
| Kafka UI | http://localhost/observability/kafka/ (admins only) |
| Mailpit (every e-mail sent in dev) | http://localhost:8025 (optional login: `MAILPIT_UI_AUTH=user:password` in `.env`) |
| Vault UI | http://localhost/vault/ (super admin only, then the Vault login) |

## Documentation

- [Architecture](docs/architecture.md): who uses UniJourney, what it is made of, what it talks to
- [Releasing](docs/RELEASING.md): tag `vX.Y.Z`, then the pipeline builds, scans and publishes the image
- [Alerts runbook](docs/runbooks/alerts.md): what each Grafana alert means and what to check
- [A security check reports something](docs/runbooks/security-finding.md): leaked secret, defect, vulnerability, bad image
- [Backup and restore](docs/runbooks/backup-and-restore.md) (Postgres and Vault)
- [The local Kubernetes cluster](docs/runbooks/kubernetes.md)
- [Running more than one instance](docs/runbooks/multiple-instances.md)
- [Second factor of the administrators](docs/runbooks/second-factor.md): setup, lost phone, lost key
- [Redis: ACL and Sentinel](docs/runbooks/redis-sentinel.md)
