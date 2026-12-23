#!/bin/sh
# Starts a Redis node from the configuration rendered by Vault (/config/redis.conf).
#
# The rendered file is copied at every start, so rotated passwords are picked up. The only state
# kept from the previous run is the node's role: Sentinel turns nodes into replicas (or back into
# the primary) by rewriting "replicaof" in /data/redis.conf, and that must survive a restart.
#   REPLICA_OF  IP of the primary to follow on the very first start (empty = start as primary)
#
# TLS only (TLS 1.3, no plain port): clients, replication and sentinels. The options are given on
# the command line, so the repository decides the transport whatever the files in /data say.
set -eu

role=""
if [ -f /data/redis.conf ]; then
    role=$(grep -E '^replicaof ' /data/redis.conf || true)
elif [ -n "${REPLICA_OF:-}" ]; then
    role="replicaof ${REPLICA_OF} 6379"
fi

cp /config/redis.conf /data/redis.conf
if [ -n "$role" ]; then
    echo "$role" >> /data/redis.conf
fi

# A bind mount cannot carry owner and mode: the key gets them here, readable by redis alone.
install -d -o redis -g redis -m 700 /run/redis-tls
install -o redis -g redis -m 600 /tls/tls.key /run/redis-tls/tls.key

# The image's entrypoint fixes /data ownership and drops root before starting redis-server.
exec docker-entrypoint.sh redis-server /data/redis.conf \
    --port 0 --tls-port 6379 --tls-protocols TLSv1.3 \
    --tls-cert-file /tls/tls.crt --tls-key-file /run/redis-tls/tls.key --tls-ca-cert-file /tls/ca.crt \
    --tls-auth-clients no --tls-replication yes