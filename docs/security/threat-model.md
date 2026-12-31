# Threat model

What could go wrong in UniJourney, on purpose or by malice, and what stops it. The method is the four questions of
Shostack: *what are we working on* (the diagrams below), *what can go wrong* (STRIDE, category by category),
*what are we going to do about it* (a control or a risk accepted with a date), *did we do a good job*
(`ThreatModelTest`, at every build).

The threats are in [threats.yaml](threats.yaml), one entry each. How we stand against a standard: [asvs.yaml](asvs.yaml); the decisions it
asks to write down: [decisions.md](decisions.md). This page draws the flows they belong to.

## How to use it

- **A new flow, or a new piece in one** (an endpoint for other people, a service, a kind of secret): draw it here,
  then answer the six categories in the register. The test fails until all six have an answer.
- **A renamed or deleted test** that was the proof of a control fails the build: name the new one, or find out that the
  control is gone.
- **An accepted risk past its date** fails the build too. Look at it again: does the reason still hold? Renew it with
  a new date, or act. An acceptance is a decision to make again, not a silence.
- **A weakness found**: fix it first, then write it here. This repository is public.

The six categories, and the property each one breaks: **S**poofing (authentication), **T**ampering (integrity),
**R**epudiation (accountability), **I**nformation disclosure (confidentiality), **D**enial of service (availability),
**E**levation of privilege (authorization).

## What is worth protecting

| Asset | Why somebody would want it | What hurts most |
|---|---|---|
| Grades and degrees | They have legal value | a change (integrity) |
| Accounts of professors and administrators | They open everything else | the theft (authentication) |
| Personal data and careers | Identity theft, curiosity | the reading (confidentiality) |
| Booking an exam | A place, on the day everybody wants it | the interruption (availability) |
| Audit trail | It proves who did what | a change (integrity) |
| Secrets and keys | They are worth as much as what they open | the theft |

**Who attacks**, from the most likely: a student curious about others or unhappy with a grade; programs that try stolen
passwords everywhere; somebody who has stolen a professor's or an administrator's account; an administrator who abuses
their rights; who has taken control of one component and tries to move to the others. A state with unlimited means is out
of scope.

## The system

A dashed box is a **trust boundary**: what crosses it is checked, because on the other side somebody else decides.

```mermaid
flowchart LR
  person([Browser])
  provider([Google, GitHub])
  mail([Mail server])
  subgraph edge [Edge]
    nginx[nginx]
  end
  subgraph app [Application]
    backend[Backend]
  end
  subgraph data [Data and messages]
    postgres[(PostgreSQL)]
    redis[(Redis: sessions)]
    kafka[[Kafka: events]]
    rabbit[[RabbitMQ: live notifications]]
  end
  subgraph secrets [Secrets]
    vault[(Vault)]
  end
  subgraph watch [Observation]
    logs[(Logs, metrics, traces)]
  end
  person -->|HTTPS, WSS| nginx
  nginx -->|TLS 1.3| backend
  backend -->|HTTPS| provider
  backend -->|TLS| mail
  backend -->|TLS, 24 h user| postgres
  backend -->|TLS, own keys only| redis
  backend -->|mutual TLS, own topics only| kafka
  backend -->|TLS| rabbit
  backend -->|mutual TLS| vault
  app -.-> logs
  classDef boundary stroke-dasharray: 5 5
  class edge,app,data,secrets,watch boundary
```

All of it runs on one machine: who controls that machine controls everything (`SECRETS-E1`).

## The flows

### `sign-in`: sign-in, session, recovery

```mermaid
sequenceDiagram
  actor P as Person
  participant N as nginx
  participant B as Backend
  participant R as Redis
  participant D as PostgreSQL
  P->>N: name and password
  N->>B: limited for each address
  B->>R: address blocked? device known?
  B->>D: account paused? BCrypt
  B->>D: audit, good or failed
  B->>R: new session, 30 min idle, 12 h at most
  B-->>P: cookie that scripts cannot read
  Note over P,B: recovery and invitations: an e-mail link<br/>with the code in the fragment
```

### `exams`: bookings and grades

```mermaid
sequenceDiagram
  actor S as Student
  actor P as Professor
  participant B as Backend
  participant D as PostgreSQL
  S->>B: book the appeal
  B->>D: open? right course? not my own professor?
  P->>B: grade, from the day of the appeal
  B->>D: my appeal? did they book?
  B-->>S: notification
  S->>B: accept or refuse
  B->>D: booklet, and the outcome is closed
  Note over B,D: every step audited, refusals included
```

### `degree-change`: requests, their attachments and their evaluation

