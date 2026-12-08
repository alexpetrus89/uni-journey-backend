#!/bin/sh
# Starts a Sentinel. Its configuration is copied from the Vault-rendered template only on the
# first start: afterwards Sentinel owns /data/sentinel.conf (it records there the current primary,
# the replicas, the other sentinels and the failover epoch), and resetting it would make it watch
# a node that may no longer be the primary.
#   PRIMARY_HOST  IP of the node to watch as primary on the very first start
set -eu

if [ ! -f /data/sentinel.conf ]; then
    sed "s/__PRIMARY__/${PRIMARY_HOST}/" /config/sentinel.conf > /data/sentinel.conf
fi

# redis-server --sentinel = Sentinel mode; the image's entrypoint drops root first.
exec docker-entrypoint.sh redis-server /data/sentinel.conf --sentinel
