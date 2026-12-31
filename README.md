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
- **Security:** session auth with Google/GitHub sign-in, a second factor for administrators,
  TLS inside the stack too, data-driven role authorization
  ([`paths-by-role-mappings.json`](src/main/resources/path/paths-by-role-mappings.json), deny by
  default), audit trail, secrets and dynamic DB credentials from HashiCorp Vault.
- **One installation, one university:** name, logo, colour, contacts, notices and language of the e-mails are data, changed by an
  administrator (*System → University profile*), and reach pages, e-mails and PDF documents.
- **Operations:** Prometheus metrics, Loki logs (via Alloy), Tempo traces, Grafana dashboards and
  alerts, Postgres backups restorable to any point in time (pgBackRest), load tests, a local Kubernetes cluster
  updated from Git.

## Requirements

- JDK 25 (the Maven wrapper downloads Maven)
- Docker Desktop
- PowerShell (the local scripts are `.ps1`)

## First start on a new machine

The secrets never live in files: Vault holds them. Do these steps once:

1. Issue the development certificates, which Vault, the databases and the brokers need to start:
   `.\docker\tls\new-dev-certs.ps1` ([how it works](docker/tls/README.md)).
2. Start and initialise Vault, then store the unseal keys and root token in a password manager:
   ```powershell
   docker compose -f docker/compose.yaml up -d vault
   docker exec -it unijourney-vault vault operator init
   docker exec -it unijourney-vault vault operator unseal   # 3 times, 3 different keys
   ```
3. Provision the application secrets and AppRoles. Each script asks for the Vault token without
   echoing it:
   - by hand: `secret/uni-journey/backend` (mail, OAuth2... with `vault kv put`) and the
     `vault_proxy_approle` volume (role-id / secret-id of the `uni-journey-backend` AppRole) for
     the Vault Proxy;
   - `.\docker\vault\setup-postgres-bootstrap.ps1`: the Postgres superuser, readable only by the
     Postgres bootstrap agent;
   - `.\docker\vault\setup-database-engine.ps1`: dynamic Postgres users for the backend;
   - `.\docker\vault\setup-redis.ps1`: Redis users (ACL) and Sentinel passwords;
   - `.\docker\vault\setup-rabbitmq.ps1`: the RabbitMQ user;
   - `.\docker\vault\setup-mfa.ps1`: the key that encrypts the administrators' second factors;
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
| Application (through nginx) | https://localhost |
| API | https://localhost/api/v1/... (Swagger UI only with the `dev` profile: https://localhost:8081/swagger-ui.html) |
| Monitoring: Grafana, Prometheus, Alloy, Kafka UI, RabbitMQ console | Signed in as admin: *System → Monitoring* / *Message broker* in the app |
| Kafka UI | https://localhost/observability/kafka/ (admins only) |
| Mailpit (every e-mail sent in dev) | http://localhost:8025 (optional login: `MAILPIT_UI_AUTH=user:password` in `.env`) |
| Vault UI | https://localhost/vault/ (super admin only, then the Vault login) |

## Documentation

**Understand it**
- [Architecture](docs/architecture.md): who uses UniJourney, what it is made of, its data, the life of an exam, the journey of an event, the cluster
- [Threat model](docs/security/threat-model.md) and [written security decisions](docs/security/decisions.md)
- [Why the database repeats some rules](docs/decisions/db-integrity-constraints.md)

**Run it**
- [HTTPS, from the local stack to production](docs/https.md)
- [The local Kubernetes cluster](docs/runbooks/kubernetes.md)
- [Running more than one instance](docs/runbooks/multiple-instances.md)
- [Redis: ACL and Sentinel](docs/runbooks/redis-sentinel.md) and [Kafka: one node or three](docs/runbooks/kafka-ha.md)
- [Sign-in: limits, pauses and sessions](docs/runbooks/sign-in.md)
- [Second factor of the administrators](docs/runbooks/second-factor.md): setup, lost phone, lost key

**When something goes wrong**
- [Alerts](docs/runbooks/alerts.md): what each Grafana alert means and what to check
- [Error budget](docs/runbooks/error-budget.md): the service level objectives and what to do when they are missed
- [Backup and restore](docs/runbooks/backup-and-restore.md), [disaster recovery](docs/runbooks/disaster-recovery.md), [restore drills](docs/runbooks/restore-drills.md)
- [A security check reports something](docs/runbooks/security-finding.md): leaked secret, defect, vulnerability, bad image

**Change it**
- [Releasing](docs/RELEASING.md): tag `vX.Y.Z`, then the pipeline builds, scans and publishes the image
- [Releasing while people work](docs/runbooks/release.md): how a version changes unnoticed, and what a migration must respect
- [PostgreSQL major upgrade](docs/runbooks/postgres-major-upgrade.md) and [Vault upgrade](docs/runbooks/vault-upgrade.md)
