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
| `docker/kafka/acls.sh` | who may do what ([below](#who-may-do-what)), applied at every start by the one-shot `kafka-acls` |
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
their timeout without an answer. That file carries the node's own certificate, a super user: the
commands run inside the container, where the node's key already is.

```powershell
# nodes and their roles in the quorum
docker exec unijourney-kafka /opt/kafka/bin/kafka-metadata-quorum.sh --bootstrap-server localhost:9092 --command-config /etc/kafka/client-ssl.properties describe --status

# leader, replicas and in-sync replicas of each partition
docker exec unijourney-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --command-config /etc/kafka/client-ssl.properties --describe --topic unijourney.domain-events
```

Kafka UI (http://localhost/observability/kafka/, admins only) shows the same: brokers, and per topic the replicas and ISR. It is read-only.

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
- The TLS is mutual (`ssl.client.auth=required`): a client without a certificate of our CA, or with one
  meant for servers only, is refused at the handshake. The nodes' certificate is for both uses, because
  each node is a client of the others.

Check from the host (the certificate, the protocol, the name):

```powershell
openssl s_client -connect 127.0.0.1:29092 -CAfile docker/tls/ca.crt -verify_hostname localhost -brief
```

In TLS 1.3 the client finishes its handshake before the server has judged its certificate: without one,
this command first shows the connection as established, then the broker closes it.

## Who may do what

The name in the certificate (its subject) is the client's identity; `StandardAuthorizer` checks every
request against the rules of `docker/kafka/acls.sh`, and what no rule allows is refused.

| Identity | Certificate | May |
|----------|-------------|-----|
| `CN=kafka` | `kafka.crt` | everything (`super.users`): the nodes and the command-line tools in their containers |
| `CN=kafka-backend` | `kafka-backend.crt` | create, write and read the two topics of the domain events, with its two consumer groups |
| `CN=kafka-ui` | `kafka-ui.pem` (key and certificate) | see topics, configurations and groups, read `unijourney.*`; write nothing |

- Any other certificate of the CA (`vault-client`, say) gets in and can do nothing.
- A new topic or consumer group of the backend needs its line in `acls.sh`, or the backend is refused
  (`TopicAuthorizationException`, `GroupAuthorizationException` in its log). Then `start.ps1`, or
  `docker compose -f docker/compose.yaml up kafka-acls`.
- A line taken out of `acls.sh` stays in the cluster until it is removed by hand, with the same options and
  `--remove` instead of `--add`.
- Kafka UI has no write buttons either (`KAFKA_CLUSTERS_0_READONLY`): the setting is a convenience, the
  rule in the brokers is the protection.

The rules in force:

```powershell
docker exec unijourney-kafka /opt/kafka/bin/kafka-acls.sh --bootstrap-server localhost:9092 --command-config /etc/kafka/client-ssl.properties --list
```
