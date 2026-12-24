#!/bin/sh
# RabbitMQ over TLS (HTTPS phase C5). Runs as root, like the image's own entrypoint, which then
# drops to the rabbitmq user (su-exec).
#
# The key is mounted from the host, where it is readable by its owner only (0600): on Linux the
# rabbitmq user cannot open it, on Docker Desktop it may show up readable by everyone. Either way a
# private copy is made on a tmpfs (memory, never written to disk), owned by rabbitmq, mode 0600.
set -eu
# the tmpfs directory itself (0700) must be the rabbitmq user's, or it cannot reach the file
chown rabbitmq:rabbitmq /run/rabbitmq-tls
install -m 0600 -o rabbitmq -g rabbitmq /tls/tls.key /run/rabbitmq-tls/tls.key
exec docker-entrypoint.sh rabbitmq-server
