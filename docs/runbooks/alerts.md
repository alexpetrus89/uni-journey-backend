# Alerts runbook

The rules are provisioned from `docker/observability/grafana-alerting.yml` and appear in
Grafana > Alerting (folder *UniJourney*). Who is told, and how often, is provisioned too
(`grafana-notifications.yml`): one e-mail per rule and service to `GRAFANA_ALERT_EMAIL`
(default `ops@unijourney.test`), after 30 s of grouping, repeated every 4 h while it fires
(every hour when critical), plus one when it is resolved. Grafana sends them through
`GRAFANA_SMTP_HOST`, locally Mailpit: read them at http://localhost:8025. In production point
these variables to a real relay (`GRAFANA_SMTP_STARTTLS_POLICY=MandatoryStartTLS`).

A rule whose data source does not answer (Loki or Prometheus still starting) sends a
`DatasourceError` e-mail for that rule: it says that the rule could not be evaluated, not that
the condition is true.

In the Kubernetes cluster the rules are the same, copied by `deploy/observability`, and each alert carries the label
`environment` (`staging` or `production`). Left out there: Redis' two (one node, no exporter: see
[service-unreachable](#service-unreachable)) and those on backups, which the cluster does not have. The commands become
`kubectl -n <environment> get pods` and `kubectl -n <environment> logs <pod>`; where the e-mails are:
[kubernetes.md](kubernetes.md#observability).

Each section says what the alert means, what users notice, and what to check first.

## backend-down

**Rule:** `up{job="spring-boot-actuator"} < 1` for 2 minutes (critical).

Prometheus cannot scrape `/actuator/prometheus`: the backend is stopped, crashed or too busy
to answer.

1. `docker ps` / the `start.ps1` window: is the process alive?
2. Backend logs in Grafana > Explore > Loki (`{container="unijourney-backend"}` or the host log
   files): look for the last `ERROR` before the stop.
3. If it is alive but not answering: check the [heap](#heap) and [db-pool](#db-pool) alerts.

## service-unreachable

**Rule:** `min by (environment, instance) (probe_success{job="tls-certificates"}) < 1` for 3 minutes (critical). Only in the
cluster, where the environment's `collector` knocks at `backend`, `redis`, `kafka`, `rabbitmq` and `edge` every 15 seconds.

The service of the label `instance` refuses the connection, or shows a certificate that our authority did not sign or for
another name. What users notice depends on which one: without `redis` everybody is signed out, without `edge` there is no page.

1. `kubectl -n <environment> get pods`: is it running and ready? `Init:0/1` = Vault is sealed.
2. `kubectl -n <environment> describe pod <pod>`: at the bottom, why it does not start or was stopped (`OOMKilled`).
3. Running, and yet closed: its certificate (`kubectl -n <environment> get certificate`) or a missing network rule
   ([kubernetes.md](kubernetes.md#the-network)).

## redis-down

**Rule:** "Redis has no primary": `sum(redis_instance_info{role="master"} * on(instance) group_left redis_up) < 1`
for 1 minute (critical). Also fires when the exporter has no data at all.

No Redis node answers as primary: Sentinel could not fail over (fewer than 2 sentinels agree, or
no healthy replica). Redis holds the HTTP sessions, the sign-in IP limit and the cache, so:

- every signed-in request fails (no session store): users must sign in again afterwards;
- sign-ins still work but the per-IP limit is skipped (fail open, counted by
  `unijourney_login_ip_limit_unavailable_total`); the per-account pause and nginx `limit_req`
  still apply, and no device is recognised (`docs/runbooks/sign-in.md`);
- the cache falls back to the database (slower, logged as warnings).

1. Which nodes run: `docker ps --filter name=unijourney-redis --filter name=unijourney-sentinel`.
2. What the sentinels think (password from Vault, `secret/uni-journey/redis`, key
   `REDIS_SENTINEL_PASSWORD`):
   `docker exec -it unijourney-sentinel-1 redis-cli --tls --cacert /tls/ca.crt -p 26379 --askpass SENTINEL MASTER unijourney`
   (`flags`, `num-slaves`, `num-other-sentinels`, `quorum`).
3. Logs of the sentinels (`docker logs unijourney-sentinel-1`): `+sdown` / `+odown` (down for one /
   for the quorum), `+switch-master` (failover done), `-failover-abort-*` (why it did not happen).
4. Restart the nodes: `docker compose -f docker/compose.yaml up -d redis-1 redis-2 redis-3`. Data
   comes back from the AOF (at most ~1 s lost); the sentinels find the primary again and the backend
   reconnects by itself.

Details: [redis-sentinel.md](redis-sentinel.md).

## redis-node-down

**Rule:** `min(redis_up) < 1` for 2 minutes (warning).

One node (primary or replica) does not answer. If it was the primary, Sentinel has already promoted a
replica and the application works; what is lost is redundancy: one more failure and Redis is down.

1. `docker ps -a --filter name=unijourney-redis` and the node's logs.
2. Start it again (`docker compose -f docker/compose.yaml up -d redis-N`): it rejoins as a replica of
   the current primary (Sentinel reconfigures it).

## rabbitmq-down

**Rule:** `up{job="rabbitmq"} < 1` for 1 minute (warning). Also fires when Prometheus has no data
for it.

RabbitMQ is the STOMP broker behind the WebSocket relay. While it is down the browsers'
WebSocket sessions are closed (the frontend keeps reconnecting) and no notification arrives
in real time. Nothing is lost: notifications are stored in the database and show up on the
next page load. The rest of the application works.

1. `docker ps --filter name=unijourney-rabbitmq` and `docker logs unijourney-rabbitmq`.
2. Management UI http://localhost/observability/rabbitmq/ (admins; System → Message broker in the app): connections (one per open browser session plus one
   "system" connection per backend instance), memory and disk alarms.
3. Backend logs: `StompBrokerRelayMessageHandler` reports `BrokerAvailabilityEvent[available=false]`
   and reconnects every few seconds by itself. A TLS problem shows up there as an
   `SSLHandshakeException`: "PKIX path validation failed" = the certificate is not from the dev
   CA, "No subject alternative names matching" = the host name (`RABBITMQ_HOST`) is not in it;
   "BOOT FAILED ... keyfile invalid" in RabbitMQ's own log = `docker/tls/rabbitmq.key` missing
   (run `docker/tls/new-dev-certs.ps1`).
4. Check the TLS listener from the host:
   `openssl s_client -connect localhost:61614 -CAfile docker/tls/ca.crt -verify_hostname localhost`
   must end with `Verify return code: 0 (ok)` and `TLSv1.3`.

## tls-expiry

**Rule:** a certificate of a TLS endpoint expires in less than 21 days, for 1 hour (warning).
One alert per endpoint (`instance` label). Source: blackbox_exporter (`docker/observability/blackbox.yml`,
job `tls-certificates`), which opens a TLS connection to each endpoint and reads the earliest
`notAfter` of the chain it receives.

The local certificates live 180 days and `docker/tls/new-dev-certs.ps1` renews any that has less
than 30 days left, so in development this alert means the script has not been run for months.

1. Which certificate: the `instance` label (e.g. `rabbitmq:61614`), or Prometheus
   `(probe_ssl_earliest_cert_expiry - time()) / 86400` for the days left of every endpoint.
2. Renew: `.\docker\tls\new-dev-certs.ps1` (only the expiring ones; `-Force` for all).
3. Reload the services that do not reload by themselves: the backend reloads its certificate on its
   own (`reload-on-update`); for the containers
   `docker compose -f docker/compose.yaml up -d --force-recreate --no-deps <service>`
   (for RabbitMQ also `rabbitmq-secrets`; never Vault without `--no-deps`: it comes back sealed).
4. The CA itself (`$HOME\.unijourney\pki\ca.crt`) lasts until 2036; when its turn comes every
   leaf certificate must be issued again.

In production the certificates come from an ACME CA (`docs/https.md`): the alert then means that
the automatic renewal has failed for three weeks.

## Service level objectives

*Error budget burning (fast)*: [error-budget.md](error-budget.md).

## outbox-lag

**Rule:** the oldest unsent outbox message is older than 300 seconds for 5 minutes (warning).

Domain events are not reaching Kafka, so e-mails and WebSocket notifications are late.

1. Is Kafka up? `docker ps --filter name=unijourney-kafka`, Kafka UI.
2. Backend logs for `OutboxRelay` / `KafkaOutboxMessageSender` errors.
3. Events are not lost: once Kafka is back the relay sends them in order.

## outbox-failed

**Rule:** at least one outbox message in status `FAILED` (warning).

A message gave up after every retry. It will not be sent again by itself.

1. `SELECT id, event_type, retry_count, error_message FROM events.outbox_message WHERE status = 'FAILED';`
2. Fix the cause (usually a payload the consumer cannot read), then set the row back to `PENDING` with `next_attempt_at = now()`
   to have it sent again.

## kafka-dead-letters

**Rule:** at least one record reached `unijourney.domain-events.dlt` in the last 15 minutes (warning),
counted by `KafkaDeadLetterListener` (`unijourney_kafka_dead_letters_total{event_type}`).

A consumer failed on the event at every retry (5, from 1 s up to 30 s), or the record was not a
domain event at all (no `eventType` header or no event id key: sent to the DLT without retries).
Its handlers did not run, so e.g. a notification was never created.

1. Backend logs: `Domain event dead-lettered` gives event type, id, original offset and exception.
2. Kafka UI, topic `unijourney.domain-events.dlt`: the record with its `kafka_dlt-*` headers.
3. Fix the cause and deploy, then replay with the broker's own identity (Kafka UI is read-only, and no
   other identity may write but the backend's, [kafka-ha](kafka-ha.md#who-may-do-what)). One line on
   standard input, `eventType:<type>`, a tab, the event id, a tab, the value as shown by Kafka UI:

   ```powershell
   docker exec -it unijourney-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --command-config /etc/kafka/client-ssl.properties --topic unijourney.domain-events --reader-property parse.headers=true --reader-property parse.key=true
   ```

   Replaying is safe: the inbox runs each handler once per
   event id, so handlers that had already succeeded are skipped.

## audit-write-failures

**Rule:** at least one audit record could not be written in the last 15 minutes (critical), from
`unijourney_audit_write_failures_total` (`MeteredAuditTrail`).

The action itself went through (or was refused) as usual: the application prefers to go on without
the record. What is missing is the trace of who did it.

1. Backend logs: `Audit record not written for ...` names the action, with the exception.
2. Postgres down or full: see [disk-space](#disk-space) and the health of `unijourney-postgres`.
3. `permission denied for table audit_event`: the rights of the audit trail were changed by hand.
   `start.ps1` puts them back (`docker/postgres/init/02-audit-owner.sql`).
4. Note the gap (from, to, actions in the log): the log lines are the only trace of those actions, and
   Loki keeps them for less time than the audit trail.

## notification-failed

**Rule:** the number of notification deliveries in status `FAILED` grew in the last 15 minutes
(warning), from `unijourney_notification_deliveries{status="FAILED"}`.

An e-mail or WebSocket delivery failed 5 times, one minute apart. The in-app notification exists;
the e-mail did not leave.

1. `SELECT id, channel, recipient_email, last_attempt_at, last_error FROM communication.notification_delivery WHERE status = 'FAILED' ORDER BY last_attempt_at DESC;`
2. SMTP down or credentials rotated: check the mail server and `secret/uni-journey/mail` in Vault.
3. Once fixed, set the rows back to `PENDING` with `next_attempt_at = now()` to have them sent again.

## client-errors

**Rule:** more than 20 browser errors in 10 minutes (warning), from `POST /api/v1/client-errors`.

Usually a frontend release with a bug, or an API change the frontend does not expect.

1. Backend logs for `ClientErrorController`: message, URL and user agent of each report.
2. If it started with a release, roll the frontend image back to the previous tag.

## heap

**Rule:** JVM heap above 90% of its maximum for 10 minutes (warning).

1. Grafana dashboard *Observability*: does the heap drop after each GC (high but healthy load)
   or keep growing (leak)?
2. A leak: take a heap dump (`jcmd <pid> GC.heap_dump /tmp/heap.hprof`) before restarting.

## db-pool

**Rule:** requests waiting for a database connection (`hikaricp_connections_pending > 0`) for
5 minutes (warning).

1. Slow queries: `SELECT pid, now() - query_start AS running, query FROM pg_stat_activity
   WHERE state <> 'idle' ORDER BY running DESC;`
2. Locks held by long transactions (same view, `wait_event_type = 'Lock'`).
3. Vault credential rotation: look for `VaultDatabaseCredentialsRotator` errors in the logs.

## observability-down

**Rule:** `up{job=~"loki|alloy|tempo|grafana"} < 1` for 5 minutes (warning), one alert per component.

The application may be fine, but part of the monitoring is blind: without Alloy or Loki the log
panels stay empty (which looks like "no errors"), without Tempo there are no traces and no
service map.

1. `docker ps -a --filter name=unijourney-` : is the container running, restarting, or stopped
   with an exit code?
2. `docker logs --tail 50 unijourney-<loki|alloy|tempo|grafana>`: a configuration error after an
   edit, or out of memory (`docker inspect -f '{{.State.OOMKilled}}' unijourney-<name>`).
3. Alloy's own view of its pipeline: http://localhost/observability/alloy/ (red components).

## logs-not-shipped

**Rule:** Alloy sent no log line to Loki in the last 10 minutes, for 10 minutes (warning).
No data (Alloy not scraped) also fires it.

1. Check [observability-down](#observability-down) first: Alloy or Loki may simply be stopped.
2. Alloy UI > `loki.source.docker.containers`: errors reaching `docker-socket-proxy`?
3. `docker logs unijourney-loki`: does Loki refuse the pushes (rate limits, out-of-order lines)?

## logs-dropped

**Rule:** Alloy dropped log lines in the last 10 minutes (warning).

Alloy retries a failed push for a while, then gives up: those lines are lost for good.

1. `docker logs unijourney-alloy | Select-String "error"`: the reason Loki gave (e.g. `429` rate
   limit, `400` line too long or too old).
2. Loki stopped for a long time: the lines written meanwhile are gone; nothing to recover.

## backup-stale

**Rules:** `uj-backup-postgres-stale`, `uj-backup-vault-stale` and `uj-backup-pgbackrest-stale`:
no `backup: done` line from `unijourney-postgres-backup` / `unijourney-vault-backup`, or no
`pgbackrest: done` from `unijourney-pgbackrest`, in Loki for 26 hours, for 10 minutes (critical). No data fires them too: these are dead man's switches, silence is the failure.

Both jobs run once at start and then every 24 hours, so a healthy stack always has one line in the
window. Users notice nothing, which is exactly why it matters: the next restore would lose more
than the RPO in [backup-and-restore.md](backup-and-restore.md#objectives).

1. `docker ps -a --filter name=backup`: is the container running? A stopped stack (PC off for more
   than a day) fires the alert too, and the first run after `start.ps1` clears it.
2. `docker logs unijourney-postgres-backup` (or `unijourney-vault-backup`): a `backup: FAILED` line
   and the error before it (Postgres not reachable, certificate refused, Vault token expired, disk
   full).
3. No log lines at all but the container is up: check [logs-not-shipped](#logs-not-shipped), the
   backup may be fine and only its log missing. `Get-ChildItem .\backups\postgres` shows the newest
   dump either way.
4. Once fixed, run one by hand instead of waiting a day: `docker restart unijourney-postgres-backup`
   (the job backs up at start); for pgBackRest
   `docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh --type=diff backup`.

## wal-archive-failing

**Rule:** `uj-wal-archive-failing`: `archive command failed` in the `unijourney-postgres` log in the
last 15 minutes, for 15 minutes (critical).

Postgres hands every finished WAL segment to `pgbackrest archive-push` and retries every minute
until it succeeds. While it fails, point-in-time recovery stops at the last archived segment, and
the segments wait in `pg_wal`: past `archive-push-queue-max` (1 GiB, `pgbackrest.conf`)
pgBackRest drops them to keep the database up, and the PITR chain is broken until the next full.

1. `docker logs unijourney-postgres --since 30m | Select-String -Context 0,3 "archive"`: the
   pgBackRest error after `archive command failed` (repository not writable, disk full, stanza
   missing).
2. `docker exec unijourney-pgbackrest sh /usr/local/bin/pgbackrest.sh check`: end-to-end test;
   a missing stanza is created again by `docker restart unijourney-pgbackrest`.
3. Once it works, `select last_archived_wal, last_failed_wal from pg_stat_archiver;` shows the
   archive catching up, then take a full backup (backup-and-restore.md, PITR section) if WAL was
   dropped.

## backup-failed

**Rule:** `uj-backup-failed`: a `backup: FAILED`, `pgbackrest: FAILED` or `offsite: FAILED` line from
a backup container in the last 2 hours (warning). The jobs retry on their own (pgBackRest every
hour, the others after 10 minutes): the alert says one round was lost and why to look.

1. `docker logs <container> --since 3h | Select-String -Context 5,0 FAILED`: the error before the line.
2. `pgbackrest: FAILED (... on repo2)` or `offsite: FAILED`: the off-site side. Is it up?
   `docker ps --filter name=garage --filter name=s3-tls`; the certificate `s3` expired
   (`uj-tls-expiry`)? A wrong S3 key or passphrase after a Vault restore: run
   `.\docker\backup\setup-offsite.ps1` again (idempotent).
3. `pgbackrest: FAILED (check ...)`: WAL does not reach a repository; see
   [wal-archive-failing](#wal-archive-failing).

## disk-space

**Rule:** `uj-disk-space`: a real disk of the Docker host (more than 1 GB) is more than 85% full,
for 15 minutes (warning). Source: cAdvisor's root cgroup (`id="/"`), one alert per device.

When it fills up, Postgres stops writing (and with WAL archiving on, the WAL waiting for the
archive grows), Loki and Prometheus drop data, and Docker cannot pull or build.

1. What grows: `docker system df -v` (images, volumes, build cache); the biggest volumes are
   usually `observability_loki_data`, `prometheus_data`, `postgres_pgbackrest_repo`.
2. WAL piling up in `pg_wal`? See [wal-archive-failing](#wal-archive-failing): an archive that
   fails keeps every segment.
3. Free space safely: `.\maintenance\docker\docker-disk-report.ps1` (read-only) first, then
   `docker-cleanup.ps1`. Never delete a backup volume to make room.

On Docker Desktop the device is the virtual disk of its VM, not `C:`. With the WSL 2 backend it is
1 TB and has no limit to set, so it can fill `C:` while this alert still sees room: `start.ps1` warns when
the file passes 50 GB (`maintenance/docker/README.md`).
