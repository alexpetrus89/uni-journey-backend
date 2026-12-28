# A security check reports something

What to do, in which order. How each tool works, how to run it, and how to record an exception for it:
`maintenance/security/README.md` in this repository and in the frontend's.

## First five minutes

| What is red | Go to |
|---|---|
| gitleaks, GitHub's push protection or secret scanning | [A secret is out](#a-secret-is-out) |
| Semgrep, CodeQL, ESLint, OWASP ZAP | [A defect in our code](#a-defect-in-our-code) |
| Trivy, a Dependabot security alert | [A known vulnerability](#a-known-vulnerability) |
| news that a library, an image or a GitHub Action was tampered with | [A malicious dependency](#a-malicious-dependency) |
| `verify-image.ps1` refuses an image | [An image that does not verify](#an-image-that-does-not-verify) |
| the check itself failed (network, timeout, expired exception) | read its log: nothing was checked, which is not the same as nothing found |

Two rules for all of them:

- **The repositories are public.** Do not describe an open hole in a pull request, an issue or a commit message.
  Fix it, release it, then explain.
- **Never make a check green by switching it off.** An exception names one finding, the reason and, for an image, the day it
  ends.

## How soon

The severity (CVSS) says how bad a flaw is in general. What counts here is whether the code runs and who can
reach it. Targets:

| Situation | Fixed or shielded within |
|---|---|
| a valid secret is public, or a dependency is malicious | now |
| exploitable without signing in, or already exploited ([CISA's list](https://www.cisa.gov/known-exploited-vulnerabilities-catalog)) | 2 days |
| exploitable by a signed-in user | 2 weeks |
| only administrators can reach it, or the code never runs here | next regular update; record the reason |

If it cannot be fixed in time, shield it: stop the service, or close its path in nginx.

## A secret is out

Copies of a public repository are made within minutes, so a pushed secret counts as stolen even if the commit
is deleted. Order matters: **revoke, look, clean**.

1. **Revoke** it (table below). Never pushed? Take it out of the file, commit again, and stop here.
2. **Rotate together everything the same person or machine could read**, and check that the old values are refused.
   In March 2026 Trivy's maintainers rotated after a first theft, but not all at once: with a token still valid
   the attacker read the new secrets.
3. **Look for use**: Vault's audit log (`docker logs unijourney-vault`), the application's audit trail, sign-ins
   on GitHub and Google.
4. **Clean** the file. Rewriting the public history is optional: it does not undo the leak.
5. Personal data may have been read? See the GDPR step in
   [disaster recovery](disaster-recovery.md#ransomware): 72 hours.

| Secret | How to replace it |
|---|---|
| backend's database user | nothing to replace, it lasts minutes: `vault lease revoke -sync -prefix database/creds/uni-journey-backend`, then restart the backend |
| Vault's own database user (`vault_admin`) | `vault write -force database/rotate-root/uni-journey` |
| Redis | [Rotating a password](redis-sentinel.md#rotating-a-password) |
| RabbitMQ | the user is created on the first start only: `docker exec -it unijourney-rabbitmq rabbitmqctl change_password <user>` (asks for the new value), then the same value in `secret/uni-journey/rabbitmq` with `vault kv patch`, then recreate `rabbitmq-secrets` and restart the backend |
| Google client secret, SMTP password | new one at the provider, `vault kv patch`, restart the backend, delete the old one at the provider |
| system PIN | `vault kv patch secret/uni-journey/backend SYSTEM_CONTROL_PIN=-` (value on stdin), restart the backend |
| `MFA_ENCRYPTION_KEY` | harmful only with a copy of the database. It cannot be rotated on its own: new key, then reset every administrator ([second factor](second-factor.md#the-key-is-lost)) |
| Vault token | `vault token revoke <token>`; the root token: [Root token lost](disaster-recovery.md#root-token-lost) for a new one |
| Vault unseal keys | `vault operator rekey` |
| a TLS key of `docker/tls` | `.\docker\tls\new-dev-certs.ps1 -Force`, then recreate the containers |
| the development CA's key | new CA, every certificate again, and remove the old CA from the trusted ones of Windows |
| GitHub token | delete it in GitHub's settings; one of a workflow run expires with the run |
| backup passphrases, age key | new ones, then a new full backup: the old copies stay readable to whoever has them |

`vault` commands: `docker exec -it -e VAULT_TOKEN unijourney-vault vault ...`.

## A defect in our code

1. **Is it true?** Follow the data: can what arrives there come from a user, and is it neutralised on the way?
   A tool that is wrong about one place can be right about another: do not switch off the whole rule.
2. **Write the test first**: it must fail for the reason the tool gives. An attack that a test repeats does not come back.
3. **Fix the cause once.** Four log injections were fixed where the log is written, not in four calls.
4. Look for the same pattern elsewhere: whoever wrote it once may have written it twice.
5. False positive: record it where the README says, with the reason. In GitHub's Security tab, *Dismiss* with a comment.

**A 5xx found by ZAP** is a defect even with no alert: the client can cause it at will. The backend's log says
where.

## A known vulnerability

1. Update to the fixed version, if there is one. Dependabot opens the pull request; a **major** version of
   something that owns data (PostgreSQL, Vault) is a migration, with its own runbook.
2. No fix: does our stack run the vulnerable code, and who reaches it? Then the table above.
3. Not exploitable here: accept it with a reason and an end date (images: `accepted-image-risks.yaml`).
4. **Already released?** The signature of an image says where it comes from, not that it is good, and cannot be
   withdrawn: the vulnerable version keeps verifying. Release a patch version, deploy it, and say so in the notes
   of the old release. If it is dangerous, delete its package version from GitHub.

## A malicious dependency

A vulnerable library has a flaw; a malicious one has already acted. Updating is not enough.

1. Which version, and did we use it? `git log -S '<version>' -- pom.xml package-lock.json .github docker`, and
   the SBOM of the build (artifact of `ci.yml`, or the one next to a published image).
2. Not used: nothing to do. Actions and images are pinned by commit and digest, so a moved tag does not reach us.
3. Used: every machine that installed or ran it is compromised, the PC included. Disconnect it, then
   [A secret is out](#a-secret-is-out) for **everything** that machine could read.
4. Images built in the meantime: delete their versions from GitHub, build again from a clean commit.

## An image that does not verify

Do not start it, and do not try "without the check just this once".

| Message | Likely reason |
|---|---|
| image not found | the version was never released, or the package is still private ([RELEASING](../RELEASING.md)) |
| no matching attestations, with no other detail | not signed: the release stopped before the `sign` job, or the image was pushed by hand |
| `expected SAN value ... got ...` | signed by another workflow, repository or tag: the version tag points to another image |
| digest does not match | the image is not the one that was signed |
| network or timeout | nothing was verified: try again |

For the third and the fourth: open the package on GitHub and see who published that version and when. If it was not the
release workflow, treat the GitHub account as compromised: change the password, close the sessions, delete
tokens and SSH keys, then [A secret is out](#a-secret-is-out).

## Afterwards

Write down, for anything that was real: what was found and by which check, how long it had been there, why nothing
found it earlier, and the test or rule that would. If a secret or personal data was involved, keep the record
even when no notification was due (GDPR art. 33(5)).
