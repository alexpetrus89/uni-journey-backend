# Releasing

Versions follow [Semantic Versioning](https://semver.org): `MAJOR.MINOR.PATCH`.

- **PATCH**: bug fixes only (`1.4.2` -> `1.4.3`)
- **MINOR**: new features, backwards compatible (`1.4.3` -> `1.5.0`)
- **MAJOR**: breaking changes to the API or to the data that need a coordinated upgrade

Backend and frontend are released separately, each from its own repository, with the same
procedure. When a change needs both, release the backend first.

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
   - frontend: lint and unit tests;
   - builds and pushes `ghcr.io/alexpetrus89/uni-journey-<backend|frontend>` tagged `1.5.0`,
     `1.5` and `latest`, with SBOM and provenance attestations;
   - creates the GitHub Release with notes generated from the merged pull requests.

4. Deploy by pinning the exact version (`:1.5.0`), never `:latest`.

## Database migrations

A release that adds Flyway migrations is applied by starting the new backend: Flyway runs them
before the application accepts traffic. Migrations must stay compatible with the previous
version of the application for one release (add columns first, drop them in a later release),
so that a rollback to the previous image keeps working.

## Rollback

Deploy the previous image tag. Flyway never runs migrations backwards: if the faulty release
changed data, restore from the backup taken before the release (see
`runbooks/backup-and-restore.md`).
