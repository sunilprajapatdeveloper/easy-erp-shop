# CI/CD

| Field | Value |
|---|---|
| Document status | Existing state Verified (no pipelines); design Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Existing state

- **No CI/CD workflows** in the repository. `.github/` exists locally but is git-ignored and contains only tool hook scripts (`appmod`, `java-upgrade`, `modernize`), not workflows.
- No branch protection evidence (GitHub settings not inspected; remote not accessed in Phase 00).
- Releases: none; no tags.
- All verification so far is **local**. Local runs must never be described as hosted CI.

## 2. Proposed pipeline

### 2.1 Pull-request pipeline (fast, required)

| Step | Command / tool | Blocking |
|---|---|---|
| 1 Docs/config validation | Markdown link check; `docker compose -f docker-compose.example.yml --env-file .env.example config -q` | Yes |
| 2 Secret scan | gitleaks (✚ proposed) on diff | Yes |
| 3 Backend compile + tests | `./gradlew clean test` on Ubuntu runner with Docker (Testcontainers) | Yes |
| 4 Schema parity | included in step 3 once P01-007.1 lands | Yes |
| 5 Frontend install | `npm ci` | Yes |
| 6 Frontend lint/type | `npx vue-cli-service lint --no-fix --max-warnings <baseline>`; `tsc --noEmit`; `vue-tsc` later | Yes (after P01-005.1) |
| 7 Frontend build | `npm run build`; fail on new warning categories | Yes |
| 8 Dependency audit | OWASP dependency-check / `npm audit --omit=dev` (✚) | Report-only → blocking on High after triage |

Target duration < 15 min; cache Gradle and npm.

### 2.2 Scheduled / release pipeline (expensive)

| Step | Frequency |
|---|---|
| Full E2E (Playwright) + accessibility | Nightly |
| Container builds + image scan (e.g. Trivy ✚) | Weekly + release |
| SBOM (CycloneDX ✚) | Release |
| Upgrade-path migration test against snapshot of last release schema | Release |
| Load/soak smoke | Before milestone releases |
| Backup → restore drill | Each release (GATE-REL-005) |

### 2.3 Deployment (from M2)

`main` → build images tagged with commit SHA → deploy to staging automatically → smoke tests (health, login, create product, POS sale with sandbox) → **manual owner approval** → production deploy (Flyway migration job, then rolling/blue-green app rollout) → post-deploy smoke → automatic rollback to previous image on failed smoke (schema forward-fix only).

## 3. Branch strategy (proposed)

- Trunk-based: short-lived `task/<ID>-<slug>` branches → PR → `main`.
- Protection on `main`: required checks (2.1), linear history, no force-push, owner review required (single maintainer: self-review checklist + agent review acceptable, recorded).
- Tags `vX.Y.Z` for releases; changelog from conventional commits.

## 4. Environments and promotion

Local → CI (ephemeral) → staging → production. Configuration per environment from secrets store; images identical across environments.

## 5. Artifact management

Backend: boot JAR inside image only. Frontend: static bundle inside nginx image. Registry: GitHub Container Registry (proposed). Retain last 10 release images.

## 6. Failure handling

- Red `main` blocks merges until fixed or reverted.
- Flaky tests are quarantined only with an issue and expiry; never silently skipped.
- Security-scan failures follow DEPENDENCY_POLICY SLAs.

## 7. Local verification where hosted CI is unavailable

Run the PR pipeline steps manually (commands in [TESTING.md §4](TESTING.md#4-commands)) and record results in CURRENT_STATE with the label "local run".

## 8. Phase 00 constraint

No workflow files were created in Phase 00 (not authorized). Implementation is P01-010.
