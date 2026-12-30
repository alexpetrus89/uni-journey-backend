# The local Kubernetes cluster

One k3s node in one Docker container, made by [k3d](https://k3d.io). It is where staging and a simulated
production run. Compose (`start.ps1`) stays the everyday development environment: **one of the two at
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
`deploy/cluster/cluster.ps1`, which installs it at `up` and checks its SHA-256. Flux's: `deploy/gitops/update-flux.sh`.

A new k3s minor version: one minor at a time, and only if the node's data matters. Otherwise delete and create.

## The charts

A chart is a set of Kubernetes objects with parameters. Staging and production install the same chart with
different values, so what was tried is what gets released. Each repository has the chart of what it builds:

| Chart | Objects |
|---|---|
| `deploy/platform` | Vault, one for the whole cluster |
| `deploy/observability` | Prometheus, Loki, Tempo, Grafana and the door that feeds them, one for the whole cluster |
| `deploy/data` | PostgreSQL, Redis, Kafka, RabbitMQ with their disks, the environment's certificates, its `collector` |
| `deploy/chart` (this repository) | `backend`, `edge` (our nginx), `egress` (the way out to the internet), the Gateway and its routes |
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

Not there: backups of the cluster's data. Nothing in the cluster is worth keeping: the real data is in the Compose stack, with
its backups. `/observability` and `/vault`, the tools' addresses in Compose, answer an error here: Grafana has a name of its own
("Observability"), and Kafka UI, RabbitMQ's and Vault's pages are not published.

## The network

In a cluster every pod reaches every other one, and the internet. It is a flat network, where one program broken into
is enough to try all the others. Here the default is the opposite, in both directions, for each environment and for Vault:
**what is not written is refused** (`templates/network.yaml` of each chart). This is *least privilege* applied to connections, and
what NIST SP 800-207 calls microsegmentation: being inside gives no right.

| Who | May call | May be called by |
|---|---|---|
| `edge` | `backend`, `frontend` | Traefik |
| `frontend` | nobody | `edge` |
| `backend` | the four databases and brokers, Vault, Mailpit, `egress`, `collector` | `edge` |
| `postgres` | Vault, once at the start | `backend`, Vault |
| `redis`, `rabbitmq` | Vault, once at the start | `backend` |
| `kafka` | itself | `backend`, `kafka-acls` |
| `egress` | public addresses, on the ports in its list | `backend` |
| `collector` | the ports it watches, Kubernetes' API, `intake` in the namespace `observability` | `backend`, for the traces |
| Vault | Kubernetes' API, the environments' PostgreSQL | who has an identity in it |
| all of them | the cluster's DNS | |

This adds to TLS and passwords and replaces neither: rules stop who may not knock, certificates say who has opened. The metrics port of the
backend (8082) is open to the `collector` only.

**The internet.** A rule knows addresses, not names, and Google's change all the time. So the backend may not go out: it asks `egress`, a
small proxy that knows the names, for a tunnel (`CONNECT`). A name outside the list gets a 403. In the tunnel goes the TLS between
the backend and Google, which the proxy cannot read. Whoever broke into the backend could not send the data to a server of theirs,
nor download tools, unless through Google or GitHub themselves: the list makes the way out narrow, it does not close it.

A new outside system: a line in `egress.allowed` (`deploy/chart/values.yaml`) and one in [decisions.md](../security/decisions.md). A new connection inside:
a line in the rule of who calls and one in the rule of who answers.

| Choice | Why | Not chosen |
|---|---|---|
| Kubernetes' own rules | k3s applies them already, nothing to install | Cilium: filters by name too, but replaces the cluster's whole network |
| A proxy the backend asks | The program knows it, and a refusal is an answer it can log | One that intercepts: it guesses the name from the first bytes of TLS, which the caller writes |
| nginx, in the image we already build | One program less to update and scan; `CONNECT` is in it since 1.31 | Squid: made for this and more, with a long history of vulnerabilities |
| The list by name and port | 22 on `github.com` is another way out | By name only |

`deploy/chart/check.sh` knocks at the doors from inside the pods, those that must open and those that must not, and
begins a sign-in with Google to see it go through the proxy. Its limit: the rules of `kube-system` and `cert-manager` are those of their makers.

## Staging

`https://staging.unijourney.localhost`: the last merge of both repositories, with the demonstration data, on this PC.

The first time:

```powershell
.\deploy\cluster\cluster.ps1 up
.\deploy\gitops\gitops.ps1 up                      # installs Flux, which brings everything else
.\deploy\platform\vault.ps1 init                   # shows two keys, once: into the password manager
.\deploy\platform\vault.ps1 environment staging    # asks for the root token
.\deploy\platform\vault.ps1 grafana                # shows Grafana's password; without this Grafana waits
.\deploy\gitops\gitops.ps1 trust staging           # Windows asks whether to trust the page's authority
.\deploy\gitops\gitops.ps1 trust observability     # the same for Grafana's
```

Then only `cluster.ps1 up` and `vault.ps1 unseal`. What was merged while the cluster was off arrives when it is on.

```powershell
.\deploy\gitops\gitops.ps1 status                                  # commit in use, what is ready
kubectl -n staging port-forward service/mailpit 8025                # the e-mails: http://localhost:8025
kubectl -n staging logs deployment/backend -f
```

### From a merge to the page

1. The workflow `staging.yml` runs the tests on the merged code, builds the images, scans, publishes and signs them.
2. It adds a commit to the branch `staging`: the folder `deploy/` of the merge and `images.yaml`, with the images' digests.
3. Flux looks at that branch every minute and installs what it finds. New pods start, and the old ones stop when the
   new ones are ready: nobody notices, on conditions that [Releasing while people work](release.md) explains.

**GitOps** is the control loop of Kubernetes extended to Git. Four rules ([OpenGitOps](https://opengitops.dev/)): the
desired state is declared, versioned, pulled, and reconciled forever. Pulled is the one that changes security: if the
CI installed, GitHub would hold the keys of the cluster and would have to reach it. Here nothing on GitHub knows that
the cluster exists, and a PC behind a home router works. The price is that nobody tells the author of a merge that it
does not start: `status` does.

| Choice | Why | Not chosen |
|---|---|---|
| Flux | Three programs, no web page and no API to protect | Argo CD: a good interface, more parts and more to defend |
| A branch written by the CI | Chart and image from the same commit, always; its history says what ran and when | Following the working branch: the chart would arrive before its image. Flux writing the digest itself: it would need a credential for GitHub |
| Digest, not tag | A tag can be moved to other bytes, a digest is their hash | `:latest` |
| No rollback, try again | A version that is not ready gets no traffic, the old pods stay: nothing to undo. The next commit repairs | Going back by itself: Git would say one thing, the cluster would run another |
| No order among the charts | Each pod waits for what it needs, so any order works, after a restart too | `dependsOn`: one piece not ready would stop everything |
| Public repositories and images | Flux and the cluster need no credential at all | A token in the cluster, to protect and to renew |

A change made by hand with `kubectl` lasts ten minutes at most, then Flux puts the declared state back. To try something:
`kubectl -n staging patch helmrelease backend --type=merge -p '{\"spec\":{\"suspend\":true}}'`, and `false` at the end.

To take staging back to an earlier version, revert the merge on the working branch. That is a new commit too, so the
history stays true. Flyway does not go back: see "Rollback" in [RELEASING](../RELEASING.md).

`deploy/gitops/check.sh` does all this in CI with a Git server of its own: installs from nothing, publishes a version while
somebody uses the page, publishes one that does not start, repairs it, changes something by hand.

### Only signed images

Everything above trusts a branch: who managed to write on `staging` could name any image and have it run next to the data. So the
environment has a guard of its own. Before accepting anything that holds an image, Kubernetes asks **policy-controller**, a program
of the Sigstore project (*admission control*), which refuses:

- an image of ours without the signature of the workflow `staging.yml`, on the working branch, of its own repository;
- an image that `deploy/gitops/signatures` does not name;
- an image without a digest: what was checked could not be told from what runs.

The signature is the one [RELEASING](../RELEASING.md) explains: no key to keep, a certificate good for ten minutes that says **which
workflow** asked for it, and a public register. A laptop with the password of the registry can publish an image, not sign it.

| Choice | Why | Not chosen |
|---|---|---|
| policy-controller | Made for these signatures, and the one GitHub documents for its own | Kyverno: checks this and much more, and weighs more. Kubernetes' own policies cannot read a signature |
| The identity of the workflow, whole | Another workflow or another branch of the same repository is not enough | "Anything of this account" |
| The others' images by name | Few of them sign, each in its own way; the charts fix their digest | Copies signed by us: we would vouch for bytes we have not checked |
| Without the guard, nothing starts (`Fail`) | A guard that can be put out by stopping it is no guard | `Ignore` |
| Only the environments ask it | Vault, Flux and the guard itself must be able to start without it | The whole cluster |

**The price.** To check, the guard needs the internet, for the authorities it trusts and for the signature. Without it nothing new
is installed, while what is there goes on, and starts again after a restart of the PC, because its pods were accepted already.

**The limit.** The rules arrive from the same branch: who can write on it can also remove them, or rename an image already listed. The guard
stops a registry broken into and an image swapped, not who has the repository: against that there are the review of the
merges and GitHub's own second factor.

A new image from outside: its line in `deploy/gitops/signatures/signatures.yaml`; `deploy/gitops/check.sh` fails without it.

## Production

`https://production.unijourney.localhost`: the version that somebody decided to release, simulated on the same PC. It has its own
namespace, disks, secrets, certificates and network rules, and nothing in staging can reach it.

### From staging to production

**Built once, promoted.** Production does not get a new image made from the same code, but the same image, by digest, that ran in
staging: a second build could pick up another version of a library, and nobody would have tried it. The chart comes from the same commit too.

1. On GitHub, *Actions > Promote to production > Run workflow*, in the repository to release (backend first, if both), with the
   working branch (`uni-journey-backend-v2` or `uni-journey-frontend-v2`) in *Use workflow from*: from another one it does nothing. It checks the
   signatures of the images in staging and prepares the branch `promotion`.
2. The summary of that run has a link: it opens the pull request into the branch `production`. Its *Files changed* are exactly what
   will change in the cluster: digests and charts.
3. The merge is the decision, and the history of `production` is the register of the releases. Flux sees it within a minute.

**Going back** is the button *Revert* on the merged pull request, and the merge of the one it opens. Nothing to build: the
previous image is still on the node. The database keeps the new schema, which the previous version accepts
([Releasing while people work](release.md)). The next promotion starts from staging as if nothing had happened.

| Measured by `deploy/gitops/check.sh` (2026-12-30, 4-CPU machine, frontend) | Seconds |
|---|---|
| From the merge to the new version, alone at work | 52 |
| From the merge of the way back to the previous one | 57 |
| Pages lost in the meantime | 0 of 839 |

The backend takes about a minute more, the time it needs to start.

### The first time

After the first promotion **of both repositories**:

```powershell
.\deploy\platform\vault.ps1 environment production    # its own secrets; asks for the root token
.\deploy\gitops\gitops.ps1 trust production
```

It costs as much memory as staging. To turn it off and on, data included:

```powershell
.\deploy\gitops\gitops.ps1 stop production
.\deploy\gitops\gitops.ps1 start production
```

On GitHub the ruleset `protected-branches` (*Settings > Rules > Rulesets*, both repositories) keeps `production`, `staging`, the working branch and
`main` from being rewritten or deleted, by the owner too. Small changes can still be pushed to the working branch. `promotion` is left out:
each promotion overwrites it. A direct push to `production` is not refused: *Require a pull request* on that branch would do it.

### What is real and what is not

| As in a real one | Simulated |
|---|---|
| Profile `prod`: no API documentation, no details in the errors | The demonstration data. The application has no page to create the first administrator and the degree courses: an empty one would let nobody in |
| Its own passwords, keys and authority | E-mails go to its Mailpit |
| The way a version arrives and goes back | Same PC, same Vault and same Flux as staging. A real one has a cluster of its own, or a mistake in what they share stops both |
| | No backup of its data yet |

| Choice | Why | Not chosen |
|---|---|---|
| Promoting the digest | What was tried is what runs | A build for each environment |
| A branch and a pull request | Who, when and what stay in Git, and it can be done from a phone | A button in a tool: one more program with the keys of production |
| The pull request opened by a person | The workflow needs no right to open or approve pull requests | GitHub's switch that lets every workflow approve them |
| The commit written whole, on top of production | It never conflicts, not even after a way back | Merging `staging`: after a *Revert*, Git takes those changes as already merged and leaves them out |
| Two environments in one cluster | One PC | Two clusters: right for a real production |

### The certificate of the page

A public authority certifies only public names, so each environment has one of its own for the browser, apart from the
one its services use. Trusting an authority means believing everything it signs, the bank's name included. So this
one carries a **name constraint** (RFC 5280, 4.2.1.10): it is good for `staging.unijourney.localhost` and nothing else, and
browsers refuse the rest even if its key is stolen. `trust` adds it for the current Windows user, who needs no
administrator rights, and removes those of clusters deleted since.

Browsers send every name that ends in `.localhost` to this computer. Other programs may need
`127.0.0.1 staging.unijourney.localhost` in the `hosts` file.

## Observability

`https://grafana.unijourney.localhost`, user `admin`; the password is the one `vault.ps1 grafana` shows, again at every call.
Dashboards, alerts and service level objectives are those of the Compose stack, the same files. At the top of each dashboard,
**Environment** chooses between staging and production: each has its own error budget.

```
staging:    pods -> collector --\
                                 >-- TLS, with a certificate --> intake -> Prometheus, Loki, Tempo <- Grafana <- browser
production: pods -> collector --/                                              ^
                                                     kubelet (containers) -----/
```

Each environment has a `collector` (Grafana Alloy). It reads the metrics of the backend and of RabbitMQ, knocks at every service like
a client, follows the logs, receives the traces, and writes everything to `intake` with the name of its environment. `intake` is
our nginx with three addresses, all for writing, and asks for a certificate signed by the observability's own authority.

| Choice | Why | Not chosen |
|---|---|---|
| The environment delivers (*push*) | One door out and none in: who breaks into the observability does not reach the databases. The certificates of an environment stay in it | Prometheus that goes round (*pull*): a door and an authority for each service of each environment |
| Mutual TLS | Both sides prove who they are, and there is no password to keep | A token in a Secret |
| Logs through Kubernetes' API | A right on one namespace, and no folder of the node | An agent on each node that reads `/var/log`: it sees the logs of everybody |
| The kubelet's own figures | It runs the containers, so it already measures them: it has cAdvisor inside. The right to read them (`nodes/metrics`) opens nothing else | The cAdvisor of Compose, which must be `privileged`, that is master of the machine |
| A host name for Grafana | A browser separates pages by name. A script that got into Grafana's pages cannot use the application's session, and the other way round (ASVS 3.5.4) | A path of the application, as in Compose |
| Grafana without a disk | What it knows is in Git; what is changed by hand goes away at the next start | A database to back up |

**Its limits.** Grafana's sign-in has one factor, unlike the application's administrators in Compose: it opens from this PC only, and before
a real server it needs one with two (GitHub's, for instance). A stolen collector could write false figures, also under another
environment's name, but read none. Vault's audit log stays in its pod: `kubectl -n platform logs vault-0 -c vault`. The monitoring is in the
cluster it watches: if the PC is off, nobody says so.

The alerts by e-mail arrive in a Mailpit of its own: `kubectl -n observability port-forward service/mailpit 8026:8025`, then
http://localhost:8026. Prometheus has no page outside: `kubectl -n observability port-forward service/prometheus 9090`.

To save about 650 MB of memory: `gitops.ps1 stop observability`, then `start`. The environments do not notice. An
environment that is off has no collector, so it raises no alert.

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
trusts it. The browser's authority is another one: "The certificate of the page".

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
| Flux, three programs | 98 MB |
| cert-manager, three programs | 73 MB |
| PostgreSQL | 54 MB |
| Vault | 40 MB |
| Reloader, nginx, frontend, Redis | 19 MB together |
| `collector`, one for each environment | 77 MB |
| Observability | 630 MB, of which Grafana 350 |

So one environment is about 1 GB on top of the cluster, at rest.

Under load the backend alone may reach its limit, 1.5 GB, and during a release two of them run. Docker on
Windows gets half of the PC's memory unless `%USERPROFILE%\.wslconfig` says otherwise.

## When something is wrong

| Symptom | Cause and remedy |
|---|---|
| Grafana at `Init:0/1` or `ContainerCreating` | It waits for its password: `vault.ps1 grafana`, with Vault open |
| `collector` at `ContainerCreating`, "secret collector-tls not found" | Its certificate is signed by the observability's authority: `kubectl get clusterissuer observability`, `gitops.ps1 status` |
| Empty dashboards | *Environment* at the top; then `kubectl -n staging logs deployment/collector` and `kubectl -n observability logs deployment/intake`, which writes who was refused |
| "Docker uses cgroup v1" | Kubernetes refuses it since 1.35. `wsl --update`, then restart Docker Desktop |
| Port 80 or 443 already in use | Another program has it: `Get-NetTCPConnection -LocalPort 80,443 -State Listen` |
| "is not ready after 5 minutes" | The script lists pods and warnings. The first start downloads about 400 MB: on a slow line, run `up` again |
| Pods at `ImagePullBackOff` in staging | The image cannot be downloaded: `kubectl -n staging describe pod <pod>` says why. If access is denied, the package is private: on GitHub, *Package settings > Change visibility* |
| "admission webhook "policy.sigstore.dev" denied the request" | It says why. "no matching policies": the image is not listed ("Only signed images"). "failed policy: ours-...": not signed by its workflow, or no internet to check it, and then it tries again by itself |
| "failed calling webhook "policy.sigstore.dev"" | The guard does not answer: `kubectl -n signatures get pods`. It starts only with the internet |
| *Promote to production* is not in the list of *Actions* | GitHub shows a workflow started by hand only if its file is on the default branch: bring `main` up to date, `git fetch origin`, then `git push origin origin/uni-journey-backend-v2:main` (in the other repository, `uni-journey-frontend-v2`) |
| `production` is "not ready" in `gitops.ps1 status` | Before the first promotion it is normal: its branch does not exist. Afterwards, `kubectl -n production describe helmrelease backend` |
| A merge does not arrive | `gitops.ps1 status`. If the commit there is old, look at the workflow `Staging` on GitHub; if it is the right one, `kubectl -n staging describe helmrelease backend` |
| Google or GitHub refuse to sign in from staging | Their consoles must know the address `https://staging.unijourney.localhost/login/oauth2/code/google` (or `github`). Google accepts public names and `localhost` only |
| Pods at `Init:0/1` | Vault is sealed: `vault.ps1 status`, then `unseal`. Otherwise `kubectl logs <pod> -c secrets` |
| Pods at `ContainerCreating`, "configmap vault-ca not found" | A new environment: `vault.ps1 environment <name>` |
| A certificate is not renewed | `kubectl describe certificate <name>`, then `kubectl -n cert-manager logs deployment/cert-manager` |
| "Connection refused" or a timeout between two pods, at once and always | A rule is missing: "The network" above. In the first second of a new pod it is normal, and it passes |
| Sign-in with Google or GitHub fails | `kubectl -n staging logs deployment/egress`: 403 = the name is not in the list, 502 = the internet does not answer |
| `kubectl` answers for another cluster | `kubectl config use-context k3d-unijourney` |
