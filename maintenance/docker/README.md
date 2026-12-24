# Docker maintenance (Docker Desktop on Windows)

Scripts to keep the local stack's disk usage in check. Run them from the backend root, in
PowerShell 7.

| Script | What it does | Changes anything? |
|--------|--------------|-------------------|
| `docker-disk-report.ps1` | Size of the virtual disk (`docker_data.vhdx`), what Docker really uses, the churn between the two, the largest volumes, and with `-Loki` who sends the most logs to Loki | No |

```powershell
.\maintenance\docker\docker-disk-report.ps1            # disk, usage, churn, top 10 volumes
.\maintenance\docker\docker-disk-report.ps1 -Loki      # + Loki's top streams of the last 24 h
.\maintenance\docker\docker-disk-report.ps1 -Loki -Hours 6 -Top 20
```

## Why the virtual disk only grows

Docker Desktop (WSL 2 backend) stores images, containers and volumes in one virtual disk,
`%LOCALAPPDATA%\Docker\wsl\disk\docker_data.vhdx`. It is a *dynamically expanding* disk: the file
grows when Linux writes a block it never used before, and does not shrink when Linux deletes
files. The freed blocks stay inside the file and are reused, but Windows does not get them back.

So the size of the `.vhdx` is the **peak** of everything ever written, not what is stored now. A
service that writes and deletes a lot (log compaction, time-series blocks, images pulled and
removed) inflates the file even if its own volume stays small: that difference is the *churn*
the report estimates.

Two consequences:

1. **Fix the source first.** Compacting a disk that keeps churning only buys time.
   Example (December 2026): Loki stored the backend's log file again and again, about 17 GB a day,
   because Alloy gave each re-read line a new timestamp. Fixed in `docker/observability/alloy-config.alloy`
   (`stage.timestamp`), Loki retention 72 h, Prometheus 3 days / 2 GB.
2. **Then compact once** to give the space back: with Docker Desktop stopped and `wsl --shutdown`,
   the `.vhdx` is compacted with `Optimize-VHD -Mode Full` (Hyper-V module) or `diskpart`
   (`select vdisk file=...`, `attach vdisk readonly`, `compact vdisk`, `detach vdisk`).
   Compaction only removes blocks that are free inside Linux: delete what is not needed first.
