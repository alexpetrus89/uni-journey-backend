


# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

UniJourney backend: Spring Boot 4.2 / Java 25 application for managing a university's students,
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
- Run the app with the full local stack (brings up Vault, Postgres, Redis, Kafka(+UI), RabbitMQ, Nginx
  and the observability stack from `docker/compose.yaml`, waits for health, then
  launches Spring Boot): `.\start.ps1` (`-SkipObservability`, `-InfraOnly` to skip Spring Boot,
  `-Fast` to skip `mvn clean` when `target/` is Maven's own: an IDE compiling into it without the
  MapStruct processor leaves no `*MapperImpl`,
  `-HA` for the high-availability topology: Kafka as a 3-node cluster)
- Security checks (Docker only): `.\maintenance\security\security-check.ps1` (gitleaks on the Git history, Semgrep
  on the code; `-Only secrets|code|images`, `-InstallHook` for the pre-commit hook). `images` = Trivy on the stack's
  images, weekly in CI (`image-scan.yml`); accepted risks expire (`accepted-image-risks.yaml`). CI runs the same script. What each
  tool finds and misses, and how to treat a finding: `maintenance/security/README.md`, runbook `docs/runbooks/security-finding.md`. Dynamic scan:
  `.\maintenance\security\dynamic-scan.ps1` (OWASP ZAP on a throwaway stack, needs the frontend repo next to this
  one; fails on alerts from Low up, on any 5xx, and when a GET of a student/professor has no example value). GitHub Actions are
  referenced by commit SHA only (checked by zizmor)
- Load tests (Docker only): `.\maintenance\load\load-test.ps1 [-Scenario smoke|expected|opening|capacity|overload|endurance|classroom]`: k6 on a throwaway stack that
  extends the ZAP one, with 5,000 students (`students.sql`); fails on a missed objective or when the bookings saved are not the
  ones confirmed. Scenarios and how to read the result: `maintenance/load/README.md`; CI `load-test.yml`. A schema change to the
  tables of students, appeals or exams may need `students.sql` updated. The thresholds repeat `docker/observability/rules/slo.yml`
- Published images: `release.yml` signs their provenance keyless (GitHub attestation, Sigstore; only the `sign` job has
  `id-token`); `.\maintenance\release\verify-image.ps1 -Version 1.5.0 [-Image frontend] [-Start]` refuses an image that is unsigned,
  modified or signed for another tag, and starts by digest (`BACKEND_IMAGE`). Renaming `release.yml` or a repository changes
  the signer's identity: update the script. Theory: `docs/RELEASING.md`
- Containers only: `docker compose -f docker/compose.yaml [--profile observability] [--profile app] up -d --wait`
  (`app` = backend built from the root `Dockerfile`)
- Local Kubernetes cluster (k3s in Docker through k3d, instead of the Compose stack, never together):
  `.\deploy\cluster\cluster.ps1 up|status|stop|delete`; k3s version and digest in `deploy/cluster/k3d.yaml`, checked in
  CI by `deploy/cluster/check.sh`. Runbook: `docs/runbooks/kubernetes.md`
- Helm charts: `deploy/platform` (Vault, one per cluster), `deploy/data` (PostgreSQL, Redis, Kafka, RabbitMQ, certificates, Reloader),
  `deploy/chart` (backend + our nginx, image from `docker/nginx/Dockerfile`, + Gateway) and `deploy/chart` in the frontend repo; one
  release of each per namespace = environment, fixed names. `deploy/chart/check.sh` (CI `chart.yml`, both repos) installs them all,
  signs in, renews every certificate, restarts the cluster. Pods meet the `restricted` Pod Security Standard with a read-only disk:
  something new to write on disk needs a volume in the chart. `deploy/data/files` holds copies of files of `docker/`: CI compares them
- Observability in the cluster: `deploy/observability`, one for all the environments, namespace of the same name. Files in `docker/observability` are the
  source: rules, alerts and dashboards serve both stacks, keep the label `environment` in every `by (...)` and `environment=~"$environment"` in
  every panel (empty in Compose), and copy them to `deploy/observability/files` (CI compares). Each environment has a `collector`
  (`deploy/data/files/collector.alloy`) that writes to `intake` with a client certificate; container figures come from the kubelet.
  Grafana: `https://grafana.unijourney.localhost`, password from `vault.ps1 grafana`. A new service to watch: its line in the collector and in
  `$watched` of `deploy/data/templates/network.yaml`
- Network in the cluster: everything refused unless listed (`templates/network.yaml` of each chart): a new connection between pods needs a line on
  both sides, a new port of the backend too. The backend reaches the internet only through `egress` (our nginx, `CONNECT`, names in
  `egress.allowed`), by the JVM's `https.proxyHost`. `deploy/chart/check.sh` tests open and closed doors. Runbook: "The network"
- Staging (GitOps): after a merge into the working branch `staging.yml` (both repos) tests, publishes, signs and writes `deploy/` +
  `images.yaml` (digests) on the branch `staging`, which Flux follows (`deploy/gitops/cluster`, `platform`, `staging`). Never edit that
  branch by hand. `.\deploy\gitops\gitops.ps1 up|status|trust <name>`; `deploy/gitops/check.sh` (CI) tests it with its own Git server.
  Only images signed by `staging.yml` or listed in `deploy/gitops/signatures` start there (policy-controller, namespace `signatures`): a new
  third-party image needs its line, renaming `staging.yml` or the working branch changes who signs.
  Production (simulated, same cluster, namespace `production`): the workflow `promote.yml` (`promote.sh`) prepares the tree of `staging` on the
  branch `promotion`, a pull request into `production` releases it, its *Revert* goes back. `gitops.ps1 stop|start <name>`
  Flux's manifest is generated: `deploy/gitops/update-flux.sh <version>`. `write-branch.sh` and `promote.sh` are the same files in both repos.
  No `helm.sh/chart` label in the charts: Flux adds the commit to the version, and every merge would restart everything
- Releases without interruption (`docs/runbooks/release.md`): `deploy/release/check.sh` (CI `release-check.yml`, every change of `src/main`)
  goes from the version in staging to the new one and back while k6 books exams and listens to the notifications. The previous version runs
  on the new schema, during the update and after a way back: migrations from V30 on only add (expand), what is removed goes in a later release
  with a comment `-- contract: why` above the statement (`MigrationCompatibilityTest`). The same holds for session, cache and event classes.
  `db/migration/beforeEachMigrate.sql` is a Flyway callback: a migration waits 3 seconds for a lock at most
