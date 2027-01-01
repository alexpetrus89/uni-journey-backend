# Architecture

UniJourney from the outside in. First two levels of the [C4 model](https://c4model.com): the *context* (who uses it, what it
talks to) and the *containers* (the programs and stores it is made of; a C4 container is anything that runs on its own, in
Docker or not). Then three views of what is hardest to read from the code: the main [data](#data), [the life of an
exam](#the-life-of-an-exam) and [the journey of an event](#the-journey-of-an-event). Last, where it all runs: [the
cluster](#the-cluster).

The other views are where they are used:

- the modules inside the backend and their layers: [`CLAUDE.md`](../CLAUDE.md), checked by `ModularityTests` and `HexagonalArchitectureTest`;
- the flows and their trust boundaries: [threat model](security/threat-model.md);
- how to run it: [the local Kubernetes cluster](runbooks/kubernetes.md), [more than one instance](runbooks/multiple-instances.md).

**When to change this page**: a new kind of user, an outside system, a program or a store added or removed; a key or a relation
between the tables shown; a rule on bookings, grades or events; a namespace or a program of the cluster. Not for a version, a port or a class.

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

## Data

The main tables of careers and exams. Accounts' credentials, notifications, events and the audit trail are left out,
as are most columns: the migrations in `src/main/resources/db/migration` are the source.

```mermaid
erDiagram
  users ||--o{ students : "has careers"
  users ||--o| professors : "may teach"
  users ||--o| external_degrees : "declares"
  degree_courses |o--o{ students : "enrols"
  students ||--|| study_plans : "follows"
  study_plans }o--o{ courses : "lists"
  study_plans ||--o{ study_plan_slots : "leaves to choose"
  study_plan_slots |o--o| courses : "filled by"
  degree_courses ||--o{ curricula : "may offer"
  curricula }o--o{ courses : "asks for"
  curricula ||--o{ curriculum_slots : "leaves to choose"
  curricula |o..o| curriculum_drafts : "rewritten by"
  degree_courses ||--o{ curriculum_drafts : "being written for"
  degree_courses ||--o{ courses : "offers"
  professors |o--o{ courses : "teaches"
  professors ||--o{ professor_duties : "entrusted with"
  degree_courses ||--o{ professor_duties : "looked after through"
  students ||..o{ degree_change_requests : "asks to leave through"
  degree_courses ||--o{ degree_change_requests : "asked for in"
  degree_change_requests ||--o{ degree_change_attachments : "comes with"
  degree_change_requests ||--o{ degree_change_recognitions : "accepted with"
  examinations ||--o{ degree_change_recognitions : "counts in"
  module_results |o--o{ degree_change_recognitions : "counts alone in"
  courses ||--o{ degree_change_recognitions : "counted as passed by"
  students ||..o| credit_recognitions : "opened by enrolling in"
  credit_recognitions ||--o{ credit_recognition_exams : "answered with"
  examinations ||--o{ credit_recognition_exams : "counts in"
  module_results |o--o{ credit_recognition_exams : "counts alone in"
  courses ||--o{ credit_recognition_exams : "counted as passed by"
  courses ||--o{ course_modules : "may be split into"
  courses ||--o{ course_prerequisites : "waits for"
  courses ||--o{ examination_appeals : "examined in"
  course_modules |o--o{ examination_appeals : "examined in"
  examination_appeals ||--o{ examination_appeal_registers : "collects"
  students ||--o{ examination_appeal_registers : "books"
  examination_appeal_registers ||--o| examination_outcomes : "gets"
  students ||..o{ examinations : "has in the booklet"
  courses |o--o{ examinations : "recorded as"
  course_modules ||--o{ module_results : "passed as"
  examinations |o--o{ module_results : "made of"
  users {
    uuid id PK
    varchar tax_code UK "a placeholder when there is a document"
    varchar document_kind "PASSPORT, NATIONAL_ID"
    varchar document_country
    varchar document_number
  }
  external_degrees {
    uuid account_id PK, FK
    varchar university
    varchar title
    date awarded_on
    varchar grade "as written there"
    varchar status "DECLARED, VERIFIED, REJECTED"
    bigint version
  }
  students {
    uuid id PK "the career"
    uuid account_id FK
    varchar register UK
    varchar status "ACTIVE, GRADUATED, TRANSFERRED"
    date enrolled_on
    integer entry_year
  }
  professors {
    uuid id PK, FK
    varchar professor_code UK
  }
  courses {
    uuid id PK
    integer cfu
    integer semester "1, 2"
    varchar professor_code FK
  }
  study_plans {
    uuid study_plan_id PK
    varchar curriculum "its name, a copy"
  }
  study_plan_slots {
    uuid id PK
    integer year_of_study
    integer cfu
    uuid course_id "empty until chosen"
  }
  curricula {
    uuid id PK
    varchar name
  }
  curriculum_slots {
    uuid id PK
    integer year_of_study
    integer cfu
  }
  curriculum_drafts {
    uuid id PK "that of the curriculum, no foreign key"
    jsonb content "courses and slots"
    bigint version
  }
  professor_duties {
    varchar duty PK "CURRICULA, DEGREE_CHANGES, CREDIT_RECOGNITIONS"
    uuid degree_course_id PK, FK
    uuid professor_id PK, FK
  }
  course_prerequisites {
    uuid course_id PK, FK "the exam that waits"
    uuid prerequisite_id PK, FK "the one that comes first"
  }
  examination_appeals {
    bigint examination_appeal_id PK
    uuid course_id FK
    uuid module_id FK "integrated courses only"
    date date
  }
  examination_appeal_registers {
    bigint examination_appeal_id PK, FK
    varchar register PK, FK
  }
  examination_outcomes {
    bigint outcome_id PK
    integer grade "0-30"
    boolean graded
    boolean accepted "closed by the student"
  }
  examinations {
    uuid id PK
    varchar register "no foreign key"
    integer grade "18-30"
    varchar course_name_snapshot
    varchar recognized_from "exams of another career"
  }
  degree_change_requests {
    uuid id PK
    uuid account_id FK
    varchar register "the career to leave"
    varchar status
  }
  degree_change_attachments {
    uuid id PK
    varchar type "PDF, JPEG, PNG"
    bytea content
  }
  degree_change_recognitions {
    uuid request_id UK, FK
    uuid examination_id UK, FK
    uuid module_result_id UK, FK "null: the whole exam"
    uuid course_id UK, FK "of the plan asked for"
  }
  credit_recognitions {
    uuid id PK
    uuid account_id FK
    varchar register UK "the new career"
    varchar status "OPEN, RECOGNIZED, REJECTED"
  }
  credit_recognition_exams {
    uuid recognition_id UK, FK
    uuid examination_id UK, FK "of another master"
    uuid module_result_id UK, FK "null: the whole exam"
    uuid course_id UK, FK "of the new plan"
  }
  institution {
    boolean only_row PK "always true: one row"
    varchar name
    varchar color
    varchar language "of the e-mails"
    bytea logo
    bigint version
  }
  institution_notices {
    uuid id PK
    varchar text_it
    varchar text_en
    date starts_on
    date ends_on
  }
  regulations {
    integer first_year PK "holds until the next one"
    varchar first_semester_end "MM-dd"
    integer bachelor_max_exams "20 at most, by law"
    integer module_validity_years
    bigint version
  }
  module_results {
    uuid id PK
    varchar register "no foreign key"
    integer grade "18-30"
    integer academic_year
    integer valid_through "null: academic_year"
  }
```

- One installation serves one university: its **profile** (`institution`) is a table with a single row, and nothing refers to it. An identifier of
  the university in every table would hold the same value everywhere. Name, colour, logo, contacts and language reach the pages, the e-mails and
  the documents from there (`InstitutionDirectory`), so another university is another installation of the same program, not another program.
- What a university decides about its teaching is a **regulation** (`regulations`): last days of the lectures, limits of a curriculum, thresholds. A
  row has a first academic year and no last one, so two can neither overlap nor leave a gap, and it no longer changes once it has begun. Hence no career
  refers to a regulation: the year of enrollment always leads to the same one. The limits of the law are checked by the domain and by the database.
- A person is identified by an Italian tax code or by a **document of another country** (kind, country, number: a number alone is unique only within who
  issued it). `PersonalId` is one type with one text, `PASSPORT FR 12AB34567`, which is what the API carries in `taxCode`. `tax_code` stays mandatory
  and unique: with a document it holds a placeholder made from its hash, which the version before this one can still read.
- A **degree of another university** (`external_degrees`) belongs to the person and not to a career. Declaring one lets a student into a master at
  once; the administration verifies it later, and answers only on the version it has read. Its grade is a text: scales differ, and nothing is computed with it.
- A row of `students` is a **career**: one person may have several, each with its own register number and study plan.
  `TRANSFERRED` closes a career left for another degree course. The next one may start from a later year (`entry_year`), and its booklet says
  which exams were recognised and from what (`recognized_from`).
- A **curriculum** is a template: enrolling copies its courses and its elective slots into the study plan, which then belongs to the
  student. No key goes from the plan to the curriculum, so changing one never changes who is already enrolled. A slot is a free choice or
  limited to a group of courses (`curriculum_slot_options`, `study_plan_slot_options`); the degree needs every slot filled.
- A **draft** (`curriculum_drafts`) is a curriculum being written, new or not. It may break the rules, so it stays apart from what is offered:
  publishing checks the rules (`CurriculumRules`) and replaces the curriculum in one transaction.
- A **duty** (`professor_duties`) lets a professor do something for one degree course: build its curricula, or evaluate who asks to move
  to it. It is a permission on a resource, not a role, given by the administrators and read again at every request.
- A **request to change degree course** (`degree_change_requests`) is a draft until the student submits it, then it no longer changes. One open
  request for each account (a partial unique index). The files are rows too, so that they live and die with the request.
  An accepted one names the exams that are recognised and the courses they count for; the grade is computed from the booklet when it is shown.
  An integrated exam is recognised module by module, and a large exam may count for several courses, as long as it has CFU for all of them.
  Confirming it closes the career and opens another in one transaction; the recognised exams become rows of the new booklet.
- A file on the **credits already earned** (`credit_recognitions`) opens by itself, in the transaction of the enrollment, when somebody who
  has a master enrols in another with exams they have already passed. A professor with the duty answers once: the recognised exams become rows
  of the new booklet at once, with no confirmation, because the career has already started and nothing is lost.
- An outcome refers to a **booking** (appeal and register together), so nobody is graded without one.
- The booklet (`examinations`) copies names and grade, and holds the register without a foreign key (the dotted line): it is
  a historical record, and must not change when a course does.

## The life of an exam

One student and one appeal. The rules are in `ExaminationAppeal`, `ExaminationOutcome` and `IntegratedExamProgress`.

```mermaid
stateDiagram-v2
  state "Open for booking" as Open
  state "Booked" as Booked
  state "Graded, waiting for the student" as Graded
  state "Module passed, others missing" as Module
  state "In the booklet" as Booklet
  state "Closed without a record" as Closed
  [*] --> Open : the professor schedules the appeal
  Open --> Booked : the student books, before the day
  Booked --> Open : the student cancels, before the day
  Booked --> Graded : the professor records the result, from the day on
  Graded --> Graded : the professor corrects it
  Graded --> Booklet : the student accepts (18 or more)
  Graded --> Module : the student accepts the grade of a module
  Graded --> Closed : the student refuses it, or takes note of a fail or an absence
  Module --> Booklet : last module accepted, all still valid
  Module --> Closed : its last academic year ends
  Booklet --> [*]
  Closed --> [*]
```

A student can book only the appeals held **after the lectures of the course's semester**, in the year the course has in the study plan
(`LectureCalendar`): so no exam of a later year, and none before its lectures are over. The date of the appeal counts, not that of the
booking. The academic year of enrollment, that year and the semester (`courses.semester`, or the module's own) give the day; the
last days of lectures are those of the regulation in force in that year, the same for every student.

A passed **module** counts for the academic years that the regulation of the student's enrollment says (one, in the initial regulation). Its last year is
written with the grade (`valid_through`): a promise made to the student, which a later regulation does not touch.

The **prerequisites** of the exam must be in the booklet too (`course_prerequisites`, changed by an administrator). One that is not in the
student's plan is not asked for. A new prerequisite does not touch the bookings already made. The prerequisites of a degree course are a directed graph
and must stay **without cycles**, or some exams could never be taken: `PrerequisiteGraph` refuses the edge that closes one, holding a
lock on the degree course, because two administrators adding opposite edges at once would each see a correct graph.

A student who entered a master with a degree of **another university** books nothing until the administration has verified it (`ConditionalEnrollments`),
nor can graduate. The enrollment is valid meanwhile: the lectures do not wait for an office to answer.

The states are not a column: they follow from the date, the booking and two flags of the outcome (`graded`, and `accepted`,
which means closed by the student, whichever way). Being derived, they cannot contradict the data.

## The journey of an event

From a booking to its notification. The four backend columns are parts of the same program.

```mermaid
sequenceDiagram
  actor S as Student
  participant B as Backend: booking
  participant P as PostgreSQL
  participant R as Backend: relay
  participant K as Kafka
  participant N as Backend: notifications
  participant D as Backend: delivery
  S->>B: books an appeal
  rect rgb(232, 243, 236)
    Note over B,P: one transaction
    B->>P: booking
    B->>P: event in the outbox
  end
  B-->>S: booked
  loop every 5 seconds
    R->>P: takes the waiting events (SKIP LOCKED)
    R->>K: publishes the event
    K-->>R: written on the replicas (acks=all)
    R->>P: marks it sent
  end
  K->>N: hands over the event, at least once
  rect rgb(232, 243, 236)
    Note over P,N: one transaction
    N->>P: event id in the inbox: a duplicate stops here
    N->>P: notification, one delivery per channel
  end
  N-->>K: confirms the reading
  loop every 5 seconds
    D->>P: takes the waiting deliveries
    D->>S: live, if connected (RabbitMQ, WebSocket)
    D->>S: e-mail (SMTP)
    D->>P: outcome, or a new attempt in a minute
  end
```

- Booking and event are saved together, so there is never one without the other (transactional outbox).
- Kafka may hand over an event twice: the inbox makes the second time harmless.
- An event that keeps failing goes to the dead letter topic after five retries and raises an alert.
- E-mail is delivered at least once: a crash between sending and noting it down may send it again.

## The cluster

![Namespaces and programs of the Kubernetes cluster, with the path of a page, of a new version, of secrets and certificates](images/kubernetes.png)

- **Desired state**: nobody orders the cluster to do something. Git describes how it must be; Flux and Kubernetes compare that with
  what is there and remove the difference, forever. A crashed pod, a new version and a change made by hand are the same case.
- **Pull, not push**: Flux reads GitHub from inside. GitHub has no key to the cluster, so whoever took GitHub would still have to
  get past the signature guard.
- **Built once, promoted**: `production` runs the very images that ran in `staging`, moved there by a merged pull request.
- **Least privilege**: in the environments, `platform` and `observability` a connection that is not written in the rules is refused, both ways.

Reasons, choices and commands: [runbook](runbooks/kubernetes.md). The picture is made from [`images/kubernetes.html`](images/kubernetes.html): change that,
then redraw it with the command at its top.
