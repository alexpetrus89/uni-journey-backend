#!/bin/sh
# Starts a Kafka node with TLS on every listener (HTTPS phase C4): clients, other brokers and the
# KRaft controllers. docker/kafka/compose.yaml mounts:
#   /tls/tls.crt, /tls/tls.key  the node's certificate and key (docker/tls/new-dev-certs.ps1, "kafka")
#   /tls/ca.crt                 the dev CA: brokers and controllers verify each other with it
#
# Kafka reads a PEM key store as ONE file holding the private key and its certificate chain. It is
# put together here, at every start (a renewed certificate is picked up by a restart), on the tmpfs
# /run/kafka-tls: readable by the kafka user alone, never written to a disk or to the container layer.
# A bind mount cannot carry owner and mode, and a key file is often readable by its owner only (0600
# on a Linux host): so this script starts as root, reads the key, and then drops to the image's
# unprivileged user (appuser, uid 1000) for good before Kafka starts. Dropping privileges needs none,
# so it works under no-new-privileges.
set -eu

umask 077
cat /tls/tls.key /tls/tls.crt > /run/kafka-tls/keystore.pem
chown appuser:appuser /run/kafka-tls/keystore.pem

# The image's own entrypoint and start script, as appuser: they turn the KAFKA_* variables into
# server.properties and start the node.
# BusyBox su run by root asks for no password; -p keeps the environment (the KAFKA_* variables).
# KAFKA_RUN: another program instead of the node (the one-shot kafka-acls), with the same identity.
exec su -p -s /bin/sh appuser -c "${KAFKA_RUN:-exec /__cacert_entrypoint.sh /etc/kafka/docker/run}"
