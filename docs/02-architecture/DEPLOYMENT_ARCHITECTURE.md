# Deployment Architecture

| Field | Value |
|---|---|
| Document status | AS-IS Verified from repository files; TO-BE Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

**No production or staging deployment is known or verified.** Everything below describes repository configuration, not a running system.

## 1. AS-IS: Docker Compose template (`docker-compose.example.yml`)

| Service | Image | Port exposure | Notes |
|---|---|---|---|
| postgres | `postgres:15-alpine` | internal | healthcheck present |
| redis | `redis:7-alpine` | internal | password from env; persistence disabled but named volume (historical note) |
| zookeeper | `confluentinc/cp-zookeeper:7.6.0` | internal | — |
| kafka | `confluentinc/cp-kafka:7.6.0` | internal | single broker, RF 1, PLAINTEXT |
| backend | built from `backend/Dockerfile` | `${SERVER_PORT_HOST}:${SERVER_PORT}` | Flyway on, `ddl-auto=validate` → **fails to start on fresh DB (F-DB-01)** |
| frontend | built from `frontend/Dockerfile` (Node 18 build → `nginx:alpine`) | `${FRONTEND_PORT}:80` | nginx proxies `/api/` → `backend:9090` |
| ollama | `ollama/ollama:latest` | **host `11434:11434`** | Always started; should be opt-in profile |

Verified: `docker compose --env-file .env.example -f docker-compose.example.yml config -q` exits 0 (V-05). Real `.env` and `docker-compose.yml` are git-ignored local files (not read).

### Dockerfile observations

| File | Observation | Severity |
|---|---|---|
| `backend/Dockerfile` | Comment says "Java 23", uses Temurin 21 (fine); runs as non-root `spring` user (good); `-Xmx256m` hard-coded in ENTRYPOINT (likely too small; compose JVM options unused per historical report); `EXPOSE 9090` | Medium |
| `frontend/Dockerfile` | `node:18-alpine` (Node 18 is end-of-life), `npm ci --legacy-peer-deps`; `nginx:alpine` floating tag; build uses hard-coded API URL from source | Medium |
| `frontend/nginx.conf` | No TLS, no security headers, no gzip/caching rules, no `client_max_body_size` for uploads | Medium |

### Scripts

`scripts/backup.sh`: `pg_dumpall`, Redis RDB copy, uploads copy into `/home/deploy/backups`, tar. Uses container names `erp-postgres`, `erp-redis`, `erp-backend` while compose names are `easy-erp-*` → **would fail as written**. No encryption, no offsite copy, no restore script, no retention policy, no verification.

`init-db/01-init.sql`: creates `uuid-ossp` extension only.

## 2. Environment configuration

Variables (names only, from `.env.example`): database, Redis, JWT secret, encryption keys, Spring profile, `ddl-auto`, Kafka bootstrap, ports, timezone, storage provider/path/public URL, datasource, init datasource, `VUE_APP_API_URL`, AI keys (optional), Razorpay key/secret/webhook secret (optional), SMTP settings (optional).

Issues:
- `VUE_APP_API_URL` is passed at container **runtime** to nginx, but Vue CLI reads `VUE_APP_*` at **build** time, and `services/api.ts` hard-codes the URL anyway → ineffective.
- Two encryption variables (`ENCRYPTION_KEY`, `ENCRYPTION_SECRET_KEY`) — clarify which is used.
- Example backend configs: base `application.properties.example` defaults `ddl-auto=update` and `health.show-details=always`; production example uses `validate` and logs `com.easyerpshop` at DEBUG (non-existent package).

## 3. Environments (proposed)

| Environment | Purpose | Data | Infra |
|---|---|---|---|
| Local | Development | Synthetic seed | Compose; Kafka/Ollama optional profiles |
| CI | Automated checks | Testcontainers, ephemeral | GitHub Actions runners |
| Staging | Pre-release, provider sandboxes | Synthetic/anonymized only | Same topology as production, smaller |
| Production (pilot) | Real tenants | Real | See §4 |

## 4. Proposed pilot topology (M2)

```mermaid
flowchart LR
  Internet --> RP[Reverse proxy: TLS, headers, rate limits]
  RP --> FE[Static SPA]
  RP --> APP1[Backend instance]
  APP1 --> PG[(Managed or self-hosted PostgreSQL 15+ with WAL archiving)]
  APP1 --> RD[(Redis - cache only)]
  APP1 --> KF[(Kafka or outbox worker - DEC-0010)]
  APP1 --> OBJ[(Object storage for media)]
  PG --> BK[(Encrypted offsite backups)]
```

Sizing (estimate, to be validated by load test): backend 2 vCPU / 2–4 GB RAM (JVM heap ≥ 1 GB — current `-Xmx256m` is unlikely to suffice with Hibernate, Kafka, POI, PDFBox loaded); PostgreSQL 2 vCPU / 4 GB / SSD storage sized for media outside DB; Redis 256–512 MB; Kafka single node 2 GB RAM if retained (ZooKeeper adds ~512 MB) — removing ZooKeeper (KRaft) or Kafka reduces cost.

## 5. Operational requirements (proposed)

| Area | Requirement |
|---|---|
| TLS | Terminate at reverse proxy; HSTS |
| Secrets | Environment/secret manager; no defaults; rotation runbook; Razorpay secrets never in images |
| Health | Liveness/readiness probes; startup fails on missing config |
| Migrations | Run once per release before app rollout (Flyway in app is acceptable for single instance; separate job when scaled out) |
| Deployment | Immutable images tagged by commit SHA; blue/green or rolling with expand/contract migrations |
| Rollback | Previous image + forward-fix migration; never down-migrate in place |
| Monitoring | Uptime check, error rate, latency, DB connections, outbox backlog, Kafka lag, disk |
| Logging | JSON logs, 30-day retention proposal; CERT-In log-retention applicability to be reviewed (PRIVACY_OPERATIONS) |
| Backup | Nightly full + WAL archiving; encrypted; offsite; restore drill per release (GATE-REL-005) |
| DR | Documented rebuild from backups in a second location; RPO/RTO in TRD §3 |
| Network | DB/Redis/Kafka not exposed publicly; Ollama only on internal network if enabled |

## 6. Optional service profiles (proposed)

Compose profiles: `core` (postgres, redis, backend, frontend), `messaging` (zookeeper, kafka), `ai` (ollama), `storage-cloud` (none — config only). Backend features toggled by configuration with capability validation (disable providers whose operations are unsupported).

## 7. Cost drivers

See [BUSINESS_MODEL.md](../01-product/BUSINESS_MODEL.md#5-cost-drivers). Biggest controllable items: Kafka/ZooKeeper footprint, AI usage, media storage/bandwidth, managed DB tier.

## 8. Operational risks

| Risk | Mitigation |
|---|---|
| Fresh install cannot start (F-DB-01) | P01-007.1 |
| Backups never restored | P01-013 drill |
| Single host failure | Pilot accepts with RTO; production adds standby |
| Secrets committed in public history (SEC-F00) | Rotate all affected credentials now; `.env` and `application-*.properties` are ignored today; add secret scanning to CI (P01-010.2); history rewrite is an owner decision (DEC-0021) |
