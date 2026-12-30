# Releasing while people work

A new version reaches the cluster at any hour, and nobody must notice: no request lost, no confirmed write missing, no
notification lost. This page explains how, and what a change of the database must respect. How a version gets
there: [the local Kubernetes cluster](kubernetes.md#staging).

## What happens to a pod

A **rolling update** starts a new pod, waits until it is ready, then stops an old one (`maxUnavailable: 0`, `maxSurge: 1`).
For a few seconds two versions answer together. The delicate moment is the end of the old one.

Kubernetes tells the pod "stop" and tells the rest of the cluster "do not send it anything any more" at the same moment, on
two separate paths. It is a distributed system: nobody can promise that the second message arrives first. A pod that stops at
once refuses requests already on their way.

| Second | The old pod |
|---|---|
| 0 | goes on answering for 5 seconds (`preStop: sleep`), while the cluster learns that it is leaving |
| 5 | gets the signal: accepts nothing new, ends the requests in progress (backend: Spring's graceful shutdown, up to 30 s; nginx: up to 15 s) |
| after | closes the live connections, leaves the Kafka group, gives the database user back to Vault |
| 60 (nginx: 30) | is stopped by force, if still there (`terminationGracePeriodSeconds`) |

The **live connections** (WebSocket) are the exception: one belongs to one pod and ends with it. What counts is that it comes
back by itself, and that nothing is lost. The browser reconnects after 5 seconds and asks for the list of notifications again:
the live message is only a faster copy of what is already in the database.

A subtler case is between nginx and the backend. An open connection that nginx keeps for the next request belongs to one pod, and
the cluster's "send it elsewhere" is valid for new connections only. If the pod closes it while a request is leaving, the request is lost, and
nginx does not repeat a write because it cannot know whether it was done. So nginx opens a connection for each request (`keepalive 0`):
about 3 ms more, with 300 requests a second too, and the case cannot happen. It was found by the check below, once in 3,239 requests, not by reasoning.

Measured on the development cluster, with about 18 requests a second:

| | Requests lost |
|---|---|
| nginx updated four times, before | at least 37: refused, or without an answer for 30 seconds |
| nginx updated three times, now | 0 of 1,185 |
| Backend updated once, before | 3 of 1,281 |
| Backend updated twice, now | 0 of 1,435 |
| Update, new frontend pods, way back to the previous version (the check below) | 0 of 2,704, 178 notifications of 178 |
| Each of them updated twice, under 300 small writes a second, now | 0 of 12,929 and 0 of 14,655 |

## Changing the database

The new version's migrations run at its start, **while the old one is still answering**. And the old one may have to come back.
So for a while two versions share one schema, and a change that breaks the old one is an outage even if the new one is perfect.
The way out is to make the change in two releases (*expand and contract*, or *parallel change*):

1. **Expand**: only add. The new version writes the old form and the new one.
2. **Contract**, in a later release: remove what no running version uses any more, and none you may go back to.

Renaming `description` to `notes`:

| Release | Migration | Code |
|---|---|---|
| 1 | adds the column `notes`, copies the values | writes both, reads `description` |
| 2 | copies the rows release 1's predecessor wrote in the meantime | writes both, reads `notes` |
| 3 | nothing | writes and reads `notes` only |
| 4 | drops `description` | |

It is slow on purpose. Often there is a cheaper answer: keep the column's name and change the name in the Java entity only.

| Safe in one release | Needs two |
|---|---|
| a new table, a new index | removing or renaming a table or a column |
| a new column that is nullable or has a default | a mandatory column without a default |
| removing a constraint | a new constraint: the old version may write rows it refuses |
| | changing a type |

`MigrationCompatibilityTest` stops the build when a new migration (from V30 on) holds a statement of the second column. When it is
the right moment, say why, in a comment just above the statement:

```sql
-- contract: nobody has read or written it since release 1.6 (V31), and we will not go back past it
alter table academic.examination_appeals drop column description;
```

### Locks

`ALTER TABLE` needs the table for itself, for a moment. If a transaction in progress holds the table, it waits, and PostgreSQL makes
everybody who comes later queue behind it, even who only reads: a migration of a millisecond stops the application for as long as
the slowest transaction. So each migration gives up after 3 seconds (`db/migration/beforeEachMigrate.sql`), nothing is left half
done, the pod starts over and tries again; the old one goes on answering.

A large table needs more care: `create index` blocks the writes until it ends (`create index concurrently`, in a migration of its
own, does not), and a constraint is added `not valid` first and validated afterwards.

## Not only the database

Whatever outlives a version may be read by another one. The same rule holds, add first and remove later:

| Where | What | How it breaks |
|---|---|---|
| Redis, sessions | the signed-in user, as a serialized Java object | a changed class cannot be read: everybody is signed out, or gets a 500 |
| Redis, cache | read models | a field that is missing or unknown |
| A column holding a name from a list (`people.admin_permissions`) | an enum | the old version does not know the new name: read it as text and leave out the unknown one, in a release *before* the new name |
| Kafka, outbox | events | the old version receives those of the new one, and the other way round |
| The browser | pages opened before the release | the old frontend calls the new API |

## The check

`deploy/release/check.sh` does it for real, on every pull request that touches the code (`release-check.yml`): installs the version
now in staging, makes people work (pages, sign-ins, bookings with their cancellation, live notifications), updates to the new version,
then goes back to the previous one **on the database the new one has changed**. It fails if one request fails, if a confirmed booking
is not there, or if a booking has no notification.

On a pull request that adds a migration, the last step is the proof that the previous version still works with it.
Its limit: it proves only what those people do. A column used by a page nobody opens there is up to the rule above.

## Choices

| Choice | Why | Not chosen |
|---|---|---|
| Rolling update | One more pod for a minute | Blue-green: two whole environments, and the database is shared anyway. Canary: with this traffic a few percent would be nobody |
| A pause before the signal | One line, no code, works for every program | Telling nginx and the backend to refuse first: the refused requests are the ones to avoid |
| A new connection to the backend for each request | Removes the race instead of making it rarer | Keeping them open and having a leaving backend announce it: code of ours, for 3 ms |
| Migrations at the backend's start | One version, one artifact: code and schema cannot be released apart | A separate job before the update: useful when a migration takes minutes |
| Forward only | A migration that undoes another would delete what people have written since | Flyway's undo scripts |
| Going back = the previous image on the new schema | Seconds, no restore | Restoring a backup: minutes, and the data written since are lost. It stays for damaged data ([backup and restore](backup-and-restore.md)) |

## When something is wrong

| Symptom | Cause and remedy |
|---|---|
| The new pod restarts, "canceling statement due to lock timeout" in its log | A long transaction holds the table. It tries again by itself; if it lasts, look for it in `pg_stat_activity` |
| "Detected applied migration not resolved locally" | A version older than the schema with a profile that does not accept it (`spring.flyway.ignore-migration-patterns`) |
| `release-check` fails only in its last step | The migration breaks the previous version: split it in two releases |
| "the updates took longer than the traffic" | A slow machine: `LOAD_SECONDS=240` |

Sources: Kubernetes, *Pod Lifecycle: Termination of Pods*; PostgreSQL 18, *Explicit Locking* and *ALTER TABLE*; D. Sato,
*Parallel Change* (martinfowler.com, 2014); P. Sadalage and S. Ambler, *Refactoring Databases* (2006).
