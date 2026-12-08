# Technology Stack

| Field | Value |
|---|---|
| Document status | Canonical technology inventory. Declared/resolved values Verified 2026-12-08; support status and recommendations Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Sources: `backend/build.gradle.kts`, `gradlew.bat dependencies --configuration runtimeClasspath` (V-07), `frontend/package.json` + `package-lock.json` (lockfile v2), Dockerfiles, `docker-compose.example.yml`. Support statements marked *(confirm)* must be checked against the vendor's official support page before an upgrade decision (P01-003); they were not re-verified online during Phase 00.

Action vocabulary: **Retain · Patch · Minor · Major · Replace · Remove · Defer**.

## 1. Backend

| Component | Declared | Resolved | Purpose | Class | Notes / risk | Action |
|---|---|---|---|---|---|---|
| Java | toolchain 21 | Temurin 21.0.4 | Runtime | runtime | LTS; shell default JDK is 20 (irrelevant with toolchain) | Retain |
| Gradle wrapper | 8.12.1 | — | Build | dev | Gradle 9 deprecation warnings; uncommitted `networkTimeout` change (DEC-0003) | Minor (8.x latest) then plan 9 |
| Kotlin JVM + spring/jpa/noarg plugins | 1.9.10, `jvmTarget=20` | stdlib 1.9.10 | none — no Kotlin sources | dev | Adds build time; target mismatched with Java 21; `jackson-module-kotlin`, `kotlin-reflect`, `dotenv-kotlin` pulled in | Remove (note: `noArg` plugin config for entities becomes irrelevant; Lombok/JPA handle constructors) |
| Spring Boot | 3.4.3 | spring-core 6.2.3 | Framework | runtime | 3.4.x OSS support has likely ended *(confirm)* | Minor → current supported 3.x |
| Spring Security | Boot-managed | 6.4.3 | AuthN/Z | runtime | — | Follows Boot |
| Hibernate ORM | Boot-managed | 6.6.8.Final | JPA | runtime | — | Follows Boot |
| Spring Data JPA / JDBC | Boot-managed | — | Persistence | runtime | `spring-data-jdbc` declared but no `JdbcTemplate`/Spring Data JDBC usage found in `src/main/java` | Remove JDBC starter after check |
| Flyway | Boot-managed | 10.20.1 (+ `flyway-database-postgresql`) | Migrations | runtime | Works (V-06) | Retain |
| PostgreSQL JDBC | Boot-managed | (runtimeOnly) | Driver | runtime | — | Retain |
| H2 | `implementation` | — | In-memory DB | **runtime classpath** | Used by tests; should be `testImplementation` | Move to test scope |
| Spring Batch | Boot-managed | 5.2.1 | Import/export | runtime | Batch metadata tables are **not** in Flyway; production example sets `spring.batch.jdbc.initialize-schema=always` (schema created outside Flyway) | Retain; bring metadata under Flyway (P01-007) |
| Spring Retry | 2.0.5 (explicit) | — | Retry | runtime | Explicit pin outside Boot BOM | Patch/let Boot manage |
| spring-aspects | 6.1.5 (explicit) | — | AOP for retry | runtime | Pinned older than spring-core 6.2.3 (dependency management likely overrides — verify) | Remove pin |
| Spring WebSocket | Boot-managed | — | Scanner STOMP | runtime | Simple broker | Retain |
| Spring WebFlux | Boot-managed | — | WebClient for AI | runtime | Adds Netty/reactive stack to a servlet app | Defer (replace by `RestClient` later) |
| Spring Kafka / kafka-clients | Boot-managed | 3.8.1 | Messaging | runtime | — | Retain (DEC-0010) |
| Spring Data Redis / Lettuce | Boot-managed | 6.4.2 | Cache | runtime | — | Retain |
| Caffeine | 3.1.8 | — | Local cache | runtime | — | Retain |
| Spring Mail | Boot-managed | — | Email | runtime | `MailService` uses a deprecated API | Patch code later |
| Actuator | Boot-managed | — | Health/metrics | runtime | `show-details=always` in example | Retain, configure |
| springdoc-openapi-starter-webmvc-ui | 2.6.0 | 2.6.0 | OpenAPI/Swagger | runtime | Compatibility with Boot 3.4 not runtime-verified (V-06 blocked) | Minor with Boot upgrade |
| jjwt (api/impl/jackson) | 0.11.5 | 0.11.5 | JWT | runtime | 0.12.x has API changes | Minor (planned) |
| Lombok | 1.18.32 | — | Boilerplate | compile | — | Patch |
| Jakarta Validation API | 3.0.2 explicit + Boot starter | — | Validation | runtime | Redundant explicit pin | Remove pin |
| Jakarta Persistence API | 3.1.0 explicit | — | JPA API | runtime | Redundant with Boot | Remove pin |
| Jackson | Boot-managed | 2.18.2 | JSON | runtime | jsr310 + kotlin modules | Retain (drop kotlin module) |
| Razorpay Java SDK | 1.4.5 | — | Payments | runtime | Check maintained version *(confirm)* | Review |
| org.json | 20230618 | — | JSON (Razorpay) | runtime | — | Patch |
| Gson | 2.10.1 | — | JSON (legacy) | runtime | No `com.google.gson` import in `src/main/java` | Remove |
| AWS SDK v2 S3/auth | 2.21.0 | 2.21.0 | Storage | runtime | Old minor | Minor |
| Azure Storage Blob | 12.25.0 | 12.25.0 | Storage | runtime | — | Minor |
| Google Cloud Storage (libraries-bom 26.37.0) | — | 2.36.1 | Storage | runtime | — | Minor |
| Apache Tika core | 2.9.1 | — | MIME detection | runtime | Tika 2.x line support *(confirm)* | Minor |
| Thumbnailator | 0.4.20 | — | Images | runtime | — | Retain |
| commons-io | 2.15.1 | — | IO | runtime | — | Patch |
| ZXing core/javase | 3.5.2 | — | Barcodes | runtime | — | Retain |
| Apache POI ooxml | 5.2.5 | — | XLSX | runtime | — | Patch |
| OpenCSV | 5.8 | — | CSV | runtime | — | Patch |
| PDFBox | 2.0.30 | — | PDF | runtime | 3.x available | Defer |
| Mustache.java | 0.9.10 | — | Prompt templates | runtime | — | Retain |
| OpenTelemetry API/SDK | 1.38.0 | — | Tracing | runtime | Exporter/config not found | Decide in P01-012 |
| dotenv-kotlin | 6.4.1 | — | `.env` loading | runtime | No usage found in `src/main/java` | Remove |
| Testcontainers BOM | 1.20.4 (junit-jupiter, postgresql) | — | Integration tests | test | Works (V-01) | Retain |
| Spring Boot Test, JUnit 5, Mockito | Boot-managed | — | Tests | test | — | Retain |

