# Security decisions

What OWASP ASVS 5.0.0 asks an application to have written down, in one place. Requirement by requirement:
[asvs.yaml](asvs.yaml). What could go wrong: [threat-model.md](threat-model.md).

## Validation (2.1)

A request is a record with only the fields its action allows. Its command carries the limits (Bean Validation), checked by
`ValidatingCommandBus` before the handler; rules that need more than one field, or the state, are in the aggregates; the
stable ones are repeated by the database ([why](../decisions/db-integrity-constraints.md)). OpenAPI (`/swagger-ui.html`, dev
profile) publishes the limits of every field.

| Limit | Value |
|---|---|
| Grade; final grade | 18 to 30, honours only with 30; up to 110 |
| Booking | until the day before the appeal, once, only for a course of the study plan not passed yet |
| Grade recorded | from the day of the appeal, only for who booked, only by its professor |
| Page of a list | 100 rows |
| Requests in progress; sign-ins | 40; 8 ([error budget](../runbooks/error-budget.md#overload)) |
| Requests from one address | 20 a second; 60 sign-ins and 10 registrations or resets a minute (`docker/nginx/nginx.conf`) |
| Request to change degree course | one open for each student; reasons and notes 2000 characters each; once accepted, 30 days to confirm it (`DegreeChangeRequest.CONFIRMATION_TIME`) |
| Attachments | five for a request, 5 MB each, PDF, JPG or PNG, in the draft only |
| Logo of the university | one, 256 KB, 1024 pixels a side, PNG or JPG |
| Notices of the university | 50 kept, 300 characters for each language |
| Uploads | 4 at once, 30 a minute from one address |
| Wrong passwords, codes, PINs | [sign-in](../runbooks/sign-in.md), [second factor](../runbooks/second-factor.md) |

## Files from outside (5.1)

Two places take them: the attachments of a request to change degree course, and the logo of the university.

The attachments:

- **What is accepted**: PDF (`.pdf`), JPEG (`.jpg`, `.jpeg`), PNG (`.png`). The first bytes of the content decide, and the extension must
  agree; the type declared by the browser is ignored. No archives, no documents with macros.
- **The name** loses its path and the characters nobody sees, among them the one that shows the rest from right to left.
- **Where they are**: in the database, with the request. They commit and roll back with it, are in the same backups and are
  deleted with it. With many more files an object store would cost less, and a job would have to keep the two in step.
- **Who reads them**: the student who sent them and, once the request is submitted, the professors entrusted with the requests for that degree
  course, as long as they are. They are saved, never shown inside our pages.
- **No antivirus**: a risk accepted with a date (`CHANGE-T3`). Whoever opens an attachment treats it as any file received by e-mail.
- **How long**: a year after the request is closed (`app.privacy.degree-change-retention`), like the drafts nobody touches.

The logo, sent by an administrator with the panel of the profile and shown to everybody, in the pages and in the certificates:

- **What is accepted**: PNG and JPEG, decided by the content (`Logo`). No SVG: it is a document that may hold scripts.
- **It is opened when it arrives**, after its size and its sides: a small file can unfold into gigabytes of pixels, and a broken one would
  stop every certificate. The browser receives it with the type we found, and `nosniff`.
- **Where it is**: in the database, one row. A new one replaces it.

## Ways to sign in (6.1.3)

| Way | Factors | Administrator area |
|---|---|---|
| E-mail and password | one | after the second factor |
| Google (OpenID Connect) | one: what Google asks is not our business | after the second factor |
| GitHub (OAuth 2.0 and its API) | one | after the second factor |

All three end in `AccountSessionService`, which starts the session and decides the role: there is no other way in. The second
factor is a passkey, a code of an authenticator app, or a recovery code. No secret questions, no codes by SMS.

Spring Security does the protocol: `state` and `nonce` tied to the session that started, ID token signed by Google (RS256),
for us (`aud`), not expired. The providers' tokens stay in the backend, are used once to read who the person is, and are given
to nobody. The provider's identifier opens the account; the verified address only links it the first time.

## Sessions (7.1)

- 30 minutes idle and 12 hours in all. NIST SP 800-63B-4 allows 24 hours with one factor: 12 is one working day.
- **As many sessions as one wants.** Phone, computer and classroom together are normal, and a limit would let whoever has the
  password throw the holder out. The sessions of an account end all together when the password changes.
- Our session and Google's are separate. Signing out here leaves Google signed in: on a shared computer both are needed.

## Who sees and changes what (8.1)

Which role opens which address: `src/main/resources/path/paths-by-role-mappings.json`, and for the administrators
`AdminAreaAuthorizationManager`. Within an address:

| Data | Student | Professor | Administrator |
|---|---|---|---|
| Own address and phone | reads, changes | reads, changes | reads, changes |
| Own name, birth date, tax code or document, e-mail | reads | reads | reads |
| Others' personal data | nothing | name and register of who booked their appeals | with the panel for it |
| Grades | own: reads, accepts or refuses | own appeals: records | reads |
| Study plan | own: reads, swaps free courses | nothing | reads |
| Requests to change degree course, attachments | own: writes, submits, withdraws, confirms once accepted | with the duty for the destination: reads those submitted, with the exams passed; accepts or rejects, never their own | gives the duty |
| Degree of another university | own: declares, corrects until it is verified | nothing | reads, verifies or rejects, with the panel of the students |
| Curricula | reads those offered | with the duty for the degree course: writes, publishes, withdraws | gives the duty |
| Profile of the university, notices | reads | reads | changes, with the panel for it |
| Regulations | follows them | follows them | writes those still to begin, with the panel for it |
| Passwords and codes | changes, never reads | changes, never reads | starts a reset, never reads nor chooses |
| Audit trail | own actions, in the data export | own actions, in the data export | reads, with the panel for it |

## Data by level (14.1)

| Level | Which | What it needs |
|---|---|---|
| **Secret** | passwords, keys, codes, sessions, second factors | hashed, or encrypted with a key kept elsewhere; never in a log, in an address or in an answer |
| **Personal** | name, tax code, number of a foreign document, address, phone, birth date, degree of another university, career, grades | TLS everywhere; masked in the logs; `no-store` in the browser; copies that leave the machine encrypted; two years after the account is closed they are removed (exam records stay, by law) |
| **Public** | degree courses, courses, password rules, profile and notices of the university | integrity only: may be cached |

## Keys and algorithms (11.1)

| Key | Algorithm | Lives in | Replaced |
|---|---|---|---|
| Certificates of the services | ECDSA P-256, SHA-256, TLS 1.3 | `docker/tls`, one for each service | every 180 days, `new-dev-certs.ps1` |
| Our CA | as above, with a passphrase | off the services | by hand; with it every certificate |
| Certificates in the cluster | ECDSA P-256, TLS 1.3 | Kubernetes Secrets, encrypted in the cluster's database | cert-manager, by itself: they last 90 days, renewed after 60 |
| Authority of each environment in the cluster | ECDSA P-256 | a Secret of that environment, never outside; what it signs is worth nothing in the others | after 10 years, by hand |
| Authority of an environment's page, on this PC only | ECDSA P-256, limited to that page's name | a Secret of that environment | after 10 years, by hand |
| Public certificate | as the authority gives it | nginx | by ACME ([https.md](../https.md)) |
| Authenticator apps' secrets | AES-256-GCM, bound to the account | Vault (`MFA_ENCRYPTION_KEY`) | **never**: it would need new enrolments |
| Authenticator app codes | HMAC-SHA-1, 160 bits (RFC 6238) | encrypted, in the database | by the holder |
| Passkeys | public key only, chosen by the device | database | by the holder |
| Passwords | bcrypt, cost 10 | database | by the holder |
| Links by e-mail | 256 random bits, stored as SHA-256 | database | used once |
| Sessions, CSRF, known device | 256 random bits | Redis, or the browser | at every sign-in; the device after 90 days |
| Off-site backups | AES-256 (pgBackRest), XSalsa20-Poly1305 (rclone) | Vault | [backup runbook](../runbooks/backup-and-restore.md) |
| Offline backup | age, X25519 with ML-KEM-768 | off the machine, public key in the repository | by hand |
| Vault itself, one for Compose and one for the cluster | AES-256-GCM | Raft storage; unseal keys off the machine | `vault operator rekey` |

A key has one use and one owner. If one is known to somebody else: [security finding](../runbooks/security-finding.md).
Only libraries of the JDK, OpenSSL, Spring Security and of the tools above: no cryptography of our own. For the day
quantum computers break elliptic curves, what matters first is what somebody could copy today and read then: the offline backup is ready,
the connections depend on the versions of TLS libraries.

## Who the application talks to (13.1)

Inside: the diagram in [threat-model.md](threat-model.md). Outside, only:

| Whom | Why | If it does not answer |
|---|---|---|
| `accounts.google.com`, `oauth2.googleapis.com`, `www.googleapis.com`, `openidconnect.googleapis.com` | sign-in with Google | that way in is closed, the password works |
| `github.com`, `api.github.com` | sign-in with GitHub | the same |
| The mail server of the configuration | e-mails | they wait and are tried again |

In the cluster the network enforces this list: `egress.allowed` in `deploy/chart/values.yaml`, theory in
[kubernetes.md](../runbooks/kubernetes.md#the-network). `accounts.google.com` is not in it because only the browser goes there.

Nobody using the application can make it call an address of their choice.

## What costs a lot (15.1.3)

| What | Why | Protection |
|---|---|---|
| Checking a password | bcrypt is slow on purpose | 8 at once; limits for each address |
| Making a PDF | layout and fonts | only one's own, counted among the 40 requests in progress |
| Lists and searches | the database | pages of 100 rows, indexes |
| Sending e-mails to many | the mail server | in the background, from the outbox |

## What is written down, and where (16.1)

| Record | What | Kept | Who reads |
|---|---|---|---|
| Audit trail (`audit.audit_event`) | sign-ins, every command, refused ones too: who, what, when, from where | 5 years, never less than one | administrators with the panel; each person their own |
| Backend log (files, then Loki) | errors, 401 and 403, with the request's id; addresses, tax codes and documents masked | files 30 days, Loki 3 days | administrators, Grafana |
| nginx access log | method, path without query, status, address | Loki 3 days | administrators, Grafana |
| Vault audit | every request, secrets as HMAC | Loki 3 days | administrators, Grafana |
| Metrics (Prometheus) | numbers, no personal data | 35 days, 4 GB at most | administrators, Grafana |
| Traces (Tempo) | path and times of a request | 7 days | administrators, Grafana |

In the cluster the same, for each environment by name, except Vault's audit log and the backend's files: the first stays in Vault's
pod, the others do not exist. There Grafana has one administrator, with a password from Vault.

Times carry their offset from UTC. The clocks are the host's: Docker's containers share it.
