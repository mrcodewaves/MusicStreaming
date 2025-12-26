# Execution Plan — Week 1–2 (Day-by-Day)

Goal: finish **Milestone M0 (Foundations)** and start the critical-path slice into publishing/playback, while keeping quality/security non-negotiable.

```mermaid
flowchart LR
  D1[Day 1<br/>Repo + Compose] --> D2[Day 2<br/>API + Web boot]
  D2 --> D3[Day 3<br/>OpenAPI + clients]
  D3 --> D4[Day 4<br/>Auth skeleton]
  D4 --> D5[Day 5<br/>DB migrations + base models]
  D5 --> D6[Day 6<br/>Upload intent]
  D6 --> D7[Day 7<br/>Worker skeleton]
  D7 --> D8[Day 8<br/>Playback session stub]
  D8 --> D9[Day 9<br/>Signed URL spike]
  D9 --> D10[Day 10<br/>Stripe spike]
  D10 --> D11[Day 11<br/>Admin skeleton]
  D11 --> D12[Day 12<br/>Observability baseline]
  D12 --> D13[Day 13<br/>Hardening + tests]
  D13 --> D14[Day 14<br/>Demo end-to-end]
```

## Day-by-Day Plan (14 days)

### Day 1 — Repo + local dependencies
Deliverables:
- Repo structure: `apps/web`, `apps/api`, `apps/worker-media`, `packages/openapi`, `infra/docker`
- Local Docker Compose: Postgres + Redis + OpenSearch + MinIO
- Root `Makefile` with `setup/dev/test/lint`

Validation commands:
- `docker compose -f infra/docker/docker-compose.yml up -d`
- `docker compose -f infra/docker/docker-compose.yml ps`
- `make -n dev` (dry run to confirm command wiring)

Checklist:
- [ ] No secrets committed; create `.env.example` if needed.
- [ ] Healthchecks are defined for all containers.

### Day 2 — API + web boot
Deliverables:
- `apps/api`: Spring Boot app boots and exposes `GET /api/v1/health`
- `apps/web`: Vite app boots and can call `/api/v1/health`
- Standard `ErrorResponse` format in API

Validation commands:
- `make dev` (or run `make dev-api` and `make dev-web` in two terminals)
- `curl -sS http://localhost:8080/api/v1/health`

Checklist:
- [ ] API returns JSON errors with `code` and `traceId`.

### Day 3 — OpenAPI contract + client generation wiring
Deliverables:
- `packages/openapi/openapi.yaml` skeleton matches implemented endpoints
- Client generation script/Make target added (even if output is minimal at first)

Validation commands:
- `make openapi-validate`
- `make openapi-generate`
- `git diff --exit-code` (generated output clean)

Checklist:
- [ ] Generator versions are pinned.

### Day 4 — Auth skeleton (secure-by-default)
Deliverables:
- Auth endpoints stubbed (`/auth/register`, `/auth/login`, `/auth/refresh`)
- JWT access tokens (short TTL) + refresh rotation plan in code
- RBAC middleware skeleton (roles: USER/CREATOR/ADMIN)

Validation commands:
- `make test` (unit tests for error handling + auth basics)
- `curl` login/refresh happy path (manual)

Checklist:
- [ ] Never log tokens or secrets.
- [ ] Rate limit login endpoint.

### Day 5 — DB migrations + base domain tables
Deliverables:
- Flyway migrations scaffolded with schema-per-module (identity + catalog minimal)
- ID strategy decided (UUIDv7 or ULID)

Validation commands:
- `./gradlew :apps:api:app:test`
- `./gradlew :apps:api:app:flywayMigrate` (if configured)

Checklist:
- [ ] Migration validation enabled in CI.

### Day 6 — Upload intent (API) + MinIO presign
Deliverables:
- `POST /media/uploads` creates upload intent and returns presigned PUT URL
- `POST /media/uploads/{id}/complete` verifies object metadata and enqueues job

Validation commands:
- `curl` create upload intent
- `curl` upload to MinIO presigned URL
- `curl` complete upload

Checklist:
- [ ] Enforce file size/type limits and store checksum if available.

### Day 7 — Worker skeleton + Redis queue
Deliverables:
- `apps/worker-media` Kotlin worker that consumes a Redis queue
- Job state persisted in Postgres (`QUEUED/RUNNING/SUCCEEDED/FAILED/DLQ`)

Validation commands:
- `make dev-worker` (or equivalent)
- Enqueue a fake job and observe state transitions

Checklist:
- [ ] Jobs are idempotent by `(trackId, versionId)` or equivalent.

### Day 8 — Playback session stub + entitlement facade
Deliverables:
- `POST /playback/sessions` creates a playback session and returns a placeholder manifest URL
- Entitlement module facade exists (returns ALLOW/DENY for now)

Validation commands:
- `curl` start playback session; verify response shape and audit logging

Checklist:
- [ ] Deny reasons are stable codes (machine readable).

### Day 9 — Signed URL approach spike (CDN/S3)
Deliverables:
- Confirm signed URL strategy for manifests and segments (documented)
- Implement minimal signed URL minting for a static “test manifest” object

Validation commands:
- Request signed URL; verify expiry behavior

Checklist:
- [ ] Works without custom headers (Apple-compatible).

### Day 10 — Stripe membership spike (web checkout)
Deliverables:
- Stripe test-mode integration plan documented
- Web checkout endpoint skeleton + webhook receiver skeleton (signature verified)

Validation commands:
- Stripe CLI webhook forward (local) or fixture replay (offline)

Checklist:
- [ ] Webhook processing is idempotent and auditable.

### Day 11 — Admin skeleton (must-have)
Deliverables:
- Admin auth gate (ADMIN role)
- Admin endpoints: view pipeline jobs, DLQ items, user reports (placeholder)

Validation commands:
- `curl` admin endpoints as admin vs non-admin; verify 403

Checklist:
- [ ] All admin actions emit audit logs with reason.

### Day 12 — Observability baseline (OTel + logs)
Deliverables:
- Structured JSON logs with trace IDs
- OTel traces for API requests and worker jobs

Validation commands:
- Make a request and confirm `traceId` shows in logs

Checklist:
- [ ] Do not emit PII in logs; hash IPs if stored.

### Day 13 — Hardening + tests
Deliverables:
- Integration test harness (Testcontainers for Postgres/Redis)
- Rate limit tests for critical endpoints

Validation commands:
- `make test`
- `make lint`

Checklist:
- [ ] Flaky tests fixed immediately (no “it passes on my machine”).

### Day 14 — End-to-end demo (thin vertical slice)
Deliverables:
- Demo flow (even if incomplete): register → become creator → upload → job runs → playback session returns signed URL (static ok) → admin sees job state
- Write “Week 2 demo notes” in `docs/` (optional)

Validation commands:
- `make dev` and run demo script end-to-end

Checklist:
- [ ] Record a short screen capture for your own review (optional, but helps).

## Stop-the-Line Checklist (Quality + Security)
Stop and fix immediately if any occur:
- [ ] Secrets committed (API keys, tokens, Stripe secrets, signing keys).
- [ ] Auth bugs: refresh rotation not enforced or reuse detection missing once implemented.
- [ ] Playback gating bypass: manifests/keys accessible without server-side entitlement decision.
- [ ] Pipeline jobs not idempotent (retries corrupt state or overwrite published artifacts).
- [ ] Webhook handling not idempotent (double-charge/double-entitlement).
- [ ] No audit logs for admin actions that affect content/access/money.
- [ ] No backups plan or restore drill scheduled before beta.