- Vault in the cluster: `.\deploy\platform\vault.ps1 init|unseal|environment <name>|grafana|set <name> <KEY>|status`. A pod signs in with its service account (role
  `<environment>-<service>`), secrets are in `kv-<environment>/uni-journey/*`, database users in `database-<environment>`, policies
  are those of `docker/vault/*.hcl` with the paths replaced. No password in a Kubernetes Secret, value or manifest. The backend's Vault settings are
  environment variables in the chart: a profile's file is read too late. Certificates: cert-manager, one authority per environment, Reloader
  restarts who uses a renewed one (annotation `secret.reloader.stakater.com/reload`), except Vault, which gets a signal
- Native image build (GraalVM, `native` Maven profile): `.\mvnw.cmd -Pnative native:compile`

Tests (`src/test/java`):
- Unit tests for domain rules and handlers (JUnit 5, AssertJ, Mockito), no Spring context.
- `architecture/HexagonalArchitectureTest` (ArchUnit) enforces the layering rules below, including
  "application never depends on web", "common never depends on modules" and "@Retryable only for DataAccessServiceException".
- `architecture/ModularityTests` (Spring Modulith) verifies module boundaries and writes the module docs.
- `infrastructure/persistence/FlywaySchemaIntegrationTest` (Testcontainers, needs Docker) migrates an
  empty Postgres with schema + dev seed and starts Hibernate with `ddl-auto=validate`.
- Other Testcontainers tests (need Docker): Redis (`RedisLoginAttemptCounterIntegrationTest`,
  `RedisAclIntegrationTest`: the real ACL file; `RedisSentinelFailoverIntegrationTest`: a real
  failover with the real templates and entrypoints and the backend connection built from
  `application-redis-sentinel.properties`; both over TLS, certificates from the throwaway CA `TestPki`),
  Postgres (`UserFailedLoginIntegrationTest`), RabbitMQ (`StompRelayMultiInstanceIntegrationTest`:
  two Spring instances share one broker over TLS, started by the real `tls-entrypoint.sh` and
  `rabbitmq.conf.ctmpl`; plain client, foreign CA and wrong host name are refused), Kafka (`KafkaClusterFailoverIntegrationTest`: a 3-node
  KRaft cluster over TLS started by the real `tls-entrypoint.sh` loses a partition leader, acks=all
  writes go on, a client without a certificate or without a rule is refused; the clients are built from `application.properties` + `application-tls.properties`).
- `architecture/EndpointAccessMappingTest` fails when a controller endpoint is missing from
  `paths-by-role-mappings.json` (security denies unlisted paths).
- `architecture/ThreatModelTest` checks the threat register `docs/security/threats.yaml` (model and diagrams:
  `docs/security/threat-model.md`): every flow answers the six STRIDE categories, every proof (test or file) exists, no
  accepted risk is past its date. Renaming a test named there, or adding a flow, means updating the register. A weakness
  is fixed first and written there afterwards: the repository is public.
- `architecture/AsvsTest` checks `docs/security/asvs.yaml`, the answer to each of the 253 requirements of OWASP ASVS 5.0.0
  levels 1 and 2 (met with a proof, none, accept with a date). What the standard asks to have written down (sessions, keys, data levels,
  logs, outside systems) is in `docs/security/decisions.md`: a new key, log or outside system goes there.
- `UniJourneyBackendApplicationTests` loads the full context and needs the whole local stack.

## Architecture

### Hexagonal modules + CQRS

Each business capability lives under `src/main/java/com/alex/unijourneybackend/modules/<name>/`
(`user`, `admin`, `professor`, `student` (incl. the study plan, part of the Student aggregate),
`mfa` (second factor of the administrators), `registration`, `account` (admin management of accounts and their profiles), `auth`, `password`
(reset flow), `password_policy`, `degree_course`, `course`,
`curriculum` (study plans to copy at the enrollment), `institution` (the university this installation serves, notices), `regulation` (the university's rules, by academic year), `professor_duty` (duties entrusted to a professor), `degree_change` (requests to change degree course), `credit_recognition` (exams of a career that count in another; credits already earned of a second master), `prerequisite` (which exams come before which others), `examination` (booklet), `examination_appeal`, `examination_outcome`, `notification`, `audit`
(append-only audit trail of commands and sign-ins), `privacy` (personal data export), `document` (PDF
booklet, transcript and certificates of a career: Thymeleaf `templates/documents` + openhtmltopdf)). Every module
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

Top-level packages under `com.alex.unijourneybackend`:

- `modules/<name>/` — feature modules (above). Module-specific enums live in the owning
  module's `domain/enums`, module-specific validators in its `application/validation` (business
  checks needing ports) or `web/validation` (request-shape checks).
- `common/` — shared kernel, split by layer like a module (`domain`, `application`, `events`,
  `infrastructure/persistence`, `validation` for generic annotations only, `web`). It never
  depends on `modules` or on the root `infrastructure` (ArchUnit `COMMON_IS_SHARED_KERNEL`).
  Put something here only if at least two modules use it.
- `infrastructure/` — app-wide adapters and bootstrap: `config/` (Spring configuration, path
  mappings, resilience), `system/` (process control, broker status), events outbox/inbox/Kafka, cache,
  notification delivery, `websocket/` (STOMP broker), `audit/`, `logging/` (PII masking),
  Vault DB credentials.

### Spring Modulith

Each module is a Spring Modulith application module: `modules/<name>/package-info.java` carries
`@ApplicationModule` (`spring.modulith.detection-strategy=explicitly-annotated`, so `common/` and
`infrastructure/` are shared code, not modules). `architecture/ModularityTests` runs
`ApplicationModules.verify()`:

- the module graph must be acyclic;
- a module may use another one only through packages marked `@NamedInterface`
  (`package-info.java` in e.g. `user/domain/model`). Everything else is internal.

