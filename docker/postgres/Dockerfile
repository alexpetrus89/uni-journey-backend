# Postgres with pgBackRest. One image for the database, whose archive_command pushes each WAL
# segment, and for the pgbackrest sidecar, which takes the backups: both sides must run the same
# pgBackRest version.
#
# Alpine's pgbackrest package depends on its own "postgresql" package (a whole second server), so
# it is installed only in a throwaway stage and just the binary is copied, plus the libraries it
# links (libpq is the image's own, in /usr/local/lib).
# Same tag in both stages (Dependabot bumps FROM lines, not ARGs).
FROM postgres:16.15-alpine AS pgbackrest
RUN apk add --no-cache pgbackrest

FROM postgres:16.15-alpine
COPY --from=pgbackrest /usr/bin/pgbackrest /usr/bin/pgbackrest
RUN apk add --no-cache libbz2 libssh2 libxml2 lz4-libs yaml zstd-libs \
    # owned by postgres so that the named volumes mounted here start with this owner
    && install -d -o postgres -g postgres -m 750 /var/lib/pgbackrest \
    && install -d -o postgres -g postgres -m 750 /var/spool/pgbackrest \
    && pgbackrest version