Gradle dependency locking is **not** enabled; resolved versions can drift with BOM changes.

## 2. Frontend

| Component | Declared | Resolved (lockfile) | Notes | Action |
|---|---|---|---|---|
| Vue | ^3.3.8 | 3.5.17 | — | Retain |
| TypeScript | ~4.5.5 | 4.5.5 | Old; limits tooling | Major (5.x) with Vite migration |
| Vue CLI (`@vue/cli-service` + plugins) | ~5.0.0 | 5.0.8 | Maintenance mode; README wrongly says Vite | Replace with Vite (DEC-0011, planned) |
| webpack | (transitive) | 5.89.0 | — | Goes with Vue CLI |
| Vue Router | ^4.2.5 | 4.2.5 | — | Minor |
| Pinia + persistedstate | ^3.0.3 / ^4.4.1 | 3.0.3 | Persisted state stores tokens/user data (SEC-F03) | Retain, review persistence |
| Axios | ^1.10.0 | 1.10.0 | Hard-coded base URL | Patch; config |
| Bootstrap | ^5.3.7 | 5.3.7 | CSS imported twice (`bootstrap.css` + `bootstrap.min.css`) | Retain; dedupe |
| bootstrap-vue-next | ^0.7.3 | 0.7.3 | Pre-1.0 library, API churn risk | Minor (planned, tested) |
| SCSS (`sass` / `sass-loader`) | ^1.69.5 / ^10.4.1 | 1.69.5 | Deprecation warnings (historical) | Minor with Vite |
| ApexCharts + vue3-apexcharts | ^3.44.0 / ^1.4.4 | 3.44.0 | — | Retain |
| Font Awesome (svg-core, free-solid, vue) | ^7.1.0 / ^3.1.2 | — | 5 icons used | Remove later (use Remix) |
| Remix Icon | ^3.7.0 + local copy in `assets/` | — | Duplicated | Dedupe |
| AOS | ^2.3.4 | — | Scroll animations in ERP | Remove (DESIGN DA-06) |
| Swiper | ^10.1.0 | — | Storefront sliders | Defer to storefront |
| vue-multiselect, vue-toastification (rc), qrcode.vue, jsbarcode, @stomp/stompjs, sockjs-client, @popperjs/core, core-js | various | — | `vue-toastification` is a release candidate | Review in P01-003 |
| ESLint | ^7.32.0 | 7.32.0 | Old major; 44 errors | Major with tooling migration |
| eslint-plugin-vue / @typescript-eslint | ^9 / ^5.4 | — | — | Major with ESLint |
| Test tooling | none | — | No unit/E2E tests | Add (P01-009) |

## 3. Infrastructure and images

| Image | Tag in repo | Notes | Action |
|---|---|---|---|
| PostgreSQL | `postgres:15-alpine` | Supported (PG 15 community EOL Nov 2027 *(confirm)*) | Retain; pin digest/minor for releases |
| Redis | `redis:7-alpine` | Floating tag; Redis ≥7.4 changed licence (RSALv2/SSPL) — internal cache use is typically fine, review | Pin; licence review (DEC-0013 context) |
| Kafka + ZooKeeper | `confluentinc/cp-kafka:7.6.0`, `cp-zookeeper:7.6.0` | ZooKeeper mode removed in Kafka 4.x | Evaluate KRaft/removal (DEC-0010) |
| Ollama | `ollama/ollama:latest` | Floating; host port exposed | Pin; opt-in profile |
| Backend build/runtime | `eclipse-temurin:21-jdk` / `21-jre-jammy` | OK | Pin minor |
| Frontend build | `node:18-alpine` | Node 18 is end-of-life (April 2025) | Major → active LTS |
| Frontend runtime | `nginx:alpine` | Floating | Pin |
| Local dev tools observed | Node 24.17.0, npm 10.9.0, Docker 27.2.0 | Node version not pinned in repo (`engines`/`.nvmrc` absent) | Pin (P01-001.1) |

## 4. External services

Razorpay, SMTP, AWS S3, Azure Blob, Google Cloud Storage, OpenAI, Anthropic Claude, DeepSeek, Ollama, external FX provider, Google Fonts. All optional except SMTP for verification. Status: [SYSTEM_CONTEXT.md](../02-architecture/SYSTEM_CONTEXT.md#2-external-systems).

## 5. Approved / pending upgrade decisions

None approved. Pending decision records to be produced in P01-003: Spring Boot line, springdoc, jjwt, Node LTS, Vue CLI→Vite + TS 5 + ESLint 9, bootstrap-vue-next, Kotlin removal, H2 scope, Kafka/ZooKeeper, image pinning, Redis licence.