When a module needs something from another one: if the other module is "below" it, use (or
expose with `@NamedInterface`) that package. If it would create a cycle, invert it: a port in the
lower module implemented by the upper one (`student.application.port.out.CourseBookingsPort`), a
domain event, or, for HAL links, a `RepresentationModelProcessor` in the module that owns the
target endpoint (`CreateAppealLinkProcessor`, `AppealOutcomesLinkProcessor`). The test also writes
PlantUML diagrams and module canvases to `target/spring-modulith-docs`.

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
6. WebSocket (STOMP) goes through Spring's broker relay to RabbitMQ (`app.websocket.broker=relay`,
   `infrastructure/websocket/UniJourneyWebSocketConfig`), so it works across backend instances;
   `simple` is the in-memory broker for a single instance. RabbitMQ's user comes from Vault
   (`secret/uni-journey/rabbitmq`, `docker/vault/setup-rabbitmq.ps1`). Running several instances:
   `docs/runbooks/multiple-instances.md`. A live connection does not outlive its HTTP session: `LiveConnectionGuard`
   compares them every 30 s (`app.websocket.session-check`) and closes with 1008, on which the frontend asks for
   the notifications again and so finds out it is signed out. RabbitMQ is TLS 1.3 only (no AMQP, no plain-text port):
   STOMP 61614, management 15671 (nginx verifies it), metrics 15691; certificate `rabbitmq` from
   `docker/tls`, key copied for the rabbitmq user on a tmpfs by `docker/rabbitmq/tls-entrypoint.sh`.
   With profile `tls` the relay uses the SSL bundle `rabbitmq` (`app.websocket.relay.ssl-bundle`,
   host name checked); without TLS: `RABBITMQ_SSL_BUNDLE=` and `RABBITMQ_STOMP_PORT=61613`.

### Security / authorization

Session-based auth with optional Google OAuth2 login (`modules/auth`: `application/`,
`infrastructure/security/`, `web/`). Role-based URL authorization is data-driven, not annotated
per-controller: `src/main/resources/path/paths-by-role-mappings.json` lists `publicUrls`, `authenticatedUrls`,
`adminUrls`, `studentUrls`, `professorUrls` (Ant-style patterns, under `unijourney.security.paths`), loaded by
`infrastructure/config/mapping/PathsByRoleMappings` and wired into
`modules/auth/infrastructure/security/config/UniJourneyWebSecurityConfig`. When adding an endpoint, add
its path pattern to the right array in that JSON file rather than using method-level security
annotations. Anything not listed is denied (`anyRequest().denyAll()`); `architecture/EndpointAccessMappingTest`
fails the build for a controller endpoint missing from the file, and `AuthorizationRulesTest`
checks who gets which status on each area. WebSocket notification topics by event type are in
`path/web-socket-topics.json` (`unijourney.websocket.topics`, `WebSocketTopics`). The STOMP endpoint
path is the constant `UniJourneyWebSocketConfig.ENDPOINT` (a contract with the frontend and nginx,
so not a property).

Admin permissions (V22): one admin is the *super admin* (`people.admins.super_admin`, at most one
live): every panel, plus what is his alone: managing admins (`/api/v1/admins/**`: create with the
panels in `NewAdminRequest`, `PUT /admins/{id}/permissions`), the ADMIN profile of an account and
the Vault UI. Any other admin reaches only the panels granted to him (`AdminPermission`,
`people.admin_permissions`) and never a URL holding the super admin's id. Enforced by
`auth/infrastructure/security/authorization/AdminAreaAuthorizationManager` (rules: method + pattern
-> permission, first match wins, no match = denied) on the whole `adminUrls` area, reading
`AdminAccess` from the database on every request: a new admin endpoint needs a rule there too.
Who teaches what (`/api/v1/courses/**`, `CourseAssignmentController`) belongs to the PROFESSORS panel: every change goes
through `CourseProfessorAssignment`, and appeals already scheduled keep their professor (snapshot in the appeal).
The frontend asks `GET /api/v1/me/admin-access` to build the menu. The super admin's profile cannot
be removed nor his permissions changed (`SUPER_ADMIN_PROTECTED`). Seeded super admin:
`admin@unijourney.test` (V1017), whose password is not the shared test one and is not in the repo;
seeded ordinary admin with some panels: `ops.admin@unijourney.test` (V1018, shared test password,
used by the frontend end-to-end tests).
Vault publishes no host port: its UI is `http://localhost/vault/` through nginx (`auth_request` on
`/api/v1/system/vault/authorize`, super admin only), then Vault's own login; on the host use
`docker exec unijourney-vault vault ...`.

Second factor (V24, V25, module `mfa`, runbook `docs/runbooks/second-factor.md`): ADMIN is never the active
role until the session has proved a second factor (passkey, TOTP or a recovery code), at most 12 hours ago.
Enforced in `AccountSessionService` (sign-in, `/auth/me`, role switch) and again on every request by
`AdminAreaAuthorizationManager`, which also re-checks the enrollment: a reset closes open sessions'
admin area at once. The proof is a Spring Security `FactorGrantedAuthority` in the authentication
(`SecondFactorProof`): whoever rebuilds the authentication must carry the factors over. `LoginResponse.secondFactor`
(`NOT_NEEDED|SETUP_REQUIRED|REQUIRED|PROVED`) drives the frontend; errors `SECOND_FACTOR_*`. Critical actions
want a recent proof (`AdminAreaAuthorizationManager.STEP_UPS`: 5 minutes, Vault UI 30; own factor changes in
`SecondFactorController`), otherwise `SECOND_FACTOR_STEP_UP`: the frontend asks for the code and repeats the request. Wrong codes
are counted in the same transaction: the service returns the outcome, the handler throws afterwards.
TOTP secrets are AES-256-GCM with `MFA_ENCRYPTION_KEY` (Vault, `docker/vault/setup-mfa.ps1`; never
replace it). Reset: super admin (`DELETE /admins/{id}/second-factor`), or for the super admin
`docker/postgres/reset-second-factor.ps1`. Passkeys: `PasskeyController`
(auth) keeps the challenge in the session, `WebAuthnPasskeyCeremony` (mfa) runs Spring Security's relying party
operations on the holder's passkeys only (its filters, tables and principal are not used); user verification is
required; bound to `app.mfa.passkeys.relying-party-id`. Tests: `SoftwareAuthenticator`. Passwords do not expire (NIST SP 800-63B-4); the expiry
column stays, to force a change.

One account, many profiles: an account (`user` module, `auth.users` + `auth.user_roles`) holds
any combination of the roles ADMIN/PROFESSOR/STUDENT, one per profile (`student`, `professor`,
`admin` modules, keyed by the account id and referencing it by `UserId` only). A session acts
with one *active role*: the authorities are `ROLE_<ACTIVE>` only (none until a multi-role
account picks one with `PUT /api/v1/auth/active-role`), and each URL area accepts only its own
role. Profiles are soft deleted (`deleted` flag, V12) because registers/professor codes are
referenced by the exam history.

