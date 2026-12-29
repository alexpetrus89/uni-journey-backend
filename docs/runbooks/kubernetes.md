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

The images' versions are in the charts' `values.yaml`, by digest, and follow those of Compose by hand. cert-manager's is in
`deploy/chart/check.sh`.

A new k3s minor version: one minor at a time, and only if the node's data matters. Otherwise delete and create.

## The charts

A chart is a set of Kubernetes objects with parameters. Staging and production install the same chart with
different values, so what was tried is what gets released. Each repository has the chart of what it builds:

| Chart | Objects |
|---|---|
| `deploy/platform` | Vault, one for the whole cluster |
| `deploy/data` | PostgreSQL, Redis, Kafka, RabbitMQ with their disks, the environment's certificates |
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

`deploy/chart/check.sh` installs cert-manager and all the charts, opens the page, signs in, renews the
certificates and restarts the cluster. CI runs it for a change to the charts, the images or the configuration
(`chart.yml`).

Not there yet: installation by Flux and staging (K3), the administrators' tools behind nginx (K5: `/observability` and
`/vault` answer an error in the cluster), backups of the cluster's data (K6). Until then nothing in the cluster is worth
keeping: the real data is in the Compose stack, with its backups.

## Secrets

Every password is in Vault, and Vault gives it to a pod that proves who it is. The proof is a token Kubernetes signs for
the pod's service account: good for Vault only, for ten minutes, renewed by Kubernetes. Vault asks Kubernetes
whether it is genuine, then looks at which account and which environment it belongs to. So there is no first password to
hand out, the problem the AppRole files of the Compose stack solve with a volume.

```powershell
.\deploy\platform\vault.ps1 init                  # once: shows the unseal key and the root token, once
.\deploy\platform\vault.ps1 environment staging   # generates what staging needs. Never replaces a value
.\deploy\platform\vault.ps1 unseal                # after every restart of the cluster
```

The evening and the morning: `cluster.ps1 stop`; then `cluster.ps1 up` and `vault.ps1 unseal`. The same two after the PC was
switched off with the cluster on.

A restarted Vault is sealed: its data is encrypted and the key is not on the machine. Meanwhile the databases and the
backend wait, in an init container that tries again every few seconds, and start by themselves within a minute of `unseal`.
Kafka does not wait: its clients show certificates, it has no password.

| Choice | Why | Not chosen |
|---|---|---|
| Vault Agent before each service, the backend asks by itself | Secrets reach a volume in memory and nothing else | Vault Secrets Operator, External Secrets: they copy them into Kubernetes Secrets, a second place to protect |
| One unseal key | Shares protect from one dishonest person among several; here one person would hold them all | Five shares, three needed: right for a team |
| Unsealing by hand | The key stays off the machine | Automatic unsealing: it needs a cloud key service, or the key next to what it opens |
| A store for each environment in one Vault | Staging's identities open only staging's store | Two Vaults: two to unseal, more memory |
| One instance of each service, plain manifests | One node: replicas would fail together | Operators (CloudNativePG, Strimzi): right for real replicas, too much memory here |

Sign-in with Google and GitHub is off in a new environment. To turn it on:

```powershell
.\deploy\platform\vault.ps1 set staging GOOGLE_CLIENT_ID       # asks for the value, never on the command line
.\deploy\platform\vault.ps1 set staging GOOGLE_CLIENT_SECRET
kubectl -n staging rollout restart deployment/backend
```

Who can use `kubectl` on this cluster can enter a pod and read its secrets: the cluster's administrator is not somebody
Vault protects from.

## Certificates

cert-manager is the same control loop applied to certificates: the desired state is "a certificate for `postgres`, valid",
and when two thirds of its 90 days are gone it makes a new key and a new certificate. Writing the file is half of the
job, because a program reads it at its start:

| Who | How the new one comes into use |
|---|---|
| PostgreSQL, Redis, Kafka, RabbitMQ | Reloader restarts them: a few seconds of interruption, every two months |
| Backend, nginx | Reloader starts a new pod, then stops the old one: no interruption |
| Vault | a signal: a restart would seal it |
| Gateway | Traefik follows the Secret |

Each environment has its own authority, born in the cluster. The names are the same everywhere (`postgres`,
`kafka-backend`), so with a shared one staging's certificate would open production's Kafka. The key of the development CA is
not used: it is limited to signing servers' certificates (`pathlen:0`), and copying it here would put at risk every machine that
trusts it. Until K3, a browser does not know the environment's authority and warns.

An authority lasts ten years. To replace one sooner: delete the Secret `internal-ca`, then those of the certificates
it signed (`kubectl get certificate`), and run `vault.ps1 environment` again.

## Memory

Measured on 2026-12-29 on a 4-CPU Linux machine, at rest, one run each:

| | Memory |
|---|---|
| Empty cluster, just created | about 0.9 GB |
| Backend | 454 MB |
| Kafka | 360 MB |
| RabbitMQ | 100 MB |
| cert-manager, three programs | 73 MB |
| PostgreSQL | 54 MB |
| Vault | 40 MB |
| Reloader, nginx, frontend, Redis | 19 MB together |

So one environment is about 1 GB on top of the cluster, at rest.

Under load the backend alone may reach its limit, 1.5 GB, and during a release two of them run. Docker on
Windows gets half of the PC's memory unless `%USERPROFILE%\.wslconfig` says otherwise.

## When something is wrong

| Symptom | Cause and remedy |
|---|---|
| "Docker uses cgroup v1" | Kubernetes refuses it since 1.35. `wsl --update`, then restart Docker Desktop |
| Port 80 or 443 already in use | Another program has it: `Get-NetTCPConnection -LocalPort 80,443 -State Listen` |
| "is not ready after 5 minutes" | The script lists pods and warnings. The first start downloads about 400 MB: on a slow line, run `up` again |
| Pods at `Init:0/1` | Vault is sealed: `vault.ps1 status`, then `unseal`. Otherwise `kubectl logs <pod> -c secrets` |
| Pods at `ContainerCreating`, "configmap vault-ca not found" | A new environment: `vault.ps1 environment <name>` |
| A certificate is not renewed | `kubectl describe certificate <name>`, then `kubectl -n cert-manager logs deployment/cert-manager` |
| `kubectl` answers for another cluster | `kubectl config use-context k3d-unijourney` |
