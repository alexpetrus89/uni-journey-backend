# Error budget runbook

What the application promises to its users, how much of the promise is left, and what to do when it runs
out. The figures are computed in `docker/observability/rules/slo.yml` and shown in Grafana, dashboard
*UniJourney - Service level objectives*.

| `slo` | Promise, over the last 28 days |
|---|---|
| `availability` | 99.5% of the probes through nginx get an answer |
| `correctness` | 99.5% of the requests do not end in a server error (5xx) |
| `latency-read` | 95% of the GET requests of the API end within 300 ms |
| `latency-write` | 95% of the POST, PUT, PATCH and DELETE requests end within 1 s |
| `freshness` | 99% of the time no domain event has waited more than 60 s in the outbox |

The **error budget** is what the promise allows to go wrong: 0.5% of the requests for `correctness`. The
**burn rate** says how fast it is being spent: at 1 it lasts exactly 28 days, at 14.4 two days.

Where the thresholds come from: 300 ms and 1 s are what a person perceives as quick and as acceptable. The
load tests of December 2026 (GitHub runners, 2 CPUs for the backend) confirm that they are within reach: at
50 requests/s, the expected peak, 95% of the reads end within 15 ms and of the writes within 90 ms, and the
objectives hold up to 200-300 requests/s, depending on the runner. They are not lowered to match: a slower machine, or a page with more data,
would then raise alarms that no user notices.

## Policy

| Budget left | What we do |
|---|---|
| More than 50% | Normal work |
| 0 to 50% | A risky release (migration, new dependency, infrastructure) is load-tested first |
| Spent | Only fixes and work on reliability, until the figure is positive again |

- A budget that is never touched is a sign too: the objective is too easy, or we are too careful.
- An objective that is wrong gets changed in a pull request that says why, never during an incident.
- On a developer's machine the figures describe that machine (stopped, suspended, restarted), not the
  application: the policy is for a real environment. Look at *Days of history* and *Requests* first.

## fast-burn

**Rule:** burn rate above 14.4 over the last hour and the last 5 minutes, or above 6 over 6 hours and
30 minutes, with at least 50 requests in the long window (critical). One alert per objective (`slo` label).
Users are noticing now. It stops by itself 5 to 30 minutes after the problem does, because of the short windows.

1. Did a dependency alert fire at the same time ([redis-down](alerts.md#redis-down),
   [db-pool](alerts.md#db-pool), [heap](alerts.md#heap))? Start there.
2. What changed in the last hour? If a release did, going back is quicker than understanding.
3. By objective:
   - `correctness`: panel *Server errors* tells which endpoints. `UNKNOWN` means that the request ended
     before reaching a controller: refused for [overload](#overload) if the panel *Requests refused for
     overload* shows it too, otherwise usually because Redis (sessions) is unreachable. Then Grafana >
     Explore > Loki, level `ERROR`: the `traceId` of a line opens the request in Tempo.
   - `latency-read`, `latency-write`: panel *Slowest pages*, then a slow trace in Tempo to see which step
     takes the time (query, Redis, e-mail). Every page slow together = a shared resource: database
     connections, CPU, memory.
   - `freshness`: [outbox-lag](alerts.md#outbox-lag).
4. Afterwards, write down what happened, how much budget it cost, and what would have prevented it.

`availability` sends no alert: on a developer's machine the backend is stopped on purpose, and
[backend-down](alerts.md#backend-down) covers the rest. In production remove the filter in `grafana-alerting.yml`.

## Overload

The backend works on a limited number of requests at the same time (`app.overload.*`, `OverloadFilter`) and
answers 503 to the next ones at once, with `Retry-After`. The users who get in keep their usual times; the
others see "Service temporarily unavailable" or, on a page that only reads, wait a few seconds. Sign-ins have a
smaller limit of their own (`limit="sign-ins"`), so that a crowd at the door does not slow down who is inside.

1. Who sends the requests? Many addresses at the same moment (the bookings open): it is real demand.
   A few addresses: nginx's limits for each address (429) should have stopped them, look at its log.
2. Is the backend slower than usual, with the same traffic? Then the limit is a symptom: every request stays
   inside longer. Look for the slow resource as for `latency-read`.
3. Real demand that comes back: more CPU, or a second instance ([multiple instances](multiple-instances.md)).
   Raising the limits alone (`MAX_CONCURRENT_REQUESTS`, `MAX_CONCURRENT_SIGN_INS`) lengthens the queue for
   the CPU and the database connections, not the number of requests served: prove a new value with
   `.\maintenance\load\load-test.ps1 -Scenario overload`.

## slow-burn

**Rule:** burn rate above 1 over the last 3 days and the last 6 hours, with at least 50 requests
and 3 days of history in Prometheus (warning).

Nothing is broken, but at this pace the promise will not be kept. Plan the work, no need to drop everything:

1. Dashboard, last 7 days: did it start on a precise day (a release), or grow slowly (data, traffic)?
2. Same steps as above, by objective.
