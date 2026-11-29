


# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

UniJourney backend: Spring Boot 3.5 / Java 25 application for managing a university's students,
professors, courses, degree courses, study plans, examinations and examination appeals.

## Commands

Use the Maven wrapper, not a system `mvn`, on Windows: `.\mvnw.cmd` (bash: `./mvnw`).

- Build + run all tests: `.\mvnw.cmd clean verify`
- Build without tests: `.\mvnw.cmd clean verify -DskipTests`
- Run the full test suite: `.\mvnw.cmd test`
- Run a single test class: `.\mvnw.cmd test -Dtest=ClassName`
- Run a single test method: `.\mvnw.cmd test -Dtest=ClassName#methodName`
- Run the app with Maven only (requires Postgres/Redis/Kafka/Vault already reachable,
  and the datasource/mail/OAuth2/etc. env vars from `application.properties` set):
  `.\mvnw.cmd spring-boot:run`
- Run the app with the full local stack (brings up Vault, Postgres, Redis, Kafka(+UI), Nginx
  and the observability stack via the compose files under `docker/`, waits for health, then
  launches Spring Boot): `.\start.ps1`
- Native image build (GraalVM, `native` Maven profile): `.\mvnw.cmd -Pnative native:compile`

There is effectively no test suite yet beyond the default Spring context test
(`src/test/java/com/alex/unijourneybackend/UniJourneyBackendApplicationTests.java`). ArchUnit
(`com.tngtech.archunit:archunit-junit5`) is a test dependency but no architecture rules are
implemented yet — if you add one, it belongs under `src/test/java/.../architecture` enforcing the
layering rules below.

## Architecture

### Hexagonal modules + CQRS

Each business capability lives under `src/main/java/com/alex/unijourneybackend/modules/<name>/`
(e.g. `student`, `professor`, `course`, `degree_course`, `examination`, `examination_appeal`,
`examination_outcome`, `study_plan`, `notification`, `user`, `admin`, `password`). Every module
follows the same four-layer split:

- `domain/` — entities, value objects, domain services, domain exceptions. No Spring, no JPA,
  no web annotations. Pure Java.
- `application/` — use cases as CQRS commands/queries + handlers (`command/<usecase>/XxxCommand`
  + `XxxHandler`, `query/<usecase>/XxxQuery` + `XxxHandler`), output ports (`application/port/out`),
  mappers/assemblers/factories.
- `infrastructure/` — JPA entities/repositories, persistence adapters implementing the
  application output ports, and any other adapter (generators, external services).
- `web/` — `@RestController`s, request/response DTOs. Controllers depend **only** on
  `CommandBus`/`QueryBus` (plus mappers/DTOs) — they never call application services or
  repositories directly.

Commands/queries and their bus contracts live in
`common/application/bus/{command,query}/` (`Command<R>`, `CommandHandler<C,R>`, `CommandBus`,
and the query equivalents). `CustomCommandBus`/`CustomQueryBus` resolve the handler for a given
command/query type at startup via reflection (`ResolvableType`) over all
`CommandHandler`/`QueryHandler` beans — there is one handler bean per use case, auto-discovered;
you don't register handlers manually anywhere.

When adding a use case: create the `Command`/`Query` record and its `Handler` in
`application/{command,query}/<usecase>/`, wire it through the module's output port(s), and call
it from the controller via `commandBus.dispatch(...)` / `queryBus.dispatch(...)`. Don't add
business logic to controllers or JPA entities.

### Domain events / notifications

Aggregates implement `HasDomainEvents` (`common/events/domain/model`) to record domain events.
Delivery is outbox/inbox + Kafka, not direct in-process publishing:

1. `common/application/events/PendingDomainEventsPublisher` collects pending events after a
   transaction.
2. `infrastructure/events/outbox/` persists them (`OutboxMessage`, `OutboxMessageRepository`,
   `OutboxStateService`) and relays them (`OutboxRelay`, `OutboxDomainEventPublisher`).
3. `infrastructure/events/kafka/` sends/consumes them on Kafka topics (`KafkaOutboxMessageSender`,
   `KafkaDomainEventListener`, `KafkaTopics`).
4. `infrastructure/events/inbox/JdbcDomainEventInbox` provides idempotent consumption, and
   `infrastructure/events/dispatch/DomainEventDispatcher` fans events out to handlers.
5. The `modules/notification` module + `infrastructure/notification/{email,websocket}` turn
   events into actual email/WebSocket notifications to users.

### Security / authorization

Session-based auth with optional Google OAuth2 login (`auth/` package: `application/`,
`infrastructure/security/`, `web/`). Role-based URL authorization is data-driven, not annotated
per-controller: `src/main/resources/path/paths-by-role-mappings.json` lists `publicUrls`,
`adminUrls`, `studentUrls`, `professorUrls` (Ant-style patterns), loaded by
`common/infrastructure/config/mapping/PathsByRoleMappings` and wired into
`auth/infrastructure/security/config/UniJourneyWebSecurityConfig`. When adding an endpoint, add
its path pattern to the right array in that JSON file rather than using method-level security
annotations. `paths-by-module-mappings.json` groups the same paths by module (used elsewhere,
e.g. for module-aware tooling/logging).

### Persistence & config

- Migrations: Flyway scripts in `src/main/resources/db/migration/` (`V1__...` onward). Note
  `spring.jpa.hibernate.ddl-auto=update` is also currently enabled in `application.properties`
  (transitional state — the schema is also bootstrapped via Hibernate, not purely Flyway yet).
- `src/main/resources/db/schema/schema.sql` is the baseline schema used by
  `spring.sql.init.*`.
- Secrets (DB, mail, OAuth2, Redis, etc.) are sourced from HashiCorp Vault
  (`spring-cloud-starter-vault-config`) via a Vault proxy in local dev, not from `.env` —
  see `start.ps1` and `docker/vault/`.
- Local infra (Postgres, Redis, Kafka+Kafka UI, Nginx, Vault+proxy, Loki/Promtail/Prometheus/
  Grafana/cAdvisor) is defined as separate compose files under `docker/<service>/docker-compose.yml`,
  each started independently by `start.ps1`.

## Conventions

- Respond to the user in Italian; keep code, identifiers, comments and commit messages in English.
- Keep the domain layer (`domain/` in every module, plus `common/domain`) free of Spring/JPA/web
  dependencies.
- Controllers call only `CommandBus`/`QueryBus`.
- Working plan for the current `fix/piano` branch, when present: `docs/piano-fix.md`.
