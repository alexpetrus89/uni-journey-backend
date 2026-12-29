#!/usr/bin/env bash
# What the rest of the platform takes for granted, checked on the running cluster (CI, cluster.yml):
# the edge answers, Secrets are encrypted, a NetworkPolicy really blocks, data outlives a restart.
set -euo pipefail

k() { docker exec -i k3d-unijourney-server-0 kubectl "$@"; }
fail() { echo "FAILED: $1"; k get pods -A; exit 1; }

# 404: Traefik is there and has no route yet
[ "$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1/)" = 404 ] || fail "the edge does not answer on port 80"

# read into a variable: grep -q would close the pipe early, and pipefail would call that a failure
encryption=$(docker exec k3d-unijourney-server-0 k3s secrets-encrypt status 2>/dev/null)
grep -q "Encryption Status: Enabled" <<< "$encryption" || fail "Secrets are not encrypted"

k apply -f - > /dev/null <<'YAML'
apiVersion: v1
kind: Namespace
metadata: { name: cluster-check }
---
apiVersion: v1
kind: PersistentVolumeClaim
metadata: { name: data, namespace: cluster-check }
spec: { accessModes: [ReadWriteOnce], resources: { requests: { storage: 10Mi } } }
---
apiVersion: v1
kind: Pod
metadata: { name: server, namespace: cluster-check, labels: { app: server } }
spec:
  terminationGracePeriodSeconds: 1
  containers:
    - name: redis
      image: redis:7.4-alpine
      args: [redis-server, --appendonly, "yes", --appendfsync, always]
      volumeMounts: [{ name: data, mountPath: /data }]
      readinessProbe: { tcpSocket: { port: 6379 }, periodSeconds: 1 }
  volumes: [{ name: data, persistentVolumeClaim: { claimName: data } }]
---
apiVersion: v1
kind: Service
metadata: { name: server, namespace: cluster-check }
spec: { selector: { app: server }, ports: [{ port: 6379 }] }
---
apiVersion: v1
kind: Pod
metadata: { name: client, namespace: cluster-check, labels: { app: client } }
spec:
  terminationGracePeriodSeconds: 1
  containers: [{ name: redis, image: "redis:7.4-alpine", command: [sleep, infinity] }]
YAML
k -n cluster-check wait pod --all --for=condition=Ready --timeout=120s > /dev/null || fail "the test pods do not start"

ask() { k -n cluster-check exec client -- timeout 3 redis-cli -h server "$@" 2>/dev/null; }
# a rule takes a moment to reach the node
eventually() { for _ in $(seq 20); do if "$@"; then return 0; fi; sleep 1; done; return 1; }
answers() { [ "$(ask ping)" = PONG ]; }
silent() { ! answers; }

eventually answers || fail "a pod does not reach another one by name"

runs=$(ask incr runs)
marker=$(k get namespace cluster-check -o jsonpath='{.metadata.annotations.runs}')
[ "$runs" = "$((${marker:-0} + 1))" ] || fail "data lost: run $runs, expected $((${marker:-0} + 1))"
k annotate --overwrite namespace cluster-check "runs=$runs" > /dev/null

k apply -f - > /dev/null <<'YAML'
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata: { name: nobody, namespace: cluster-check }
spec: { podSelector: { matchLabels: { app: server } }, policyTypes: [Ingress] }
YAML
eventually silent || fail "a NetworkPolicy does not block"
k -n cluster-check delete networkpolicy nobody > /dev/null
eventually answers || fail "the traffic does not come back without the NetworkPolicy"

echo "OK: edge, encrypted Secrets, network rules, data (run $runs)"
