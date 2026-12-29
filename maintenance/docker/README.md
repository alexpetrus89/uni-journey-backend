# Docker maintenance (Docker Desktop on Windows)

Scripts to keep the local stack's disk usage in check. Run them from the backend root, in
PowerShell 7.

| Script | What it does | Changes anything? |
|--------|--------------|-------------------|
| `docker-disk-report.ps1` | Size of the virtual disk (`docker_data.vhdx`), what Docker really uses, the churn between the two, the largest volumes, and with `-Loki` who sends the most logs to Loki | No |
| `docker-cleanup.ps1` | Removes what Docker no longer needs (never the Compose stack or the k3d cluster, running or stopped), trims ext4, stops Docker Desktop and WSL, compacts the `.vhdx` and starts Docker again. Needs an elevated PowerShell 7 (Run as administrator) | Yes (except `-ReportOnly`) |

```powershell
.\maintenance\docker\docker-disk-report.ps1            # disk, usage, churn, top 10 volumes
.\maintenance\docker\docker-disk-report.ps1 -Loki      # + Loki's top streams of the last 24 h
.\maintenance\docker\docker-disk-report.ps1 -Loki -Hours 6 -Top 20

# elevated PowerShell 7 only:
.\maintenance\docker\docker-cleanup.ps1                 # safe prune + compaction
.\maintenance\docker\docker-cleanup.ps1 -ResetLoki      # + empty Loki's volume (log history lost)
```

`docker-cleanup.ps1` options that delete more: `-Aggressive` (every image not used by a container,
downloaded again later: with the stack or the cluster removed, all of its images),
`-PruneVolumes` (every volume no container refers to; after a `docker compose down` that includes the
database and its backups, so the script lists them and asks to type DELETE), `-ResetLoki`.

## When to run it

When `start.ps1` warns that the virtual disk is over 50 GB, and only after the report has shown why.
**Not on a schedule:** it stops Docker and WSL, so Vault comes back sealed and needs its keys, and a
disk that grows again is a fault to find, which a weekly cleanup would hide.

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
   (`stage.timestamp`), with Loki's retention at 72 h. Five days later the file was 19.1 GiB with
   16.3 GiB of data in it. Prometheus is bounded by size (35 days, at most 4 GB: the service level
   objectives need 28 days), and stores only the cAdvisor metrics in use.
2. **Then compact once** to give the space back (`docker-cleanup.ps1`): with Docker Desktop stopped
   and `wsl --shutdown`, the `.vhdx` is compacted with `Optimize-VHD -Mode Full` (Hyper-V module)
   or `diskpart` (`select vdisk file=...`, `attach vdisk readonly`, `compact vdisk`, `detach vdisk`).
   Compaction only removes blocks that are free inside Linux and trimmed: delete what is not needed
   first, then `fstrim` (the script does both).

With the WSL 2 backend Docker Desktop has no "Disk usage limit" setting: the disk may grow to 1 TB, and
the alert `uj-disk-space` compares with that, not with the free space on `C:`. Hence the check in
`start.ps1`.
