# Kafka: single node or 3-node cluster

Kafka carries the domain events from the outbox to their handlers. Locally it runs in one of two
topologies, chosen by `start.ps1`:

| | `.\start.ps1` | `.\start.ps1 -HA` |
|---|---|---|
| Nodes | `kafka` | `kafka`, `kafka-2`, `kafka-3` |
| Replication factor | 1 | 3 |
| `min.insync.replicas` | 1 | 2 |
| Survives | nothing | one node down, no data loss |
| Volumes | `kafka_kafka_data` | `kafka_ha_1_data`, `kafka_ha_2_data`, `kafka_ha_3_data` |
| Host ports | 29092 | 29092, 29093, 29094 |

```
                        acks=all: acknowledged once 2 of 3 replicas have it
 backend ──produce──▶ leader of the partition ──replication──▶ the two followers
                      (any node: each partition has its own leader)
 kafka ◀──KRaft quorum (controllers on :9093)──▶ kafka-2 ◀──▶ kafka-3   (majority: 2 of 3)
```

Every node is broker and controller (KRaft, no ZooKeeper). The controllers vote on the cluster
metadata, including who leads each partition: with two of three alive they still have a majority.

## What a lost node means

- **One node down**: the partitions it led get a new leader among the in-sync replicas within
  seconds; the producer (`acks=all`, idempotent) retries and goes on. Nothing acknowledged is lost.
- **Two nodes down**: no majority, no in-sync quorum for `acks=all`. Writes stop, by design: the
  backend's outbox relay keeps the events in Postgres and sends them when the nodes are back.
- **Unclean election is off**: a replica that missed writes never becomes leader.

Locally all nodes share one machine, so this protects against a crashed process or container, not
against the machine itself. In production the nodes go on separate machines (or zones).

## Files

| File | What |
|---|---|
| `docker/kafka/compose.yaml` | the nodes (`kafka-2`, `kafka-3` in profile `ha`) and Kafka UI; `KAFKA_*` variables pick the topology |
| `docker/backend/compose.yaml` | the backend container: bootstrap list and topic settings from the same variables |
| `start.ps1` | `-HA` sets the variables and the `ha` profile; without it, the single-node values |
| `application.properties` | `spring.kafka.bootstrap-servers`, `app.kafka.topics.*` (`KAFKA_BOOTSTRAP_SERVERS`, `KAFKA_TOPIC_*`) |
| `UniJourneyKafkaTopicConfig` | the topics: 3 partitions, replication and `min.insync.replicas` from the properties |
| `KafkaClusterFailoverIntegrationTest` | a real 3-node cluster, the leader removed, writes go on (Testcontainers) |

## Switching

```powershell
.\start.ps1 -HA     # cluster
.\start.ps1         # back to the single node: kafka-2 and kafka-3 are removed, their volumes kept
```

The two topologies have separate data. That is harmless: the events of record are in Postgres (outbox),
Kafka only transports them. The consumer offsets are per topology too: on the first start of a
topology the consumers read its topics from the beginning, and the inbox drops what was handled.

Topics are created by the backend at startup with the current settings. Kafka does not change the
replication of an existing topic: a topology keeps what its topics were created with.

## Checks

Every listener is TLS (see [TLS](#tls)): the tools need `--command-config /etc/kafka/client-ssl.properties`
(`--consumer.config` / `--producer.config` for the console consumer and producer), or they wait until
their timeout without an answer.

```powershell
# nodes and their roles in the quorum
docker exec unijourney-kafka /opt/kafka/bin/kafka-metadata-quorum.sh --bootstrap-server localhost:9092 --command-config /etc/kafka/client-ssl.properties describe --status

# leader, replicas and in-sync replicas of each partition
docker exec unijourney-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --command-config /etc/kafka/client-ssl.properties --describe --topic unijourney.domain-events
```

Kafka UI (http://localhost/observability/kafka/, admins only) shows the same: brokers, and per topic the replicas and ISR.

## Failover drill

1. Start with `.\start.ps1 -HA` and sign in, so some events flow.
2. Find the leader of a partition (`--describe` above) and stop it, e.g. `docker stop unijourney-kafka-2`.
3. `--describe` again: a new leader, ISR of two. The app keeps working; notifications still arrive.
4. `docker start unijourney-kafka-2`: it catches up and is back in the ISR within seconds.
5. Stop two nodes: writes stop, the outbox grows (Grafana, "Outbox" panel); start them and it drains.

## TLS

Every listener speaks TLS 1.3 only, with no plain-text port (HTTPS phase C4):

| Listener | Port | Who |
|----------|------|-----|
| `INTERNAL` | 9092 | containers (`app` backend, Kafka UI) and replication between brokers |
| `HOST` | 29092 (29093, 29094) | the backend on the host (`start.ps1`) |
| `CONTROLLER` | 9093 | the KRaft quorum |

- One certificate for every node, `docker/tls/kafka.crt` (`docker/tls/new-dev-certs.ps1`), whose SAN
  lists every node's name, `localhost` and `127.0.0.1`. When a broker talks to another broker or
  to a controller it is a TLS client: it checks the chain against `ca.crt` and the peer's name
  (`ssl.endpoint.identification.algorithm=https`, Kafka's default).
- `docker/kafka/tls-entrypoint.sh` starts as root, writes key + certificate as one PEM key store on
  the tmpfs `/run/kafka-tls` (mode 0600, owner appuser), then runs the image's start script as
  appuser. A renewed certificate is picked up by a restart: `docker restart unijourney-kafka`
  (one node at a time in the cluster, waiting for the ISR to be full again).
- The listeners are not named `SSL`: the image's start script expects a JKS key store with password
  files for a listener of that name.
- The backend: `spring.kafka.security.protocol=SSL` and the SSL bundle `kafka` (trust `ca.crt`, TLS
  1.3) in `application-tls.properties`. `KAFKA_SECURITY_PROTOCOL=PLAINTEXT` only for a broker
  without TLS (the frontend end-to-end job). Kafka UI: `KAFKA_CLUSTERS_0_PROPERTIES_*`.
- Not done yet: client authentication. Anyone who reaches a listener can still produce and consume;
  TLS hides and protects the traffic and proves the broker's identity. Next step: mutual TLS
  (`ssl.client.auth=required`, a `clientAuth` certificate per client) and ACLs.

Check from the host (the certificate, the protocol, the name):

```powershell
openssl s_client -connect 127.0.0.1:29092 -CAfile docker/tls/ca.crt -verify_hostname localhost -brief
```
