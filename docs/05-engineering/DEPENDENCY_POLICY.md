# Dependency Policy

| Field | Value |
|---|---|
| Document status | Proposed (binding on owner acceptance) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Inventory | [TECH_STACK.md](TECH_STACK.md) |

## 1. Introducing a dependency

Ask in order; stop at the first "yes":
1. Does the codebase already do this? (e.g. JSON → Jackson already present; do not add another)
2. Does Spring Boot / the JDK / Vue / the browser provide it?
3. Does an already-installed dependency cover it?
4. Only then: add one, with a written justification.

Required for every new dependency (recorded in the PR and DECISION_LOG if runtime):
- Purpose and the alternative considered.
- Licence (must be compatible with the project's licence decision, DEC-0013; avoid AGPL/SSPL/RSAL for code linked into the product without review).
- Maintenance signal (recent releases, open security issues).
- Official package name and registry (Maven Central, npmjs.com); beware typosquats.
- Size/transitive impact (frontend bundle; backend classpath).
- Owner approval for runtime dependencies; dev-only tooling may be approved within an authorized task.

Never stack overlapping libraries for one job (two JSON libraries, two icon sets, two toast systems, two animation engines).

## 2. Version management

| Rule | Backend | Frontend |
|---|---|---|
| Source of versions | Spring Boot BOM / `io.spring.dependency-management`; explicit versions only for libraries outside the BOM | `package.json` ranges + committed `package-lock.json` |
| Reproducibility | Enable Gradle dependency locking (`--write-locks`) — proposed P01-001 | `npm ci` only (never `npm install` in CI) |
| Pins that fight the BOM | Not allowed (remove `spring-aspects:6.1.5`, `jakarta.*` pins) | — |
| Container images | Pin minor version (and digest for releases); no `latest` | same |
| Runtime versions | JDK via Gradle toolchain; Node via `.nvmrc`/`engines` | — |

## 3. Upgrade classes

| Class | Examples | Process |
|---|---|---|
| Patch | 1.2.3 → 1.2.4 | Batch monthly; full test suite |
| Minor | Boot 3.4 → 3.5 | Task with release-note review, full tests, smoke run |
| Major | Vue CLI → Vite, TS 4 → 5, ESLint 7 → 9, jjwt 0.11 → 0.12 | Decision record + compatibility plan + test plan + rollback + dedicated phase task |
| Security fix | CVE with exploit path | Expedited; may bypass batch cadence with owner approval |

Never "upgrade everything to latest" in one change.

## 4. Vulnerability management

- CI: dependency scanning on every PR (non-blocking initially), blocking on High/Critical with a known exploit path once the baseline is triaged (P01-010.2).
- Container image scanning weekly and on release.
- Triage SLA (proposed): Critical 72 h, High 14 days, Medium next planned upgrade.
- Suppressions require a reason and expiry date.

## 5. Supply-chain security

- SBOM (CycloneDX) generated per release for backend and frontend.
- Gradle wrapper checksum validated (`validateDistributionUrl=true` already set; add `distributionSha256Sum`).
- npm: `npm ci` with lockfile; no install scripts from unknown packages without review.
- Secrets never in package configs or images; CI secret scanning (SEC-F00 lesson).
- Only official repositories: Maven Central (declared twice in `build.gradle.kts` — remove duplicate) and `maven.google.com` (justify or remove).

## 6. Deprecation and removal

- Unused dependencies are removed when found (candidates: Kotlin plugins/stdlib, `kotlin-reflect`, `jackson-module-kotlin`, Gson, `spring-data-jdbc` if unused, AOS, Font Awesome).
- Deprecated APIs (Gradle 9 deprecations, `MailService` deprecated API) are fixed when the file is touched or in a scheduled cleanup task.

## 7. Licence review

Project licence: "All Rights Reserved" per README; no `LICENSE` file (DEC-0013). Before commercial distribution: generate a licence report for all runtime dependencies (Gradle and npm), confirm no copyleft obligations conflict with the distribution model, and record notices required by Apache-2.0/MIT/BSD dependencies.