Student careers (V20): `people.students` holds one row per career (an enrollment in a degree
course), each with its own register, study plan and booklet; `account_id` points to the account and
`is_current` marks the career the account works with (the active one, else the last closed one).
`Student.getId()` stays the account id, `getCareerId()` tells the careers apart, and
`StudentRepositoryPort.findById/findByUsername` return the current career, so the other modules keep
working by register. A career is ACTIVE, GRADUATED (date, final grade /110, honours) or TRANSFERRED (V34: left for another degree course, date); a closed
career books no appeals and swaps no courses (`Student.assertActive`). The admin awards the degree
(`POST /students/{id}/graduation`, every plan course in the booklet, `PassedCoursesPort` implemented
by the booklet module); a bachelor graduate starts a master with `POST /student/careers`
(`CareerEnrollmentPolicy`). `GET /examination/booklet?register=` reads the booklet of another own career.
`entry_year` (V34, 1 by default) is the year of course a career starts from: the years are counted from `Student.getYearsCountedFrom()`, never from
`enrolled_on` directly. `examinations.recognized_from` names the exams of a previous career an entry comes from (null: passed in this one).

Exam access (V30): a student sits an exam only on a day after the lectures of its semester, in the year the course has in
the study plan, counted from the academic year of enrollment, or before for who started from a later year (`LectureCalendar`; last days from the regulation in force in the year of those lectures). `ExamAccess` is the one place that
says it, used by the booking (`EXAM_NOT_OPEN`), the list of appeals (`opensOn`, no `book` link) and `AppealAudience`: a new condition goes in all
three, as `MissingPrerequisites` does. `courses.semester` / `course_modules.semester`: a module without its own follows the course, null = second. A new seeded student needs
an `enrolled_on` that makes those exams possible.

Prerequisites (V31, module `prerequisite`, panel and permission `PREREQUISITES`, `/api/v1/prerequisites`): the exam of a course is booked only with its
prerequisites in the booklet (`PREREQUISITES_MISSING`; names in `missingPrerequisites`), those of the student's plan only; bookings already made stay.
`PrerequisiteGraph` (one per degree course) refuses cycles and courses taught later; a change that adds an edge takes the lock of
the degree course first. The page offers the `candidates` the backend sends. A new `AdminPermission` widens
the CHECK of `people.admin_permissions` in a migration, and needs a rule in `AdminAreaAuthorizationManager`.

Curricula (V32, module `curriculum`, public `GET /api/v1/curricula?degreeCourse=`): a study plan already filled in, plus elective slots
(year, semester, CFU, optional group of courses). It is a template: `StudyPlan.of` copies it at the enrollment (field `curriculum`, a name, in the
registration, the student profile and `POST /student/careers`), the plan keeps only its name. No name = the first curriculum, no curricula = every course of the
degree course, as before V32. A plan with a curriculum changes only through its slots (`/study-plan/slots/{id}`, rel `choose`; who can
fill one: `ElectiveCourses`), a plan without one through `/study-plan/swap`. The degree needs every slot filled (`StudyPlan.isComplete`), and the CFU of a plan are
its courses' plus `openCfu()`. `mandatory_course` means mandatory for the whole degree course: a course of one curriculum only is `false`.
The seeded ones (V1023, all 180 or 120 CFU, checked by `FlywaySchemaIntegrationTest`) come from the regolamenti.

Writing the curricula (V35, `CurriculumDesk`, `/api/v1/teaching/curricula`): the professor with the duty `CURRICULA` works on a draft (`academic.curriculum_drafts`,
jsonb, same id as the curriculum it is or will be, saved whole on top of a `version`) that may be incomplete; publishing checks `CurriculumRules` and replaces the rows of
`academic.curricula` under a lock on the degree course. A new rule goes in `CurriculumRules` with its `RuleCheck.Rule`, and its text in the frontend. The name is fixed once
published (plans and pending registrations hold it). A withdrawn curriculum is not offered, but honoured by name for 48 hours (`PublishedCurriculum.GRACE`);
the last one stays. `courses.activity` tells internship and final exam from the taught courses: never go by the name.

Professor duties (V33, module `professor_duty`): a permission on a resource, not a role: a professor holds a `Duty` (`CURRICULA`, `DEGREE_CHANGES`, `CREDIT_RECOGNITIONS`) for one
degree course (`people.professor_duties`). Given and taken back by the PROFESSORS panel (`/api/v1/professor-duties`), read by the professor at
`/api/v1/teaching/duties`. An endpoint that needs one asks `ProfessorDuties.require(username, duty, degreeCourseId)` in its handler, at every request: the URL area
(`/api/v1/teaching/**`) only says "a professor". Removing the profile withdraws them (`ProfessorRemovalPort`). A new duty widens the CHECK in a migration. The queries leave out the duties
this version does not know, which a later one may have given.

