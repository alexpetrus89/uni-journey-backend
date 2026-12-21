#!/bin/sh
# Starts a Sentinel. Its configuration is copied from the Vault-rendered template only on the
# first start: afterwards Sentinel owns /data/sentinel.conf (it records there the current primary,
# the replicas, the other sentinels and the failover epoch), and resetting it would make it watch
# a node that may no longer be the primary.
#   PRIMARY_HOST  IP of the node to watch as primary on the very first start
#
# TLS only (TLS 1.3, no plain port), towards clients, nodes and the other sentinels. The options
# are given on the command line: /data/sentinel.conf, written before TLS, is not touched.
set -eu

if [ ! -f /data/sentinel.conf ]; then
    sed "s/__PRIMARY__/${PRIMARY_HOST}/" /config/sentinel.conf > /data/sentinel.conf
else
    # The secrets, unlike the state, come from Vault at every start: a rotated password must reach
    # the sentinels too. Drop the stored ones (Sentinel keeps its own password as a hash on a
    # "user default" line) and append the rendered ones, after "sentinel monitor" as they must be.
    secrets='^(requirepass|user default|sentinel (sentinel-pass|auth-user|auth-pass)) '
    grep -vE "$secrets" /data/sentinel.conf > /data/sentinel.conf.new || true
    grep -E "$secrets" /config/sentinel.conf >> /data/sentinel.conf.new
    mv /data/sentinel.conf.new /data/sentinel.conf
fi

# A bind mount cannot carry owner and mode: the key gets them here, readable by redis alone.
install -d -o redis -g redis -m 700 /run/redis-tls
install -o redis -g redis -m 600 /tls/tls.key /run/redis-tls/tls.key

# redis-server --sentinel = Sentinel mode; the image's entrypoint drops root first.
exec docker-entrypoint.sh redis-server /data/sentinel.conf --sentinel \
    --port 0 --tls-port 26379 --tls-protocols TLSv1.3 \
    --tls-cert-file /tls/tls.crt --tls-key-file /run/redis-tls/tls.key --tls-ca-cert-file /tls/ca.crt \
    --tls-auth-clients no --tls-replication yes