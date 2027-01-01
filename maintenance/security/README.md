# Security checks

| Check | Finds | Where |
|---|---|---|
| gitleaks | passwords, keys and tokens in the Git history | PC (`security-check.ps1`), pre-commit hook, CI |
| Semgrep | dangerous patterns in Java, Dockerfiles, Compose, nginx, workflows | PC (`security-check.ps1`), CI |
| CodeQL | data flows from untrusted input to a dangerous call | CI, results in the repository's Security tab |
| Trivy | known vulnerabilities in the image | CI |
| zizmor | workflows an attacker could abuse | CI |
| OWASP ZAP | missing headers, injections and unexpected errors in the running application | PC (`dynamic-scan.ps1`), CI |
| image signature | a published image that is not the one our release built | PC (`maintenance/release/verify-image.ps1`), release ([RELEASING](../../docs/RELEASING.md)) |

```powershell
.\maintenance\security\security-check.ps1                # secrets and code
.\maintenance\security\security-check.ps1 -Only secrets  # seconds
.\maintenance\security\security-check.ps1 -InstallHook   # once per clone: secrets checked before every commit
```

The Semgrep image takes about 1.6 GB of disk (`docker image rm` it if space is short: CI runs the same check).

## A finding

Step by step, with deadlines and how to replace each secret:
[docs/runbooks/security-finding.md](../../docs/runbooks/security-finding.md). In short:

**A secret (gitleaks).** If it was never committed, take it out of the file and commit again. If it was
pushed, treat it as stolen: revoke or rotate it first, then remove it. Deleting it in a new commit is not
enough, because the history keeps it. A false positive goes into `.gitleaks.toml` as one exact value, with
the reason.

**Code (Semgrep, CodeQL).** Fix it. When the code is right, `// nosemgrep: <rule id>` on the line above with
the reason; in the Security tab, dismiss the alert with a comment. A pull request is stopped only by findings
it adds; a scan of the whole code runs on `main`.

### CodeQL on the whole backend (2026-12-28)

| Rule | Findings | Verdict |
|---|---|---|
| `java/log-injection` | 4 | A real weakness (CWE-117): a line break in a client's text could forge a log entry. Fixed for every logger at once, where the text is written (`LogText`, `logback-spring.xml`), not at each call. CodeQL does not read the Logback configuration, so it keeps reporting them: dismiss as "won't fix", mitigated in `LogText`. |
| `java/csrf-unprotected-request-type` | 10 | False positives: GET requests that change no application data. Seven only dispatch a read-only query (the analysis cannot tell which handler a bus resolves by reflection), the others read or refresh the caller's own session. Every other method needs the CSRF token. The rule stays on: a GET that writes would be a real defect. |

Two more of `java/csrf-unprotected-request-type` came on 2026-12-30 with `CurriculumDeskController` (`getDesk`, `getDraft`), false positives
too. The path CodeQL shows goes through the links of the answer: `linkTo(methodOn(Controller.class).createDraft(...))` looks like a call of
the method that writes, but `methodOn` returns a proxy that only records which method was named, to build its address. Expect the same for
every new GET whose answer links to an action, and read the path before dismissing it.
The two of `InstitutionSettingsController` (`get`, `notices`, 2026-12-31) are of this kind, and so is
the one of `RegulationController` (`list`, 2027-01-01).

**An image (Trivy, `-Only images`).** The scan compares the packages in each image of the local stack with the
published vulnerabilities. An image never changes, what is known about it does, so CI repeats the scan every
Monday. It fails for a CRITICAL vulnerability that has a fix:

1. update the image, if a newer one has the fix;
2. otherwise read the advisory: does the image run the vulnerable code, and can an attacker reach it? If not,
   accept it in `accepted-image-risks.yaml` with the reason and an end date, about three months away at most. After that
   date the scan fails again: an acceptance is a decision to review, not a silence;
3. if it is reachable and there is no fixed image, take the service off or shield it.

HIGH findings are counted, not blocking. The severity says how bad a flaw is in general (CVSS base score), not
how exposed this system is, and most of these come from a Go or Alpine library that the publisher will update
with the next release. Stopping on each would only teach people to ignore the check.

Measured on 2026-12-28, 20 images: 18 CRITICAL with a fix before, 14 after moving Kafka to 4.3.2 (which fixes
two denial-of-service flaws of the broker), 8 after moving Vault from 1.20 to 2.2.3.

## The dynamic scan (OWASP ZAP)

