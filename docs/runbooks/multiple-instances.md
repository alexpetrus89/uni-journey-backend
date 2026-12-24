# Running more than one backend instance

Everything an instance shares with the others lives outside the process:

| State | Where | How the instances share it |
|---|---|---|
| HTTP sessions, sign-in IP limit, cache | Redis (primary + 2 replicas, Sentinel) | any instance can serve any request |
| Nightly jobs | ShedLock (`public.shedlock`) | one instance per run |
| Outbox, notification deliveries | Postgres, `FOR UPDATE SKIP LOCKED` | each row claimed by one instance |
| Domain events | Kafka consumer group | partitions split across instances; the inbox drops duplicates |
| WebSocket (STOMP) | RabbitMQ, through Spring's broker relay | below |

## WebSocket across instances

A browser keeps its WebSocket open on one instance, but the notification worker that delivers
to it may run on another one. With `app.websocket.broker=relay` (the default):

1. each browser session gets its own STOMP connection from its instance to RabbitMQ, and
   subscribes there to `/topic/<event>-user<sessionId>`;
2. any instance sends with `convertAndSendToUser(...)`: Spring resolves the user's sessions and
   publishes to those destinations on RabbitMQ, which pushes the frame to the right connection;
3. every instance broadcasts its connected users on `/topic/simp-user-registry` every ~10 s,
   so `SimpUserRegistry.getUser(...)` (Spring's `MultiServerUserRegistry`) sees the users of all
   instances. A user no instance knows yet goes to `/topic/unresolved-user-destination`, where
   every instance tries to deliver it locally.

Every STOMP connection is TLS 1.3 (port 61614, SSL bundle `rabbitmq` of profile `tls`): each
instance checks RabbitMQ's certificate against the dev CA and its name, so a second instance needs
`docker/tls/ca.crt` like the first.

`app.websocket.broker=simple` (env `WEBSOCKET_BROKER=simple`) keeps Spring's in-memory broker:
correct for exactly one instance (the e2e workflow uses it).

## Two instances on the host

1. Start the stack as usual (`.\start.ps1`), which runs instance 1 on 8081 (management 8082).
2. Start instance 2 in another terminal, on other ports:

   ```powershell
   $env:SERVER_PORT = "8083"; $env:MANAGEMENT_PORT = "8084"; .\mvnw.cmd spring-boot:run
   ```

3. Put both behind nginx, in `docker/nginx/nginx.conf`, then
   `docker compose -f docker/compose.yaml restart nginx`:

   ```nginx
   upstream backend {
       server host.docker.internal:8081;
       server host.docker.internal:8083;
   }
   ```

   Round robin is enough: sessions are in Redis and a WebSocket stays on the instance that
   accepted it. A stopped instance is skipped after a failed connection (`proxy_next_upstream`).
4. Prometheus: add `host.docker.internal:8084` to the `spring-boot-actuator` job in
   `docker/observability/prometheus.yml`.
5. Kafka splits a topic by partition: with fewer partitions than instances, some instances
   consume nothing (still correct, just not balanced).

To check the WebSocket path: RabbitMQ UI http://localhost/observability/rabbitmq/ (admins; System → Message broker in the app) > Connections shows one
connection per open browser tab plus one "system" connection per instance.
