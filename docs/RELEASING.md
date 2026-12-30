# Releasing

Versions follow [Semantic Versioning](https://semver.org): `MAJOR.MINOR.PATCH`.

- **PATCH**: bug fixes only (`1.4.2` -> `1.4.3`)
- **MINOR**: new features, backwards compatible (`1.4.3` -> `1.5.0`)
- **MAJOR**: breaking changes to the API or to the data that need a coordinated upgrade

Backend and frontend are released separately, each from its own repository, with the same
procedure. When a change needs both, release the backend first.

Every merge into the working branch also goes to staging by itself ([kubernetes](runbooks/kubernetes.md#staging)): its images
are signed by `staging.yml`, not by `release.yml`, so `verify-image.ps1` never takes one for a release. From there a pull request
promotes the same images to the simulated production ([kubernetes](runbooks/kubernetes.md#production)). The numbered versions below are for
who runs UniJourney somewhere else, with Compose or by hand.

## Steps

1. Align `main` to the working branch (`uni-journey-backend-v2`; CI, CodeQL and the end-to-end tests must
   be green). Give pull requests clear titles: they become the release notes.
2. Tag `main` and push the tag:

   ```powershell
   git switch main
   git pull --ff-only
   git tag -a v1.5.0 -m "UniJourney backend 1.5.0"
   git push origin v1.5.0
   ```

3. The `Release` workflow then:
   - backend: sets the Maven version from the tag, runs the full test suite, scans the image with
     Trivy (fixable CRITICAL vulnerabilities stop the release);
   - frontend: lint and unit tests, then the same image scan;
   - builds and pushes `ghcr.io/alexpetrus89/uni-journey-<backend|frontend>` tagged `1.5.0`,
     `1.5` and `latest`, with the SBOM (the list of the packages inside);
   - signs the provenance of the image and verifies it as a user would (below): if that fails, no
     GitHub Release is created;
   - creates the GitHub Release with notes generated from the merged pull requests.

4. First release only: a new package on GitHub may start private. If so, make it public in the package's
   settings (*Package settings > Change visibility*), or nobody without a login can pull or verify it.
5. Verify the image, then deploy it by the digest the script prints, never by `:latest`:

   ```powershell
   .\maintenance\release\verify-image.ps1 -Version 1.5.0                   # backend
   .\maintenance\release\verify-image.ps1 -Version 1.5.0 -Image frontend
   .\maintenance\release\verify-image.ps1 -Version 1.5.0 -Start            # verify, then run it locally
   ```

   `-Start` needs the stack without Spring Boot on the host (`.\start.ps1 -InfraOnly`).

## Signature and provenance

The scans look for defects in what we build. The signature protects the way from there to whoever runs
it: a registry account taken over, or a tag moved to another image, would otherwise go unnoticed.

**What is signed.** A statement in the in-toto format with the SLSA provenance: "the image with this
digest was built by this workflow, from this commit, for this tag". The digest is a SHA-256 of the image
index, which holds the digests of everything below it (a Merkle tree): one signature covers the image,
its SBOM and BuildKit's build record. Changing one byte of any of them changes the digest at the root.

**Who signs.** The workflow, not a person, and without a stored key (Sigstore, "keyless"). GitHub issues a
token that says which workflow runs for which tag; Sigstore's certificate authority (Fulcio) exchanges it
for a certificate on a key pair made for this one signature and valid ten minutes; the key is then thrown
away. The signature is written to a public append-only log (Rekor), which proves that it was made while the
certificate was valid. The log holds repository, workflow, commit and digest, all public already, and its
entries cannot be deleted.

**What the script checks.** Certificate chain, presence in the log, digest, and that the signer is exactly
`release.yml` of our repository at the tag `v<Version>`. "Signed by somebody" would be worthless: anyone
can get a Sigstore signature. Tried on 2026-12-28 with a public image signed the same way:

| Image | Result |
|---|---|
| signed by the expected workflow and tag | accepted |
| not signed | refused |
| modified, with the original's signature copied next to it | refused: the digest is not the signed one |
| signed by another repository | refused: other identity |
| older signed release under a newer version's tag | refused: other tag |

**Alternatives.** A cosign key kept in Vault works for private repositories too, but it is one more secret to
protect, rotate and hand to CI, and a stolen one signs anything. Docker Content Trust is being retired by Docker.

**What it does not prove.** That the code is good: a signed image can have a vulnerability, or come from a
commit nobody reviewed. Whoever can push a `v*` tag can have an image signed, so protect those tags with a
ruleset on GitHub. The build reaches SLSA Build level 2 (signed provenance from a hosted builder); level 3 also
wants the signing isolated in a reusable workflow that the repository's own steps cannot influence.

## Database migrations

A release that adds Flyway migrations is applied by starting the new backend: Flyway runs them
before the application accepts traffic. Migrations must stay compatible with the previous
version of the application for one release (add columns first, drop them in a later release),
so that a rollback to the previous image keeps working.

## Rollback

Deploy the previous image tag: it works on the newer schema, because migrations only add
([Releasing while people work](runbooks/release.md), checked by `release-check.yml`). Flyway never runs
migrations backwards: if the faulty release damaged data, restore from the backup taken before the release (see
`runbooks/backup-and-restore.md`).
