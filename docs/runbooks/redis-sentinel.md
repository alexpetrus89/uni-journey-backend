# Redis: ACL and Sentinel

Redis holds the HTTP sessions (Spring Session), the sign-in limits per IP and the cache. Locally it
runs as in production: one primary, two replicas and three Sentinels, with users and passwords
(ACL) served by Vault, and TLS 1.3 on every connection (no plain-text port).

```
 backend ──"where is unijourney?"──▶ sentinel-1 / sentinel-2 / sentinel-3   (port 26379, quorum 2)
    │                                        │ watch (PING/INFO every second)
    └──── reads & writes ──▶ redis-1 (primary) ──replication──▶ redis-2, redis-3 (replicas)
```

## Files

| File | What |
|---|---|
| `docker/redis/compose.yaml` | `redis-secrets` (one-shot Vault Agent), `redis-1..3`, `sentinel-1..3`, `redis-exporter` |
| `docker/redis/users.acl.ctmpl` | ACL users, one per client, least privilege |
| `docker/redis/redis.conf.ctmpl` | node configuration (persistence, replication login) |
| `docker/redis/sentinel.conf.ctmpl` | Sentinel configuration (monitored primary, quorum, timeouts) |
| `docker/redis/node-entrypoint.sh` | rebuilds `redis.conf` at every start, keeps only the node's role; TLS options |
| `docker/redis/sentinel-entrypoint.sh` | writes `sentinel.conf` only once (Sentinel owns it afterwards), takes the passwords again at every start; TLS options |
| `docker/vault/setup-redis.ps1` | generates the passwords in Vault, AppRole `redis-bootstrap` |
| `src/main/resources/application-redis-sentinel.properties` | backend through Sentinel (profile `redis-sentinel`) |

## Users (ACL)

| User | Used by | May |
|---|---|---|
| `uni-journey-backend` | backend | keys `unijourney:*` only; every command except `@dangerous` (+`INFO`); no Pub/Sub |
| `replication` | replicas | `PSYNC`, `REPLCONF`, `PING` |
| `sentinel` | sentinels | what Sentinel needs to monitor and fail over |
| `redis-exporter` | Prometheus exporter | `INFO` and statistics, never a key |
| `default` | nobody | off: no anonymous access |

Passwords live in Vault:

- `secret/uni-journey/redis`: `REDIS_USERNAME`, `REDIS_PASSWORD` and `REDIS_SENTINEL_PASSWORD`,
  read by the backend;
- `secret/uni-journey/redis-internal`: replication, sentinel-to-node and exporter passwords,
  read only by the `redis-secrets` agent.

## Backend

- Profile `redis-sentinel` (set by `start.ps1` and the `app` container): the backend asks the
  sentinels for the primary of `unijourney`, and asks again after every reconnection.
- Nodes and sentinels live on their own Docker network (`redis`, 172.29.83.0/24) with fixed IPs:
  redis-1..3 = .11/.12/.13, sentinel-1..3 = .21/.22/.23. Sentinel tracks the nodes by IP, never by
  name: a stopped container's name leaves Docker's DNS, the lookup blocks Sentinel for seconds and
  sends it into TILT mode (no failover). `RedisSentinelFailoverIntegrationTest` covers exactly that.
- Running on the host, the backend cannot reach 172.29.83.x: `app.redis.address-mapping` maps each
  node's IP to the port published for it (6379, 6380, 6381). The backend container joins the
  `redis` network and needs no mapping.
- Without the profile (tests, e2e) the backend uses one node at `localhost:6379`, without TLS.

## TLS

Redis `AUTH` sends the password itself, not a proof of it: in clear text anyone on the network
would read the backend's, the replicas' and the sentinels' passwords, and the session ids.

- Ports: `--port 0 --tls-port 6379` (nodes) and `--tls-port 26379` (sentinels), TLS 1.3 only, set
  on the command line by the entrypoints, so they win over whatever an old `/data/*.conf` says.
  With no plain-text listener there is nothing to downgrade to.
- `--tls-replication yes`: replicas reach the primary, sentinels reach the nodes and each other over
  TLS too. `--tls-auth-clients no`: no client certificates, the ACL authenticates.
- Certificates (`docker/tls/new-dev-certs.ps1`): `redis` for the three nodes, `redis-sentinel` for
  the three sentinels, one identity per role (Sentinel may promote any node, so they are
  interchangeable). In the container: `/tls/tls.crt`, `/tls/tls.key` (copied with mode 0600 for the
  `redis` user), `/tls/ca.crt`.
- Who verifies what: the backend (Lettuce) checks chain and name of the address it connects to,
  after `app.redis.address-mapping`: 127.0.0.1 on the host, sentinel names and node IPs in the
  container; the exporter checks `redis-1..3`; Redis itself, as a client (replica, sentinel),
  checks the chain only, not the name.
- Tests: `RedisAclIntegrationTest` (also: plain text refused, a server outside the CA refused) and
  `RedisSentinelFailoverIntegrationTest` (failover over TLS, with the backend connection built by
  Spring Boot from `application-redis-sentinel.properties`) use a throwaway CA (`TestPki`).

## Everyday checks

The sentinel password is in Vault, `secret/uni-journey/redis` → `REDIS_SENTINEL_PASSWORD`; `--askpass`
asks for it without echoing. `--tls --cacert /tls/ca.crt`: the only way in.

```powershell
# who is the primary, how many replicas and sentinels are seen
docker exec -it unijourney-sentinel-1 redis-cli --tls --cacert /tls/ca.crt -p 26379 --askpass SENTINEL MASTER unijourney
docker exec -it unijourney-sentinel-1 redis-cli --tls --cacert /tls/ca.crt -p 26379 --askpass SENTINEL REPLICAS unijourney
```

## Try a failover

```powershell
docker stop unijourney-redis-1          # the primary disappears
docker logs -f unijourney-sentinel-1    # +sdown, +odown, +vote-for-leader, +switch-master
```

After about 10 seconds a replica is the new primary. The application keeps working; users stay
signed in. `docker start unijourney-redis-1` brings the old primary back as a replica.

A planned switch, without stopping anything:

```powershell
docker exec -it unijourney-sentinel-1 redis-cli --tls --cacert /tls/ca.crt -p 26379 --askpass SENTINEL FAILOVER unijourney
```

## Rotating a password

1. Write the new value in Vault (`vault kv patch secret/uni-journey/redis-internal ...`).
2. `docker compose -f docker/compose.yaml up -d --force-recreate redis-secrets redis-1 redis-2 redis-3 sentinel-1 sentinel-2 sentinel-3`
   renders the files again and restarts nodes and sentinels. A sentinel keeps its state in its own
   `sentinel.conf` but takes the passwords from the rendered template at every start.
3. For backend passwords (`secret/uni-journey/redis`), restart the backend afterwards.

## Not done (yet)

- Host name checks when Redis is the client (replica to primary, sentinel to node): Redis 7.4
  verifies the chain only. A certificate from the dev CA for another service would be accepted
  there; the dev CA signs only this stack's services.
- `min-replicas-to-write`: off on purpose. With it, a primary that loses its replicas stops
  accepting writes (no split-brain data loss), but sign-ins would fail with it.
