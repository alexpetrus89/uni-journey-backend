# The local Kubernetes cluster

One k3s node in one Docker container, made by [k3d](https://k3d.io). It is where staging and a simulated
production will run. Compose (`start.ps1`) stays the everyday development environment: **one of the two at
a time**, because they use the same ports and more memory together than a laptop has.

```powershell
docker compose -f docker/compose.yaml --profile '*' stop   # the Compose stack, if it runs
.\deploy\cluster\cluster.ps1 up        # creates it, or starts it again
.\deploy\cluster\cluster.ps1 status    # memory of the PC, of Docker, of the cluster, of each pod
.\deploy\cluster\cluster.ps1 stop      # frees the memory, keeps everything
.\deploy\cluster\cluster.ps1 delete    # removes the cluster and all the data in it
```

`kubectl` comes with Docker Desktop; `up` makes this cluster its current one (`k3d-unijourney`).

## Why Kubernetes, and why this one

Compose runs a command once. Kubernetes keeps a **desired state** and runs control loops that compare it
with the observed one and act on the difference, forever: the same principle as a thermostat. A crashed
process, a lost container and a new version are all the same case, a difference to remove. The cost is that
a change made by hand is a difference too, and is undone.

| Choice | Why | Not chosen |
|---|---|---|
| k3s | One process for the whole control plane; network rules, storage and Traefik included; the same distribution fits a small server later | kind: made for testing Kubernetes, edge and load balancer to be added |
| k3d | k3s inside Docker, which is already there: no virtual machine more | Docker Desktop's own cluster: its version follows Docker's updates, not this repository |
| One node, no load balancer container | Nothing to balance. Memory is what a laptop lacks | Three nodes: they would share the same PC, so they would fail together |
| SQLite instead of etcd (k3s's default) | A quorum of one is not a quorum | etcd: right from three nodes on |

One node teaches the method, not high availability: when the PC stops, everything stops.

## What is fixed, and where

- `deploy/cluster/k3d.yaml`: k3s version **and digest**, ports on 127.0.0.1 only, Secrets encrypted in the
  cluster's database. Dependabot does not read this file: update it by hand.
- `deploy/cluster/cluster.ps1`: k3d's version and SHA-256, checked at every run.
- `deploy/cluster/check.sh`: what everything else takes for granted (edge, encryption, network rules, data after a
  restart). CI runs it on a real cluster (`cluster.yml`).

- `deploy/cluster/traefik.yaml`: Traefik serves the Gateway API. `cluster.ps1 up` applies it every time.

A new k3s minor version: one minor at a time, and only if the node's data matters. Otherwise delete and create.

## The charts

A chart is a set of Kubernetes objects with parameters. Staging and production install the same chart with
different values, so what was tried is what gets released. Each repository has the chart of what it builds:

| Chart | Objects |
|---|---|
| `deploy/chart` (this repository) | `backend`, `edge` (our nginx), the Gateway and its routes |
| `deploy/chart` (frontend) | `frontend` |

A request goes browser, Traefik, our nginx, then frontend or backend. Every step but nginx to frontend (static, public
files) is TLS, and each checks the certificate of the next.

| Choice | Why | Not chosen |
|---|---|---|
| Gateway API | The cluster's entry points and each environment's routes are separate objects, with separate owners | Ingress: frozen, and everything beyond a path is an annotation of one product |
| Traefik ends TLS and opens a new one towards nginx | nginx needs the client's address for its limits, and gets it in a header | TLS passthrough: every client would have Traefik's address |
| nginx stays, as an image with its configuration inside | Limits, headers and access rules are already written, scanned and signed with it. Going back = the previous digest | Rewriting them for Traefik; a ConfigMap, a copy to keep in step |
| Helm | One package with a version, values per environment, and Flux installs it | Kustomize: patches, no parameters and no version |
| Namespace per environment, plain names | `backend` and `edge` are the names in the certificates | Names prefixed with the release: a certificate for each |

What a pod may not do, and Kubernetes checks at the door (`restricted` Pod Security Standard, a label on the
namespace): be root, gain privileges, keep any Linux capability, share something with the node. The charts add a
read-only disk and no Kubernetes token. nginx binds ports 80 and 443 without being root thanks to a setting that
holds inside its pod only.

Three probes, three questions: has it started (up to 4 minutes, migrations included), can it take traffic, is it
stuck. Only the last one restarts, and it does not look at the database: a restart would not repair it.

`deploy/chart/check.sh` installs both charts with throwaway services and certificates, opens the page, signs in and
reads the session back. CI runs it for a change to the charts, the images or the configuration (`chart.yml`).

Not there yet: databases with a disk, Vault and renewed certificates (phase K2), the administrators' tools behind
nginx (K5: `/observability` and `/vault` answer an error in the cluster).

## Memory

Measured on 2026-12-29 on a 4-CPU Linux machine, at rest, one run each:

| | Memory |
|---|---|
| Empty cluster, just created | about 0.9 GB |
| With Flux and one environment (backend, PostgreSQL, Redis, Kafka, RabbitMQ), no Vault, no TLS | about 2 GB |

Under load the backend alone may reach its limit, 1.5 GB, and during a release two of them run. Docker on
Windows gets half of the PC's memory unless `%USERPROFILE%\.wslconfig` says otherwise.

## When something is wrong

| Symptom | Cause and remedy |
|---|---|
| "Docker uses cgroup v1" | Kubernetes refuses it since 1.35. `wsl --update`, then restart Docker Desktop |
| Port 80 or 443 already in use | Another program has it: `Get-NetTCPConnection -LocalPort 80,443 -State Listen` |
| "is not ready after 5 minutes" | The script lists pods and warnings. The first start downloads about 400 MB: on a slow line, run `up` again |
| `kubectl` answers for another cluster | `kubectl config use-context k3d-unijourney` |
