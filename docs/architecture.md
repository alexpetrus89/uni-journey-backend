# Architecture

UniJourney from the outside in, with the first two levels of the [C4 model](https://c4model.com): the *context* (who uses
it, what it talks to) and the *containers* (the programs and stores it is made of; a C4 container is anything that runs on its
own, in Docker or not).

The other views are where they are used:

- the modules inside the backend and their layers: [`CLAUDE.md`](../CLAUDE.md), checked by `ModularityTests` and `HexagonalArchitectureTest`;
- the flows and their trust boundaries: [threat model](security/threat-model.md);
- where everything runs: [the local Kubernetes cluster](runbooks/kubernetes.md), [more than one instance](runbooks/multiple-instances.md).

**When to change this page**: a new kind of user, an outside system, a program or a store added or removed. Not for a version,
a port or a class.

## Context

```mermaid
flowchart TB
  student(["<b>Student</b><br/>plans studies,<br/>books exams,<br/>accepts grades"])
  professor(["<b>Professor</b><br/>opens exam dates,<br/>records grades"])
  admin(["<b>Administrator</b><br/>manages accounts,<br/>awards degrees,<br/>runs the system"])
  uj["<b>UniJourney</b><br/>careers, exams,<br/>certificates,<br/>notifications"]
  identity["<b>Google, GitHub</b><br/>sign-in with an<br/>existing account"]
  mail["<b>Mail server</b><br/>delivers messages<br/>to people"]
  student -->|HTTPS| uj
  professor -->|HTTPS| uj
  admin -->|HTTPS| uj
  uj -->|"asks who is signing in<br/>(OpenID Connect, OAuth 2.0)"| identity
  uj -->|"links, notifications, alerts<br/>(SMTP)"| mail
  classDef person fill:#0a474e,stroke:#062e33,color:#fff
  classDef system fill:#2a7347,stroke:#1b4d2f,color:#fff
  classDef outside fill:#6b7a80,stroke:#4b5b62,color:#fff
  class student,professor,admin person
  class uj system
  class identity,mail outside
```

Both outside systems are optional for whoever is inside: without Google and GitHub people use their password, without the
mail server notifications wait and are tried again ([decisions](security/decisions.md)). With the `dev` profile
the mail server is Mailpit, which delivers nothing.

## Containers

```mermaid
flowchart TB
  person(["<b>Student, professor, administrator</b>"])
  subgraph uj [UniJourney]
    spa["<b>Web application</b><br/>Angular, in the<br/>browser"]
    nginx["<b>Edge</b><br/>nginx<br/>TLS, limits, security headers"]
    backend["<b>Backend</b><br/>Java, Spring Boot<br/>all the rules,<br/>HAL API"]
    postgres[("<b>PostgreSQL</b><br/>all lasting data,<br/>outbox and inbox")]
    redis[("<b>Redis</b><br/>sessions, cache,<br/>sign-in limits")]
    kafka[["<b>Kafka</b><br/>domain events"]]
    rabbit[["<b>RabbitMQ</b><br/>live notifications<br/>among instances"]]
    vault[("<b>Vault</b><br/>secrets, short-lived<br/>database users")]
    watch["<b>Observation</b><br/>Prometheus, Loki,<br/>Tempo, Grafana"]
  end
  identity["<b>Google, GitHub</b>"]
  mail["<b>Mail server</b>"]
  person -->|uses| spa
  spa -->|"HTTPS (JSON), WSS (STOMP)"| nginx
  nginx -->|HTTPS| backend
  backend -->|SQL| postgres
  backend -->|reads and writes| redis
  backend <-->|publishes and consumes| kafka
  backend <-->|STOMP| rabbit
  backend -->|asks for secrets| vault
  vault -->|creates users| postgres
  backend -.->|metrics, logs, traces| watch
  backend -->|HTTPS| identity
  backend -->|SMTP| mail
  watch -->|alerts| mail
  classDef person fill:#0a474e,stroke:#062e33,color:#fff
  classDef program fill:#2a7347,stroke:#1b4d2f,color:#fff
  classDef store fill:#335c8f,stroke:#223f63,color:#fff
  classDef outside fill:#6b7a80,stroke:#4b5b62,color:#fff
  classDef boundary fill:none,stroke:#2a7347,stroke-dasharray: 5 5
  class person person
  class spa,nginx,backend,watch program
  class postgres,redis,kafka,rabbit,vault store
  class identity,mail outside
  class uj boundary
```

| Choice | Why |
|---|---|
| One backend, not a service per module | One team and one database: the modules are kept apart by tests, without a network in between |
| Two brokers | Kafka keeps the events and lets a consumer read them again; RabbitMQ carries to the right browser what is worth something only now |
| Nothing that lasts in Redis | Losing it costs a new sign-in, not data |
| Only nginx faces people | One place for TLS, limits and headers |

An arrow goes from who asks to who answers; with two heads, messages travel both ways. The dashed one shows where data
ends up: Prometheus collects the metrics by itself. The picture leaves out the nginx that
serves the web application's files (behind the edge), the backups and the replicas of Redis and Kafka.
