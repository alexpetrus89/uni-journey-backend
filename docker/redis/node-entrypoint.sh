#!/bin/sh
# Starts a Redis node from the configuration rendered by Vault (/config/redis.conf).
#
# The rendered file is copied at every start, so rotated passwords are picked up. The only state
# kept from the previous run is the node's role: Sentinel turns nodes into replicas (or back into
# the primary) by rewriting "replicaof" in /data/redis.conf, and that must survive a restart.
#   ANNOUNCE_HOST  name the other nodes and the sentinels use for this node (Compose service)
#   REPLICA_OF     primary to follow on the very first start (empty = start as primary)
set -eu

role=""
if [ -f /data/redis.conf ]; then
    role=$(grep -E '^replicaof ' /data/redis.conf || true)
elif [ -n "${REPLICA_OF:-}" ]; then
    role="replicaof ${REPLICA_OF} 6379"
fi

cp /config/redis.conf /data/redis.conf
echo "replica-announce-ip ${ANNOUNCE_HOST}" >> /data/redis.conf
if [ -n "$role" ]; then
    echo "$role" >> /data/redis.conf
fi

# The image's entrypoint fixes /data ownership and drops root before starting redis-server.
exec docker-entrypoint.sh redis-server /data/redis.conf
