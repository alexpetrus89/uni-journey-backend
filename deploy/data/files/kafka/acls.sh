#!/bin/sh
# Who may do what on Kafka (least privilege). The brokers know a client by the subject of its
# certificate (mutual TLS, docker/tls/new-dev-certs.ps1) and refuse whatever is not granted here:
#
#   CN=kafka          the brokers themselves: super.users in compose.yaml, no rule needed
#   CN=kafka-backend  the backend: its topics (create, write, read) and its consumer groups
#   CN=kafka-ui       Kafka UI: looks at everything, writes nothing
#
# Run by the one-shot service kafka-acls at every start, with the brokers' identity. Adding a rule
# that exists changes nothing; a rule taken out of this file must be removed by hand
# (kafka-acls.sh --remove, docs/runbooks/kafka-ha.md).
set -eu

allow() {
    principal="$1"
    shift
    /opt/kafka/bin/kafka-acls.sh --bootstrap-server "${KAFKA_BOOTSTRAP:-localhost:9092}" \
        --command-config /etc/kafka/client-ssl.properties --add --allow-principal "User:CN=$principal" "$@" > /dev/null
}

# names: KafkaTopics.java
allow kafka-backend --operation Create --operation Describe --operation Read --operation Write \
    --topic unijourney.domain-events --topic unijourney.domain-events.dlt
allow kafka-backend --operation Read \
    --group unijourney-domain-events-consumer --group unijourney-domain-events-dlt-consumer

allow kafka-ui --operation Describe --operation DescribeConfigs --cluster
allow kafka-ui --operation Describe --operation DescribeConfigs --topic '*'
allow kafka-ui --operation Read --topic unijourney. --resource-pattern-type prefixed
allow kafka-ui --operation Describe --group '*'

echo "kafka-acls: done"
