#!/usr/bin/env bash
# Point-in-time recovery test of the backup chain (CI job backup-drill, or by hand on Linux/WSL).
# Proves the procedure, not the data: a throwaway Postgres built from the real image and the real
# pgbackrest.conf archives its WAL, takes a full backup, loses a table, and drill.ps1 must bring
# it back to the moment before the loss. Then a second drill replays every WAL: the table is gone.
# Needs docker and pwsh. IMAGE defaults to the image of docker/postgres/compose.yaml.
set -euo pipefail

IMAGE="${IMAGE:-unijourney/postgres:16-pgbackrest}"
here="$(cd "$(dirname "$0")" && pwd)"
run="pitr-test-$$"
repo="${run}-repo"

cleanup() {
  docker rm -f "$run" >/dev/null 2>&1 || true
  docker volume rm "$repo" "${run}-spool" "${run}-data" >/dev/null 2>&1 || true
}
trap cleanup EXIT

sql() { docker exec -u postgres "$run" psql -X -A -t -v ON_ERROR_STOP=1 -d uni_journey -c "$1"; }
pgbr() { docker exec -u postgres "$run" pgbackrest --stanza=uni_journey "$@"; }

echo "== live database (throwaway credentials, no network)"
docker run -d --name "$run" --network none \
  -e POSTGRES_PASSWORD=ci-only-password -e POSTGRES_DB=uni_journey \
  -v "$here/pgbackrest.conf:/etc/pgbackrest/pgbackrest.conf:ro" \
  -v "$repo:/var/lib/pgbackrest" -v "${run}-spool:/var/spool/pgbackrest" \
  -v "${run}-data:/var/lib/postgresql/data" \
  "$IMAGE" postgres -c archive_mode=on \
  -c "archive_command=pgbackrest --stanza=uni_journey archive-push %p" -c archive_timeout=60 >/dev/null
for _ in $(seq 60); do
  if docker logs "$run" 2>&1 | grep -q 'PostgreSQL init process complete' \
     && docker exec -u postgres "$run" pg_isready -q; then break; fi
  sleep 1
done
docker exec -u postgres "$run" pg_isready

echo "== stanza and full backup"
pgbr stanza-create
pgbr check
pgbr --type=full backup

echo "== data, the point in time, the mistake"
sql "create schema drill; create table drill.probe (id int primary key, note text)"
sql "insert into drill.probe select g, 'row ' || g from generate_series(1, 1000) g"
sql "select pg_switch_wal()" >/dev/null
sleep 2
target="$(sql "select to_char(now(), 'YYYY-MM-DD HH24:MI:SS.MSTZH')")"
sleep 2
sql "drop table drill.probe"
# the WAL that holds the drop reaches the repository (check switches and waits for the archive)
pgbr check
docker stop "$run" >/dev/null
echo "target: $target"

echo "== drill 1: point in time before the drop, the 1000 rows must be back"
pwsh -NoProfile -File "$here/drill.ps1" -Image "$IMAGE" -RepoVolume "$repo" -Target "$target" \
  -Assert "select count(*) = 1000 from drill.probe" -RecoveryTimeoutSeconds 300

echo "== drill 2: every archived WAL, the table must be gone"
pwsh -NoProfile -File "$here/drill.ps1" -Image "$IMAGE" -RepoVolume "$repo" \
  -Assert "select to_regclass('drill.probe') is null" -RecoveryTimeoutSeconds 300

echo "PITR test passed"
