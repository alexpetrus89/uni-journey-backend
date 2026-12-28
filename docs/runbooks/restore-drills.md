# Restore drills

A backup that was never restored is not a backup. This register is the evidence that restores are
tested regularly (GDPR art. 32(1)(c)-(d)) and shows whether the measured RTO is getting worse.
Objectives: [backup-and-restore.md](backup-and-restore.md#objectives).

## Schedule

| Drill | Command | How often |
|---|---|---|
| Logical dump | `.\docker\postgres\restore.ps1` | monthly |
| pgBackRest, local repository | `.\docker\postgres\pgbackrest\drill.ps1` | monthly |
| pgBackRest, off-site copy | `.\docker\postgres\pgbackrest\drill.ps1 -Repo 2` | quarterly |
| Vault snapshot | `.\docker\vault\drill.ps1` | quarterly |
| Offline copy (make it, then decrypt one file from it) | `.\docker\backup\offline-copy.ps1 -Destination E:\` | monthly |
| Game day: rebuild everything from the runbook alone | [disaster-recovery.md](disaster-recovery.md#game-day-once-a-year-and-after-a-big-change-to-the-stack) | yearly |
| Point-in-time recovery of the procedure | CI workflow *Backup drill* (`pitr-test.sh`) | every change to `docker/postgres/**` or `docker/backup/**`, and monthly |

The drill scripts print the line to add below. *Duration* is the machine time (restore + WAL
replay + checks); the real RTO adds the time to notice, decide and switch the backend over.

## Register

| Date | Drill | Repository | Restored to | Duration | Result | Notes |
|---|---|---|---|---|---|---|
| 2026-12-25 | pgBackRest drill.ps1 (cloud test, synthetic data) | repo1 | point in time before a `DROP TABLE` | 4 s | OK | 1000 rows back, timeline 2 |
| 2026-12-25 | pgBackRest drill.ps1 (cloud test, synthetic data) | repo2 (Garage, AES-256) | latest | 5 s | OK | repo1 not mounted |
| 2026-12-25 | pgBackRest drill.ps1 (laptop, dev data) | repo1 | latest (full 20261225-091633F + WAL to 0/13000148) | 24 s | OK | 40.5 MB restored in 11 s, WAL replay 1.5 s; 25 accounts, 568 courses |
| 2026-12-27 | pgBackRest drill.ps1 (laptop, dev data, first drill on PostgreSQL 18 after upgrade-major.ps1) | repo1 | latest (full 20261227-183242F + WAL to 0/A002E10) | 19 s | OK | 32.9 MB restored in 11 s, WAL replay 1 s; 25 accounts, 16 students, 568 courses, 78 audit records (newest written by the backend on 18) |
| 2026-12-28 | Vault drill.ps1 (cloud test, synthetic data): snapshot of 1.20.4 restored into 2.2.3 | file | latest | 19 s | OK | opens with the same unseal keys |