Change of degree course (V36, V37, module `degree_change`, `/api/v1/student/degree-changes`): a student asks to move to a degree course of the same level, whose
degree they do not hold yet (`Student.hasGraduatedFrom`), where a professor other than the student holds `DEGREE_CHANGES`; one open request for each account. `DegreeChangeRequest` holds the states. The professor evaluates at `/api/v1/teaching/degree-changes` (`DegreeChangeDesk`; without
the duty, or for one's own request, 404). `RecognitionRules` (module `credit_recognition`) says which exams can count for which courses of the plan asked for (`TAUGHT` only, no CFU twice, CFU at least
those of the course, grade = mean weighted by CFU). What is matched is a `PassedExam`: a booklet entry or, for an integrated exam, one of its modules (`ModuleResult`, own grade and CFU; V40
`module_result_id`), and one exam alone may cover several courses within its CFU (the frontend's `freeExams` repeats that count); the electives are chosen after the change.
The student confirms within 30 days (`CONFIRMATION_TIME`; an hourly job expires the others), and `DegreeChangeMove` does it all in one transaction: career left TRANSFERRED, its bookings
cancelled, new career, recognised exams in its booklet; refused with a grade still to accept or when the plan evaluated has changed. Who adds something to an open career
(a booking) calls `StudentRepositoryPort.requireOpen` first, as `BookAppealHandler`: a shared lock against the exclusive one of who closes it. Attachments are the only uploads: PDF, JPG, PNG recognised by content (`AttachmentType`), 5 MB, five for a
request, in `academic.degree_change_attachments`, always downloaded. A larger limit goes in `Attachment.MAX_SIZE`, `spring.servlet.multipart.*`, the CHECK, nginx's
location of the attachments (the others stay at 1 MB) and the memory of the `edge` pod.

Credits already earned (V38, V39, module `credit_recognition`): enrolling in a second master (`StudentProfileService` calls `EnrollmentPort`, implemented by `CreditRecognitionOpening`; not
for a change of degree course) opens a file when a course of the plan, or an elective its slots list, was passed in another master (same course, same name or a part of it, whatever its CFU). Only exams of the same level, `TAUGHT`,
where they were taken (`EarnedCredits`). The file opens also when nobody holds `CREDIT_RECOGNITIONS` for the degree course, and waits. The professor answers once at `/api/v1/teaching/credit-recognitions` (`CreditRecognitionDesk`): what
is recognised enters the booklet at once, an elective fills its slot (`ElectivePlaces`), open bookings of the course are cancelled, a grade still to accept comes first. Who writes the booklet of an open career calls
`requireOpen` first (`AcceptGradeHandler`). Seeded case: `marta.leone@unijourney.test` (V1027), who enrols in INGEGNERIA ELETTRONICA MAGISTRALE.

Integrated courses (V21): a `Course` may hold `CourseModule`s (>= 2, CFU adding up to the course's), each
with its own professor (the course's professor is the coordinator). Their appeals are per module
(`examination_appeals.module_id`, `ExaminationAppeal.ofModule`); an accepted module grade becomes a
`ModuleResult` (`academic.module_results`, booklet module), not a booklet entry.
`IntegratedExamProgress` records the course once an academic year (`common/domain/time/AcademicYear`) finds every module still
valid: CFU-weighted grade rounded half up, honours only if every module has them. A module counts through `module_results.valid_through`,
written once when its grade is accepted, by the regulation of the student's year of enrollment (null: the year of the exam only); then it has lapsed.
`GET /examination/booklet/partials` lists the courses in progress. Dev seed V1015 rebuilds four
degree courses on the Politecnico di Bari 2025/26 plans (one curriculum each, the first of V1023).

The university (V41, module `institution`, panel and permission `INSTITUTION`): one installation serves one university, so `academic.institution` holds one row and no
table refers to it. Its name, contacts, colour, logo and language are asked to `InstitutionDirectory` (`application/api`), never written in a page, a template or a message: "UniJourney" is
the name of the application, not of the university. Public `GET /api/v1/institution`, `/institution/logo`, `/institution/notices` (those of today); admin `/api/v1/institution-settings`.
The profile is cached (`institution`, 5 minutes, evicted by a change). The colour must reach 4.5:1 with white (`BrandColor`); the logo is a PNG or JPG opened when it arrives (`Logo`),
never an SVG. The frontend makes its palette from the colour (`brand-palette.ts`). A previous version cannot read a new `AdminPermission`: no seed grants one in the release that adds it.

Regulations (V42, module `regulation`, panel and permission `REGULATIONS`, `/api/v1/regulations`): the rules each university decides (last days of the lectures, CFU that suggest a
later year, tolerance on a year's CFU, free choices, most exams, internship, years a module counts) are rows of `academic.regulations`, each valid from `first_year` until the
next one begins; V42 writes those the code had. Never a threshold in the code: ask `RegulationDirectory` (`inForceIn` a year, `inForceOn` a day), and decide whose year counts: of the enrollment
(modules), of the lectures (exam access), of today (curricula published, degree changes evaluated). What must outlive a change is written where it is decided. Only a regulation
still to begin changes (`STATE_CONFLICT`), which is why a career needs no column for its own. The limits of the law are constants of `Regulation` and CHECKs; the final exam is not a setting (D.M. 270/2004).
A new rule: a column with a default, the record, the request, the model, and its line in the frontend's `RULES`. The month the academic year begins in (`app.academic-year.first-month`, 9 by default) is chosen
once for an installation: every stored academic year was counted with it. Tests: `RegulationFixtures`.

People and degrees from elsewhere (V43): a person is identified by a `PersonalId` (sealed: `TaxCode` or `ForeignDocument`), one text in the API (`taxCode`: `PASSPORT FR 12AB34567`); with
a document `auth.users.tax_code` holds a placeholder (`PersonalIdEmbeddable`), so never read that column as a tax code: join the `document_*` ones. Postcodes abroad go in `postal_code`, `zip_code` is then
`00000`; five digits are asked only of `Address.ITALY`. A third type of degree course, `SINGLE_CYCLE` (five years, level 2, from school; `DegreeType.isSecondLevel`), has its limits in the regulation; the version before V43
cannot read it, so the first one is written in a later release. A master asks for a bachelor of this university, a single-cycle one, or an `ExternalDegree` declared at the enrollment (`externalDegree` in every
request that creates a career; `EXTERNAL_DEGREE_REQUIRED`), which the STUDENTS panel verifies or rejects (`/api/v1/students/external-degrees`, `DegreeDeclarations`; the student corrects it at `/api/v1/student/external-degree`).
Until then `ConditionalEnrollments` stops bookings (`EXTERNAL_DEGREE_NOT_VERIFIED`), `AppealAudience` and graduation: it is one more condition of the exam access. The grade scales are in `GradeScale` (common) only; a grade
of another scale is a text, never converted. Seeded case: `sanne.devries@unijourney.test` (V1029).

### Persistence & config

- Schema: Flyway is the only source of truth. `db/migration/` holds schema migrations (all
  environments); `db/seed/` holds demo/QA data (versions `V1000+`), added only by the `dev` profile
  (`application-dev.properties`, enabled by `start.ps1` and the `app` compose service).
  Hibernate runs with `ddl-auto=validate`: every entity change needs a migration. New schema
  migrations take the next free number after the last `db/migration` one (dev allows out-of-order).
- Database constraints are a safety net, not a second home for business rules: the domain checks
  first, the schema repeats only stable integrity invariants (V23: grade CHECKs, composite FKs
  module -> its course, and the deferred constraint trigger `ck_course_modules_add_up`, which emulates an
  SQL assertion and locks the course row against write skew). Prefer CHECK/FK/UNIQUE over triggers.
  Rationale: `docs/decisions/db-integrity-constraints.md`.
  `@DataJpaTest` never commits: test a deferred trigger with `set constraints all immediate`.
- Profiles: `dev` (seed data, Swagger) locally; `prod` (`application-prod.properties`: Secure
  session cookie, no API docs, schema only) for HTTPS deployments.
- Public registration is confirmed by e-mail (`modules/registration`): `POST /api/v1/registration`
  always answers 202 with the same body and stores a pending request (`auth.pending_registrations`,
  V18, token SHA-256, 24h, purged hourly) without password; an address or tax code that already has
  an account gets a notice e-mail instead, so the endpoint reveals nothing. `POST
  /api/v1/registration/activation` (token + password) runs the student/professor use case. A professor's
  invitation code is checked already at the request (`ProfessorInvitations.requireRedeemable`, before any
  account look-up: 400 `INVALID_INVITATION`) and again, under a lock, at the activation that consumes it.
  Issuing an invitation e-mails the code to the professor with a link that fills it in (`#invitation=`).
- E-mails: Thymeleaf templates, never text in Java. `templates/mail/html/<name>.html` (shared
  `html/layout.html`: layout + button fragment, inline styles) and `templates/mail/text/<name>.txt`,
  sent together as multipart/alternative; every sentence and subject is in `mail/messages.properties`
  and `messages_it.properties` (same keys, `MailLanguageTest`; MessageFormat everywhere: write a quote as `''`); the language is that of the university
  (`MailComposer.locale()`), and header, footer, colour and sender's name are its profile's. One composer: `infrastructure/email/MailComposer`
  (dedicated engine in `MailTemplateConfig`, not the MVC view layer), `MailDelivery` sends.
  With the `dev` profile every e-mail goes to Mailpit (`docker/mailpit`, UI http://localhost:8025),
  never to a real mailbox; the SMTP account from Vault is used by the other profiles only.
  Seeded accounts use the reserved `.test` domain: never seed a real address.
  Direct e-mails (one-time links) go through `EmailSenderPort.send(EmailMessage.of(to, template, model))`.
  A one-time code goes in the fragment of its link (`/reset-password#token=`), never in the query: browsers do not send
  the fragment, so no server or log sees it. The frontend reads it with `oneTimeCode`. nginx's access log
  (`no_query` format, `EdgeAccessLogIntegrationTest`) drops query strings as a second barrier.
  Notifications: events and handlers carry data only; a handler returns a `NotificationContent`
  (key + args + optional user-written details), `TemplateNotificationContentRenderer` turns it into
  the in-app text (`notification.<key>.text`), the subject (`.subject`, or the parent key's) and the
  e-mail (template `notification`), stored on the delivery (`html_body`, V19) for the retries.
  An event for many people is published once and its handler finds the recipients (a new appeal: `AppealAudience`,
  the students who could book it). A new event type needs its topic in `path/web-socket-topics.json` and in the
  frontend's `api-websockets.ts`, or its live notification is lost.
  Tests: `MailComposerTest`, `TemplateNotificationContentRendererTest` (every key renders),
  `MailDeliveryGreenMailTest` (real SMTP, GreenMail).
- Admins create professors and other admins without a password (`StaffAccountRequest`,
  `POST /api/v1/professors`, `POST /api/v1/admins`): the account gets a random secret nobody knows
  and `UserRegisteredEvent.passwordSetupRequired`; the password module (`PasswordSetupRequestedHandler`)
  e-mails a one-time link (template `account-setup`, 72h) to `/reset-password?setup=1#token=`, consumed
  by the reset flow. Expired link: "Forgot password" works the same.
- Server restart/shutdown (`POST /api/v1/system/restart|shutdown`, ADMIN) also need the 6-digit
  system PIN in the body (`{"pin": "..."}`), checked by `SystemControlPin` against `SYSTEM_CONTROL_PIN`
  in Vault (`secret/uni-journey/backend`; never in the repository, empty = both off). 5 wrong PINs in
  15 min lock the account out of them for 15 min. A restart exits with code 75; `start.ps1` relaunches
  Spring Boot when the backend leaves `APP_RESTART_MARKER` (mvnw hides the exit code).
- Password reset tokens are stored as SHA-256 (`OneTimeTokens`, V17); the plain token only travels
  in the e-mail, which is why that e-mail is sent directly (`@Async`) and not through the outbox.
- Retries: Spring Framework's `@Retryable` (`org.springframework.resilience.annotation`, enabled by
  `infrastructure/config/UniJourneyResilienceConfig`), never spring-retry. Retry only `DataAccessServiceException`
  (enforced by ArchUnit); the retry interceptor wraps `@Transactional`, so each attempt gets a new
  transaction.
- Optimistic locking: mutable JPA entities extend `VersionedJpaEntity`. A version conflict becomes
  `ConcurrentUpdateException` (409 `CONCURRENT_MODIFICATION`) in `DataAccessGuard`.
- HTTP sessions live in Redis (Spring Session), so session attributes and the security principal
  (`SecurityUserAdapter`, `CustomOidcUser`, `CustomOAuth2User`) must stay `Serializable`.
  Each account's session ids are indexed in `unijourney:account-sessions:<username>`
  (`RedisAccountSessionRegistry`); `AccountSessionsPort.endAllSessions` ends them after commit when
  a profile is removed, the account is closed or the password is set/reset. Any new sign-in path
  must register its session there.
  A session also ends 12 hours after its sign-in, in use or not (`SessionLifetimeFilter`, `unijourney.security.session.max-lifetime`).
  Per-IP login attempts are counted in Redis (`RedisLoginAttemptCounter`): 30 in 15 minutes, because an IP can be a
  whole classroom. One account, whatever the IP: from 5 failures in a row (`SignInPause`, V27: `auth.credentials.locked_until`;
  the old `locked` column is unused) password sign-ins pause for 1 minute, doubling up to 1 hour; at 100 until a reset. The pause
  never applies to a device the account already used (`KnownDevices`: cookie `__Host-UJ-DEVICE`, Redis `unijourney:known-device:*`, own
  count of 5) nor to Google/GitHub, so nobody can shut the holder out by failing on purpose: keep it so. Whoever proves to be the
  holder in a new way must call `DeviceRecognition.remember`. Runbook: `docs/runbooks/sign-in.md`.
- Passwords: 12 to 64 characters (72 bytes at most), no required kinds of characters, refused if common (`password-blacklist.txt`, hashes
  made by `maintenance/security/passwords/make-blacklist.py`) or with the application's name (`password-policy.yml`). The holder
  changes it with `PUT /api/v1/me/password` (current one asked, wrong ones counted on their own, every session ends).
- Cookies are `__Host-SESSION`, `__Host-XSRF-TOKEN`, `__Host-UJ-DEVICE`: always Secure, `Path=/`, no Domain, also when deleted, or the browser drops
  them. Session ids and CSRF tokens have 256 random bits (`RandomSessionIds`, `SpaCsrfTokenRepository`), not UUIDs.
- Google/GitHub: the provider's identifier opens the account (`auth.federated_identities`, V29); the verified address only links it the first time.
- No administrator ever chooses or sees somebody's password: `POST /accounts/{id}/password-reset` voids it, ends the sessions and
  e-mails the holder a 24-hour link (`PasswordResetRequiredEvent`, handled by the password module).
- Redis runs as a primary + two replicas + three Sentinels (`docker/redis/`); the backend reaches it
  through Sentinel with profile `redis-sentinel` (set by `start.ps1` and the `app` container),
  standalone otherwise (tests, e2e). ACL users from Vault (`secret/uni-journey/redis`, setup
  `docker/vault/setup-redis.ps1`): the backend user may touch only `unijourney:*` keys and no
  `@dangerous` command, so every key the backend writes must start with `unijourney:` (cache keys
  get `unijourney:cache:`) and never use `KEYS`. TLS 1.3 only (no plain-text port, options on the
  entrypoints' command line; certificates `redis` and `redis-sentinel` from `docker/tls`): the
  `redis-sentinel` profile carries the SSL bundle, `redis-cli` needs `--tls --cacert /tls/ca.crt`.
  Runbook: `docs/runbooks/redis-sentinel.md`.
- Kafka runs as one node by default or as a 3-node KRaft cluster with `start.ps1 -HA` (profile `ha`
  in `docker/kafka/compose.yaml`, own volumes): `KAFKA_*` variables pick the topology for Compose and
  the backend (`spring.kafka.bootstrap-servers`, `app.kafka.topics.replication-factor` /
  `min-insync-replicas`: 1/1 or 3/2, applied when a topic is created). Producer `acks=all` + idempotence.
  TLS 1.3 on every listener (`INTERNAL` 9092, `HOST` 29092+, `CONTROLLER` 9093; not named `SSL`, the
  image's script would want JKS), one certificate `kafka` for all nodes, PEM key store built on a
  tmpfs by `docker/kafka/tls-entrypoint.sh` (root, then appuser). Mutual TLS: clients need a certificate
  (`kafka-backend`, `kafka-ui`), and what each may do is in `docker/kafka/acls.sh`, everything else is refused:
  a new topic or consumer group needs its line there. Kafka UI is read-only. The backend uses the SSL bundle
  `kafka` in `application-tls.properties` (`KAFKA_SECURITY_PROTOCOL=PLAINTEXT` only without TLS, e.g.
  the frontend e2e job). CLI tools in the containers need `--command-config /etc/kafka/client-ssl.properties`.
  Runbook: `docs/runbooks/kafka-ha.md`.
- Overload: virtual threads are no limit, so `OverloadFilter` (`infrastructure/web/filter`) caps the requests in progress
  (`app.overload.max-concurrent-requests`, and a smaller `max-concurrent-sign-ins` because BCrypt is slow) and answers 503 with
  `Retry-After` at once to the others, before session and database. Not on the actuator's port. New values are proved with the load
  test `overload`; runbook `docs/runbooks/error-budget.md#overload`.
- Caching: Redis `CacheManager` in `infrastructure/cache/redis`; cache read models (records),
  not domain objects or web DTOs.
- Secrets (DB, mail, OAuth2, Redis, etc.) are sourced from HashiCorp Vault
  (`spring-cloud-starter-vault-config`) via a Vault proxy in local dev, not from `.env` —
  see `start.ps1` and `docker/vault/`.
- DB credentials are dynamic (Vault database secrets engine, role `uni-journey-backend`): the app
  logs in as short-lived `v-...` users that default to `SET ROLE uni_journey_owner`, the NOLOGIN
  role owning all schema objects. `VaultDatabaseCredentialsRotator` (`infrastructure/database/vault`)
  swaps the Hikari credentials when the lease can't be renewed any more. Setup (idempotent, needs a
  Vault root/admin token): `docker/vault/setup-database-engine.ps1`; Postgres roles in
  `docker/postgres/init/01-vault-database-roles.sql`. Never create objects owned by a `v-...` user.
- The audit trail is append-only for the backend too: `audit.*` belongs to `uni_journey_audit` (NOLOGIN, no members), the backend
  has SELECT and INSERT, and deletes old records only through `audit.purge_audit_event` (never younger than a year).
  `docker/postgres/init/02-audit-owner.sql`, applied by `start.ps1` at every start, and V28 do the handover
  (`AuditOwnershipIntegrationTest`). A migration cannot alter `audit.*` any more: such a change goes through that script.
  A record that cannot be written is counted (`MeteredAuditTrail`) and raises the alert `uj-audit-write-failed`.
- The Postgres bootstrap superuser credentials live only in Vault (`secret/uni-journey/postgres-admin`,
  readable only by AppRole `postgres-bootstrap`, not by the backend). The one-shot `postgres-secrets`
  Vault Agent renders them into a Docker volume before Postgres starts — never write them to host files.
  Setup: `docker/vault/setup-postgres-bootstrap.ps1`.
- Local infra (Postgres, Redis+Sentinel, Kafka+Kafka UI, RabbitMQ, Mailpit, Nginx, Vault+proxy, Loki/Alloy/Tempo/Prometheus/
  Grafana/cAdvisor/redis-exporter/blackbox, nightly postgres-backup, pgbackrest, Garage + rclone off-site copy) is a single Compose project `unijourney`: `docker/compose.yaml` `include`s one
  `docker/<area>/compose.yaml` per area, all on the same network (reach services by service name).
  Observability services are behind the `observability` profile, the backend container behind `app`.
  Ports are published on `127.0.0.1` only. Named volumes keep their pre-merge names
  (`kafka_kafka_data`, ...) on purpose — don't rename them, data lives there.
  PostgreSQL 18 (`postgres:18.7-alpine`, image layout: volume `postgres_postgres18_data` on
  `/var/lib/postgresql`, PGDATA and pgBackRest `pg1-path` = `/var/lib/postgresql/18/docker`). A major
  upgrade is a dump/restore onto a NEW volume by `docker/postgres/upgrade-major.ps1` (fingerprint
  compared before/after, then `pgbackrest stanza-upgrade` + full); the old volume
  (`postgres_postgres_data`, 16) stays untouched as the way back until removed by hand. Testcontainers,
  `postgres-backup` and the frontend e2e use the same major. Runbook: `docs/runbooks/postgres-major-upgrade.md`.
  Keep the `unijourney-*` `container_name`s: the Grafana dashboard selects containers by that prefix.
  Every service: `logging: *logging` (driver `local`, rotated), a `mem_limit`, and
  `no-new-privileges`. Tool UIs are never published: they go behind nginx `auth_request`
  (`/observability/*`, Kafka UI included); Grafana trusts `X-WEBAUTH-USER` only from nginx's fixed
  address on the `edge` network (`grafana-edge`). Alloy reaches Docker only through
  `docker-socket-proxy` (GET containers/networks). nginx's `backend` upstream is rendered from
  `docker/nginx/templates/upstreams.conf.template` (`BACKEND_UPSTREAM`, `FRONTEND_UPSTREAM`), its HSTS policy from
  `hsts.conf.template` (`NGINX_HSTS`: 5 minutes locally, 2 years in production). blackbox_exporter
  probes every TLS endpoint (`blackbox.yml`, job `tls-certificates`, alert `uj-tls-expiry` at 21
  days) and, for availability as a user sees it, a public API page through nginx (job `edge-availability`).
  Latency objectives need a histogram bucket at each threshold:
  `management.metrics.distribution.slo.http.server.requests`. Prometheus keeps 35 days, at most 4 GB.
  Of cAdvisor it stores only the metrics in use (keep list in `prometheus.yml`): a panel on another `container_*` needs it there.
  Docker's disk on Windows: `start.ps1` warns over 50 GB, scripts and theory in `maintenance/docker/README.md`.
  Service level objectives: `docker/observability/rules/slo.yml` (indicators, burn rate, error budget as recording
  rules `slo:*`), tested by `slo_test.yml` with `promtool`; a new slow or non-user endpoint goes into its exclusion list.
  Alerts on the budget (`uj-slo-fast-burn`, `uj-slo-slow-burn`) only read its `slo:*_burn:bool`; dashboard `unijourney-slo`,
  runbook and policy `docs/runbooks/error-budget.md`. A rule removed from `grafana-alerting.yml` must be listed in `deleteRules`.
  Alert e-mails: contact point and policy in `grafana-notifications.yml`, Grafana SMTP
  to Mailpit (`GRAFANA_SMTP_HOST`, `GRAFANA_ALERT_EMAIL`); `uj-disk-space` warns at 85% of a host disk. Production HTTPS (ACME, HSTS/preload, CAA, go-live checklist): `docs/https.md`.
  Backups (`docs/runbooks/backup-and-restore.md`): Postgres archives every WAL segment with
  pgBackRest (`archive_mode=on`, `archive_timeout=300`: RPO 5 min) into the volume
  `postgres_pgbackrest_repo`; the `pgbackrest` sidecar (same image, `docker/postgres/Dockerfile` =
  postgres alpine + the pgbackrest binary) takes a full every 7 days and a differential every
  24 h; point-in-time restore commands in the runbook. `pg_dump` stays as the independent logical copy.
  Dead man's switch alerts on Loki (`uj-backup-*-stale`, `uj-wal-archive-failing`) look for the
  jobs' `backup: done` / `pgbackrest: done` lines: keep those words when changing the scripts.
  Off-site copy (profile `offsite`, `docker/backup/`, set up once by `setup-offsite.ps1`, then
  started by `start.ps1` when the volume `offsite_backup_approle` exists): Garage v2 (S3, one node:
  simulated other site) behind `s3-tls` (nginx, `s3.unijourney.internal:3443`); pgBackRest repo2
  AES-256 whose options are rendered from Vault (`secret/uni-journey/offsite`) into
  `/etc/pgbackrest/conf.d/repo2.conf` (empty = no repo2), and `offsite-copy` (rclone crypt) for dumps
  and Vault snapshots. archive-push needs every configured repository: with repo2 on, Garage down
  means WAL waits.
  Restore drills: `docker/vault/drill.ps1`, `docker/postgres/pgbackrest/drill.ps1` (throwaway container,
  `-Repo 2` = off-site copy), register `docs/runbooks/restore-drills.md`; CI workflow `backup-drill.yml`
  runs `pitr-test.sh` (backup, drop, PITR) when `docker/postgres/**` or `docker/backup/**` change.
  Disaster recovery by scenario + post-recovery checklist: `docs/runbooks/disaster-recovery.md`; monthly
  offline copy (age, `docker/backup/age-recipients.txt` = public keys only): `docker/backup/offline-copy.ps1`.
  Vault runs on Raft storage (`vault_raft_data`; the old `vault_vault_data` file storage is moved once
  by `docker/vault/migrate-to-raft.ps1`), audit device on stdout and nightly snapshots by
  `vault-backup` (`setup-vault-operations.ps1`). Vault's image is pinned to a full version and changes only
  through `docker/vault/upgrade.ps1` (copy of the volume first; `start.ps1` refuses otherwise), runbook
  `docs/runbooks/vault-upgrade.md`. The 2.x image runs as `vault`, not root: a container that writes a
  root-owned volume needs `user: root` / `--user root`. The backend image carries a JDK 25 AOT cache made
  by a training run in the Dockerfile: a new mandatory property without a default must get a
  placeholder value there too, or the image build fails.

## Conventions

- Respond to the user in Italian; keep code, identifiers, comments and commit messages in English.
- Documentation changes with the code: a pull request that makes a page of `docs/`, a diagram of `docs/architecture.md` or the
  README untrue corrects it too.
- Keep the domain layer (`domain/` in every module, plus `common/domain`) free of Spring/JPA/web
  dependencies.
- Controllers call only `CommandBus`/`QueryBus`.
- Mappers: flat field-to-field ones (web request -> command, domain -> view/DTO) are MapStruct
  interfaces with `@Mapper(config = UniJourneyMapperConfig.class)` (`common/application/mapping`:
  Spring bean, unmapped target = build error); tests use the generated `*MapperImpl`
  (`FlatMappersTest`). JPA <-> domain mappers that rebuild aggregates through their factories
  (`Course.restore(...)`) and value-object constructors stay hand-written; `UserMapper` is MapStruct.
- Handlers return domain objects or application read models (records in `application/readmodel`),
  never web DTOs. A read model carries the actions the caller may perform (e.g. `AppealAction`),
  computed from the domain rules.
- HATEOAS (HAL, Spring HATEOAS) on every module API (exams, study plan, courses, user management): `web/model/*Model` extends
  `RepresentationModel`, a `*ModelAssembler` turns each allowed action into a link. Relation names
  and their HTTP methods are in `common/web/hateoas/Rels`; a missing link means "not allowed now".
  Paged lists use `common/web/hateoas/PagedModels` (self/first/prev/next/last) and `common/web/Paging`.
- Working plan for the current `fix/piano` branch, when present: `docs/piano-fix.md`.