```mermaid
sequenceDiagram
  actor S as Student
  actor P as Professor
  participant N as nginx
  participant B as Backend
  participant D as PostgreSQL
  S->>B: draft: destination, reasons, notes
  B->>D: same level? degree not held yet? somebody else evaluates there? none open yet?
  S->>N: a file, one at a time
  N->>B: 6 MB at most, four at a time
  B->>B: first bytes and name: PDF, JPG or PNG?
  B->>D: a row, never a file under an address
  S->>B: submit
  B->>D: from here on it no longer changes
  P->>B: accept with the recognised exams, or reject
  B->>D: duty held now? not their own? exams of that student, each once, enough CFU?
  S->>B: confirm, within 30 days
  B->>D: one transaction: old career closed, its bookings cancelled, new career with the recognised exams
  Note over S,D: downloads are always saved, never opened in the page
```

The credits already earned of who enrols in a second master follow the same path without a request: the enrollment opens the file, the
professor answers under the same checks, and what is recognised enters the booklet at once.

### `administration`: the administrators' area

```mermaid
flowchart LR
  admin([Administrator]) -->|password, then second factor| backend
  subgraph app [Application]
    backend[Session as ADMIN] --> rule{Rule for this address?}
    rule -->|none| no[Denied]
    rule -->|permission, read now| recent{Critical?}
    recent -->|yes: factor under 5 min| command[Command]
    recent -->|no| command
  end
  command --> audit[(Audit)]
  admin -->|tools| nginx[nginx]
  nginx -->|asks at every request| backend
  nginx --> tools[Kafka UI, Grafana, RabbitMQ, Vault UI]
  classDef boundary stroke-dasharray: 5 5
  class app boundary
```

### `secrets`: from Vault to who uses them

```mermaid
flowchart LR
  subgraph secrets [Secrets]
    vault[(Vault)] --> proxy[Vault Proxy]
  end
  subgraph app [Application]
    backend[Backend]
  end
  subgraph data [Data]
    postgres[(PostgreSQL)]
    kafka[[Kafka]]
  end
  backend -->|client certificate| proxy
  vault -->|makes a user, 24 h at most| postgres
  backend -->|that user| postgres
  backend -->|client certificate| kafka
  vault -->|every night, encrypted| copy[(Copy elsewhere)]
  classDef boundary stroke-dasharray: 5 5
  class secrets,app,data boundary
```

### `events`: domain events and notifications

```mermaid
flowchart LR
  subgraph app [Application]
    command[Command] -->|same transaction| outbox[(Outbox)]
    inbox[Inbox, once each] --> handler[Handlers]
  end
  subgraph messages [Messages]
    kafka[[Kafka]]
    rabbit[[RabbitMQ]]
  end
  outbox -->|CN=kafka-backend| kafka --> inbox
  ui[Kafka UI] -->|reads only| kafka
  handler --> rabbit -->|own destination, live session| person([Browser])
  handler --> mail([E-mail])
  classDef boundary stroke-dasharray: 5 5
  class app,messages boundary
```

### `evidence`: audit trail, logs, backups

```mermaid
flowchart LR
  backend[Backend] -->|adds and reads| audit
  subgraph trail [Owned by uni_journey_audit]
    audit[(Audit trail)]
  end
  backend -->|personal data masked| logs[(Logs)]
  backend -->|lost record counted| alert[Alert]
  audit --> archive[(Archive, every 5 min)]
  archive -->|encrypted| elsewhere[(Copy elsewhere)]
  archive -->|encrypted| offline[(Copy offline)]
  classDef boundary stroke-dasharray: 5 5
  class trail boundary
```

### `edge`: every request

```mermaid
flowchart LR
  anyone([Anyone]) --> tls[TLS, HSTS]
  subgraph edge [nginx]
    tls --> limit[Limit for each address]
  end
  subgraph app [Backend]
    cap[Cap on the requests in progress] --> session[Session, CSRF]
    session --> list{Address listed?}
    list -->|no| denied[Denied]
    list -->|yes, right role| valid[Input validated]
  end
  limit --> cap
  classDef boundary stroke-dasharray: 5 5
  class edge,app boundary
```

### `release`: from the code to the image

```mermaid
flowchart LR
  author([Author]) -->|pull request| checks[Tests, secrets, code, images, ZAP]
  subgraph github [GitHub]
    checks --> merge[Merge, by a person]
    merge -->|version tag| build[Build]
    build --> sign[Signature: repository, commit, workflow]
  end
  sign --> registry[(Images)]
  registry -->|signature checked, by digest| machine[Our machine]
  classDef boundary stroke-dasharray: 5 5
  class github boundary
```

## Limits

- The risk figures (likelihood x impact) are estimates by who wrote the code. They order the work; they are not a
  measurement, and an outsider may see what we do not.
- A test proves that a control does what its author thought of. It does not prove that no other way exists: that is
  the job of a penetration test, never done here.
- STRIDE looks at one element at a time and can miss an attack made of several small steps.
