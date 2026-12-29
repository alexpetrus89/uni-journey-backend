# Load tests

They answer two questions: do the service level objectives (`docs/runbooks/error-budget.md`) hold under
load, and is every booking confirmed to a student really in the database.

```powershell
.\maintenance\load\load-test.ps1                      # smoke
.\maintenance\load\load-test.ps1 -Scenario expected
```

One command builds the backend, starts a throwaway stack (`compose.yaml`), adds 5,000 students
(`students.sql`), runs k6 (`student-journey.js`) and removes everything, results excepted. It needs
Docker and about 4 GB of memory (`capacity` and `overload` up to 7). The address under test is written in the k6 script and exists only in
that stack, so the local stack cannot be hit by mistake.

## Scenarios

| Scenario | Load, after a minute of warm-up | Question | Where |
|---|---|---|---|
| `smoke` | 1 request/s for 1 minute | Do the script and the stack work? | PC, and CI when the kit or the schema changes |
| `expected` | 10 requests/s for 10 minutes | Do the objectives hold on a normal day? | CI, every week |
| `opening` | from 5 to 50 requests/s in 30 s, then 5 minutes | Do they hold when the bookings open? | CI, by hand |
| `capacity` | steps of 2 minutes: 50, 100, 150 ... 600 requests/s | How much does it take, and what gives in first? | CI, by hand |
| `overload` | steps of 2 minutes: 150, 200, 300, 600 requests/s | Past the capacity, does it refuse the excess and go on serving? | CI, by hand |
| `endurance` | 10 requests/s for 60 minutes | Do memory and connections stay level? | CI, by hand |
| `classroom` | 30 students behind one address, within 30 s, through nginx; 10 mistype the password once | How many are refused (429)? | CI, by hand |

50 requests/s is an estimate: 1,000 of 5,000 students arrive in the first 5 minutes and send 15
requests each. By hand: *Actions > Load test > Run workflow*.

On a PC run `smoke` only: a laptop that is suspended, or busy with something else, gives figures that
cannot be compared.

## How the load is made

- **Open model.** Students arrive at a given pace, whatever the backend does. With a fixed number of
  users who each wait for the answer (closed model), a slow backend would receive fewer requests, and the
  test would hide the problem it looks for.
- **A journey, not a URL.** Each student opens the first page, signs in, reads plan, booklet and
  appeals, books one and checks: 15 requests with pauses of 1 to 3 seconds. Sign-in is part of the load,
  because BCrypt is slow on purpose.
- **Realistic amounts of data**, the same at every run: choices are hashes, not random numbers.
- **Fixed CPU quotas** (`compose.yaml`), k6 included, so the generator does not take CPU from the backend.
- **Straight to the backend.** nginx allows one address 20 requests/s: from a single k6 the test would
  measure that limit.

## Capacity

The capacity is the last step in a row where every objective holds and at least 90% of the load was sent.
It is not the highest number of requests answered: past that point the answers still come, but late. The
first 45 seconds of each step are not counted, because the students of the previous one are still there.

One run on a shared runner is not enough: run it three times and take the median. `queries.txt` lists the
queries that cost the database most, with the number of calls: a query called many more times than there
were requests is one query per row, and belongs in a single one.

| Measured in December 2026 | Requests/s | What gives in first |
|---|---|---|
| Before | 150, 150, 250 | Postgres CPU: one query for each course and professor, no index by register |
| After | 300, 250, 300, 200 | Backend CPU: 6 to 9 ms for each request, 2 CPUs |

The runners differ in speed: in the run that stopped at 200 every request cost 40% more CPU, in Postgres too.
Compare the CPU at 50 and 100 requests/s before blaming the code.

## Overload

A system without a limit collapses past its capacity: every request that enters takes a share of the CPU and
a place in the queue for a database connection, all of them get slower, and the work ends in answers that
arrive too late or are errors. Queueing theory says why: near full use the waiting time grows without bound,
and by Little's law (requests in progress = arrivals per second x time inside) so does the crowd inside. The
remedy is to close the door in time (*load shedding*): `OverloadFilter` lets in 40 requests at once, 8 of
them sign-ins, and refuses the others immediately with a 503 and `Retry-After`.

One run each on the same machine, December 2026, at 600 requests/s, more than twice the capacity:

| Limit: requests / sign-ins | Served per second | Reads served, p95 | Writes served, p95 | Refused or failed |
|---|---|---|---|---|
| none | 141 | 5,796 ms | 16,414 ms | 35% |
| **40 / 8** | 285 | 263 ms | 414 ms | 22% |
| 20 / 4 | 263 | 150 ms | 222 ms | 26% |

40 and 8 serve the most, still well within the objectives. The lower limits are quicker but turn away more
people than needed, already at 300 requests/s (2.3% against 1.4%). One run each: differences of a few percent mean nothing,
the one with "none" does.

- *Served* leaves the 5xx out. The times are those of the good answers: a refusal is quick and would flatter them.
- *Asked* is higher than *sent*, because a student who cannot sign in goes away, and so do their other 12 requests.
- The scenario fails when the last step serves less than 80% of the best one, or its reads take more than 1 s.
- Other values: set `MAX_CONCURRENT_REQUESTS` and `MAX_CONCURRENT_SIGN_INS` before the script. On a machine with
  more CPUs both may grow with them.

## Reading the result

The table is printed, added to the CI summary and saved in `target/load/<time>-<scenario>/` with k6's
figures (`summary.json`, `k6.log`), the most expensive queries (`queries.txt`) and the backend's log.

| Message | Meaning |
|---|---|
| `http_req_duration{...} p(95)<...` | A latency objective is missed. Look for the resource that is full in the rows below |
| `server_errors` | More than 0.5% of the requests ended in a 5xx, or without an answer |
| `bookings: N confirmed, M saved` | Fewer saved: bookings were lost. More saved: students got an error, or no answer, for a booking that exists. `capacity` and `overload` go past the limit on purpose, so there it fails only if the extra ones are more than the attempts without a clear answer |
| `dropped_iterations` | k6 ran out of virtual users: the load was not sent and the figures are not valid |
| `too_many_requests` | nginx refused legitimate students (429): its limits for each address are too low |
| `refused_requests`, `checks` | The script asks for something the API does not accept (the lines `unexpected 4xx` say what): fix the script |

What limits the system, in the lower rows:

- *held back* close to 100% for a container: its CPU quota is the limit. If it is k6, the test is not valid.
- *Requests waiting for a connection* above 0 with all the connections in use: the pool is the limit, or
  the queries keep connections too long.
- *Heap that stays in use* climbing during `endurance`: a leak, or only garbage in the old generation, which
  is collected when it fills up. To tell them apart add `-XX:+PrintClassHistogram` to `JAVA_TOOL_OPTIONS`, run with
  `-Keep` and send `docker kill -s QUIT <backend>` at the start and at the end: each one forces a full collection and
  prints what is really alive. In December 2026 the hour went from 96 to 130 MB, but after a full collection
  the live objects were 99 MB before 37,000 requests and 95 MB after them: no leak.
- *Garbage collector pauses* above a few percent: the heap is too small.
- *Bookings refused for a concurrent one*: two students booked the same appeal at the same moment and
  one of them saw an error. It breaks no objective, because it is not a server error.

The scenario's thresholds are the objectives of `docker/observability/rules/slo.yml`: change them together.