```powershell
.\maintenance\security\dynamic-scan.ps1             # builds the two images, then scans
.\maintenance\security\dynamic-scan.ps1 -SkipBuild  # again, with the images of the last run
.\maintenance\security\dynamic-scan.ps1 -EdgeOnly   # only headers and cookies
```

It starts a throwaway stack, Compose project `unijourney-dast`, and removes it at the end. The active scan
sends attacks and writes data: never point ZAP at the local stack, let alone at a system of someone else.
Stop the local stack first (`docker compose -f docker/compose.yaml stop`), the two together do not fit on
a small machine. ZAP's image takes about 3.5 GB of disk. CI runs the scan every Monday and on the pull requests
that touch nginx, the web layer or the security configuration.

| Part | What it does | Fails on |
|---|---|---|
| edge (`zap/edge.yaml`) | reads the answers of nginx to ordinary requests | an alert from Low up, an unexpected status |
| API (`zap/api.yaml`) | attacks every operation a student and a professor may call | the same, and a read that did not answer 200 before the attacks |
| backend log | reads what the attacks left there | a 5xx or an `ERROR` line |

**An alert.** Fix it. If it is right as it is, add it to `alertFilter` in the plan, by alert reference and as
narrow as possible (parameter, URL), with the reason. **"could not read".** A new endpoint needs a value
that exists in the seed: add it to the role's examples in `dynamic-scan.ps1`. **A server error.** Whatever the
client sends is the client's mistake (4xx). A 5xx is a case nobody thought of: find the line in the log with
`-Keep` and `docker compose -p unijourney-dast logs backend`.

What the first run found (2026-12-28), all fixed:

| Found | Why it matters |
|---|---|
| a sign-in with a username of 300 characters, or a request with U+0000 in a field, left no audit record | the audit trail could be dodged on purpose (CWE-778) |
| U+0000 in a field that reaches a query answered 503, broken percent-encoding 500 | false alarms, and work for the database that a caller can cause at will |
| `__Host-XSRF-TOKEN` (then `XSRF-TOKEN`) without `SameSite` | one defence less against requests from other sites |
| no security headers on `/api/v1/ws`, two of them sent twice under `/api` | a repeated `X-Frame-Options` is not valid |

ZAP reported only the cookie and the WebSocket address as alerts. The first two rows came from the backend's
log, which is why the script reads it: a scanner sees the answer, not what went wrong behind it.

Not covered: the administrators' area (it needs a second factor), sign-in and password reset (attacking them
locks the accounts, which is their job), what only a browser shows (the Playwright tests), and authorization:
ZAP cannot know that an answer was meant for someone else.

## Why these tools, and their limits

Any non-trivial property of what a program does is undecidable (Rice, 1953), so a static analyzer
approximates: it misses defects, reports harmless code, or both. The number of findings therefore says
little about a tool. What counts is measured on known defects, planted on purpose:

| Planted defect (2026-12-28) | Semgrep, public rules |
|---|---|
| SQL built from a request parameter (`JdbcTemplate`) | found |
| SQL built from a request parameter (`Statement`) | found |
| operating system command from a request parameter | found |
| MD5 | found |
| deserialization of a request body | missed |
| request to a URL chosen by the client (SSRF) | missed |

Semgrep matches patterns inside one function and takes seconds, before the push. CodeQL follows data across
methods and files, takes minutes and runs on GitHub. Neither understands authorization: a missing check on
who may see what is covered by `AuthorizationRulesTest` and `EndpointAccessMappingTest`.

Static and dynamic analysis miss different things. The first reads every path of the code but knows neither
the configuration nor the proxy in front; the second sees the real system, but only the paths it manages to
reach. A dynamic scan can therefore pass because it reached nothing: the first attempt here sent tens of
thousands of requests without a valid session, was refused with 401 or 403, and reported almost nothing. Hence the
checks that it is signed in, before and after, and that every read answered.

## Rules switched off for nginx

Reviewed on 2026-12-28; the script excludes them by id.

- `request-host-used`: `$host` comes from the client. The backend never builds a link from it (links use
  `app.frontend.base-url`), so a forged Host changes nothing.
- `possible-nginx-h2c-smuggling`: the `Upgrade` header is forwarded for WebSockets. The backend answers over
  TLS, where the cleartext HTTP/2 upgrade does not exist; Grafana sits behind `auth_request`; the third
  location is the Angular dev server, local only.
- `missing-internal`: the two locations with a variable `proxy_pass` are Vault's UI and API, public on purpose
  and guarded by `auth_request`; the upstream is a constant.
- `missing-ssl-version`: the protocols are set in the included `tls.conf`, which the rule does not read.
