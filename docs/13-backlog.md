# Prioritized Backlog (Epics → Stories → Tasks)

Legend:
- **SPIKE**: timeboxed research/prototype with a written output artifact.
- **BUILD**: production implementation (shippable).
- **[CP]**: on the V1 critical path.

## 0. Critical Path to V1 (Legally launchable streaming for creator-upload catalog)
1) **Repo + dev environment** (Docker Compose, Makefile, CI) [CP]
2) **Identity/Auth + RBAC + device sessions** [CP]
3) **Creator onboarding + catalog CRUD (draft/publish)** [CP]
4) **Upload → transcode → HLS package → publish pipeline** (worker + DLQ + admin visibility) [CP]
5) **Playback session + signed manifest issuance + event ingestion** [CP]
6) **Stripe memberships + entitlements enforcement** [CP]
7) **Community posts/comments + moderation + DMCA** [CP]
8) **Observability + backups/restore drill + launch hardening** [CP]

```mermaid
flowchart LR
  A[Repo + Dev Env] --> B[Auth + RBAC]
  B --> C[Catalog + Creator]
  C --> D[Upload + Pipeline]
  D --> E[Playback]
  E --> F[Payments + Entitlements]
  F --> G[Community + Moderation + DMCA]
  G --> H[Hardening + Beta Launch]
```

### Checklist
- [ ] Keep the [CP] lane unblocked; avoid parallel “nice-to-have” work.
- [ ] Admin tooling is not optional: pipeline + takedowns + user reports must exist before public beta.

---

## Epic A — Repo, Dev Environment, CI (Week 1) [CP]

### Story A1: Monorepo scaffolding (BUILD) [CP]
**Goal**: create the repo layout matching `docs/12-repo-structure-and-conventions.md`.  
**Acceptance**: `make dev` brings up dependencies + runs API and web locally.  
**Implementation notes**: keep minimal but production-shaped; no secrets committed.  
**Test notes**: CI verifies builds and a smoke test hits `/api/v1/health`.

#### Task A1.1 (BUILD): Create monorepo directories [CP]
- Goal: create `apps/web`, `apps/api`, `apps/worker-media`, `packages/openapi`, `infra/docker`, `.github/workflows`.
- Acceptance criteria: directory tree matches `docs/12-repo-structure-and-conventions.md`.
- Implementation notes: keep each component self-contained (own lockfile where applicable).
- Test notes: CI job asserts expected folders exist (lightweight).

#### Task A1.2 (BUILD): Local Docker Compose stack [CP]
- Goal: provide Postgres + Redis + OpenSearch + MinIO for local dev.
- Acceptance criteria: `docker compose up` yields healthy containers; ports documented.
- Implementation notes: include healthchecks and named volumes; pin OpenSearch version.
- Test notes: smoke script waits for health endpoints and then runs a DB connectivity check.

#### Task A1.3 (BUILD): Root Makefile entrypoints [CP]
- Goal: standardize `make setup/dev/test/lint`.
- Acceptance criteria: `make dev` starts local deps and runs API+web (or prints exact split commands).
- Implementation notes: `make dev` should be the single obvious entrypoint; keep scripts in `scripts/` only when referenced by Makefile.
- Test notes: CI calls the same make targets (no “CI-only” commands).

#### Task A1.4 (BUILD): GitHub Actions CI [CP]
- Goal: run API and web checks on PR.
- Acceptance criteria: CI runs on pull requests; fails on lint/test/build issues.
- Implementation notes: use JDK 21, Gradle cache, Node cache; do not run destructive steps.
- Test notes: ensure CI is deterministic and uses local containers only where required.

---

## Epic B — API Contract + Modular Monolith Skeleton (Week 1–2) [CP]

### Story B1: OpenAPI contract baseline (BUILD) [CP]
**Goal**: lock the API contract early to enable generated clients and stable module seams.  
**Acceptance**: `packages/openapi/openapi.yaml` exists and describes `/health`, auth, playback session start at minimum.  
**Implementation notes**: contract-first; generated clients are committed (or generated in CI) but never hand-edited.  
**Test notes**: CI runs “generate → diff” to ensure no drift.

#### Task B1.1 (BUILD): Author OpenAPI skeleton [CP]
- Goal: create `packages/openapi/openapi.yaml` with shared schemas (ErrorResponse, pagination) and initial paths.
- Acceptance criteria: spec validates and is versioned (`/api/v1` base path).
- Implementation notes: define canonical error codes and `traceId`.
- Test notes: run OpenAPI linter/validator in CI.

#### Task B1.2 (SPIKE): Choose OpenAPI generation tooling
- Goal: select OpenAPI Generator invocation for TS/Swift/Kotlin and document it.
- Acceptance criteria: `docs/14-research-plan.md` spike output updated with exact commands and versions.
- Implementation notes: pin generator version; ensure Swift output is Swift Package Manager compatible.
- Test notes: generated clients compile (tsc, swift build, kotlin compile) in CI later.

### Story B2: Spring Boot 3 API runnable skeleton (BUILD) [CP]
**Goal**: runnable Kotlin/Spring API with `/api/v1/health` and standard error format.  
**Acceptance**: local run returns 200 on `/api/v1/health`; errors follow `ErrorResponse`.  
**Implementation notes**: Gradle multi-module from day 1 (even if minimal modules).  
**Test notes**: unit test for error mapping + health endpoint.

#### Task B2.1 (BUILD): Gradle multi-module baseline [CP]
- Goal: create `apps/api` Gradle build with `app` + `modules/shared-kernel` at minimum.
- Acceptance criteria: `./gradlew :apps:api:app:bootRun` (or equivalent) starts.
- Implementation notes: pin Spring Boot 3.x, Kotlin, and JDK toolchain 21.
- Test notes: CI runs `./gradlew test`.

#### Task B2.2 (BUILD): Standard error handling [CP]
- Goal: centralized exception mapping to `ErrorResponse` with `traceId`.
- Acceptance criteria: all 4xx/5xx are JSON with stable `code` and `traceId`.
- Implementation notes: include request ID propagation (`X-Request-Id`) and generate `traceId` if missing.
- Test notes: integration test: invalid request returns correct shape.

---

## Epic C — Identity/Auth + RBAC + Rate Limiting (Week 2–3) [CP]

### Story C1: Auth flows (BUILD) [CP]
**Goal**: secure auth with refresh rotation and device sessions.  
**Acceptance**: refresh token rotates; reuse detection revokes session; user can list and revoke sessions.  
**Implementation notes**: store refresh token hashes; JWT access tokens short TTL.  
**Test notes**: integration tests for rotation and revocation.

#### Task C1.1 (BUILD): Identity schema + migrations [CP]
- Goal: create tables for `user`, `credential`, `device_session`, `role`.
- Acceptance criteria: migrations apply cleanly; unique email constraint.
- Implementation notes: UUIDv7/ULID primary keys; avoid sequential IDs.
- Test notes: migration test in CI (Flyway validation).

#### Task C1.2 (BUILD): JWT access + refresh rotation [CP]
- Goal: implement login/register/refresh/logout endpoints.
- Acceptance criteria: access token expires ~15m; refresh rotates and reuse revokes.
- Implementation notes: httpOnly cookie for refresh recommended; access token in memory for web.
- Test notes: integration tests for reuse detection race (double refresh).

#### Task C1.3 (BUILD): RBAC guards [CP]
- Goal: enforce `USER`, `CREATOR`, `ADMIN` roles consistently.
- Acceptance criteria: protected endpoints return 403 with stable code.
- Implementation notes: do not overload “creator” as role only; model creator profile separately in catalog.
- Test notes: authorization matrix tests.

### Story C2: Rate limiting baseline (BUILD) [CP]
#### Task C2.1 (BUILD): Redis-backed rate limiting middleware [CP]
- Goal: rate limit auth, playback session minting, and comment/post creation.
- Acceptance criteria: 429 with retryable errors; per-IP + per-user buckets.
- Implementation notes: keep limits configurable per environment.
- Test notes: tests for limit enforcement and reset.

---

## Epic D — Creator Onboarding + Catalog (Week 3–5) [CP]

### Story D1: Creator onboarding (BUILD) [CP]
#### Task D1.1 (BUILD): “Become a creator” flow [CP]
- Goal: allow a user to create a creator profile (bio, links).
- Acceptance criteria: creator page renders; creator role/permissions granted.
- Implementation notes: rights attestation acceptance is required before publishing uploads.
- Test notes: integration test for permission boundary.

### Story D2: Catalog CRUD + publish states (BUILD) [CP]
#### Task D2.1 (BUILD): Release + track draft model [CP]
- Goal: create release/track drafts and update metadata.
- Acceptance criteria: drafts visible to creator only; validation errors are explicit.
- Implementation notes: state machine: `DRAFT → PROCESSING → PUBLISHED → UNPUBLISHED/TAKEDOWN`.
- Test notes: unit tests for state transitions and invariants.

#### Task D2.2 (BUILD): Track access policies (gating) [CP]
- Goal: support `PUBLIC`, `MEMBERS_ONLY`, `EARLY_ACCESS(until)`.
- Acceptance criteria: API enforces policy for metadata + playback.
- Implementation notes: policy lives in catalog; entitlements evaluates.
- Test notes: integration tests for gated vs public browse.

---

## Epic E — Upload + Media Pipeline (Week 4–7) [CP]

### Story E1: Upload intents + validation (BUILD) [CP]
#### Task E1.1 (BUILD): Presigned upload intent API [CP]
- Goal: create upload intents for audio and artwork.
- Acceptance criteria: client uploads directly to MinIO/S3; API verifies completion.
- Implementation notes: store checksum, size, mimetype; validate magic bytes; enforce limits.
- Test notes: integration test with MinIO; reject mismatched checksum/size.

#### Task E1.2 (BUILD): Upload completion + enqueue pipeline job [CP]
- Goal: idempotent completion endpoint that enqueues a job.
- Acceptance criteria: duplicate calls don’t create duplicate jobs; status is queryable.
- Implementation notes: idempotency key = `uploadId`.
- Test notes: concurrency test (two completes at once).

### Story E2: Worker media pipeline (BUILD) [CP]
#### Task E2.1 (SPIKE): Finalize encoding ladder + packaging toolchain [CP]
- Goal: confirm FFmpeg commands + CMAF-friendly output and segment duration.
- Acceptance criteria: written report with sample outputs and playback validation notes.
- Implementation notes: verify Safari + hls.js; choose 4s segments by default.
- Test notes: manual playback tests + automated playlist validation.

#### Task E2.2 (BUILD): Worker process + Redis queue [CP]
- Goal: Kotlin worker that polls Redis queue and executes jobs.
- Acceptance criteria: job retries on transient failures; DLQ after max attempts.
- Implementation notes: persist job state in Postgres; use exponential backoff.
- Test notes: unit tests for retry policy; integration test for DLQ on forced failure.

#### Task E2.3 (BUILD): HLS packaging + AES-128 encryption [CP]
- Goal: produce `master.m3u8`, rendition playlists, CMAF segments, and key refs.
- Acceptance criteria: manifests validate; playback works via local CDN/proxy; artifacts are immutable per version.
- Implementation notes: do not overwrite published artifacts; publish new `versionId` and update DB pointer.
- Test notes: pipeline integration test with fixture audio (small).

### Story E3: Pipeline admin visibility (BUILD) [CP]
#### Task E3.1 (BUILD): Admin pipeline views [CP]
- Goal: admin endpoints/UI for jobs, DLQ, upload intents, and track versions.
- Acceptance criteria: operator can retry DLQ jobs and see last error + attempts.
- Implementation notes: all actions are audited.
- Test notes: integration tests for role gating + audit log emission.

---

## Epic F — Playback + Streaming Security (Week 7–9) [CP]

### Story F1: Playback session + signed manifest URLs (BUILD) [CP]
#### Task F1.1 (BUILD): Start playback session endpoint [CP]
- Goal: create playback session and return signed manifest URL if entitled.
- Acceptance criteria: denial reasons are stable; concurrent session limits enforced.
- Implementation notes: entitlement decision cached briefly (seconds) per session.
- Test notes: integration tests for entitled/denied paths and device limits.

#### Task F1.2 (BUILD): Signed URL strategy (CDN/S3) [CP]
- Goal: ensure manifests/segments/keys are accessible without custom headers (Apple-friendly).
- Acceptance criteria: URLs expire; origin not publicly accessible; sharing URLs fails after TTL.
- Implementation notes: prefer CDN signed URLs/cookies; fallback to S3 presign minted by API.
- Test notes: automated test: expired URL returns 403/404 as expected.

### Story F2: Playback events ingestion (BUILD) [CP]
#### Task F2.1 (BUILD): Raw events endpoint with dedupe [CP]
- Goal: ingest `PlaybackProgress` events for analytics and payable streams.
- Acceptance criteria: idempotent by `eventId`; clamps impossible values; size limits.
- Implementation notes: store raw JSON + parsed columns; hash IP for privacy.
- Test notes: integration tests for dedupe and malformed payloads.

---

## Epic G — Stripe Payments + Entitlements (Week 9–12) [CP]

### Story G1: Stripe membership checkout (BUILD) [CP]
#### Task G1.1 (BUILD): ProductPlan model + tier mapping [CP]
- Goal: map creator tiers to Stripe prices with stable IDs.
- Acceptance criteria: tier updates don’t orphan existing subscriptions; plan changes versioned.
- Implementation notes: keep a `product_plan` table that maps to Stripe `priceId`.
- Test notes: unit tests for mapping and validation.

#### Task G1.2 (BUILD): Checkout + billing portal endpoints [CP]
- Goal: create Stripe Checkout sessions and portal sessions.
- Acceptance criteria: successful purchase triggers entitlement grant; cancellation revokes after period end.
- Implementation notes: never trust client; all state changes via Stripe webhooks.
- Test notes: webhook simulation tests using Stripe CLI fixtures (offline).

### Story G2: Webhooks + Entitlements engine (BUILD) [CP]
#### Task G2.1 (BUILD): Stripe webhook ingestion + idempotency [CP]
- Goal: ingest Stripe events safely and exactly-once (logical).
- Acceptance criteria: duplicates ignored; signature verified; processing is auditable.
- Implementation notes: store processed event IDs; use transactional outbox for downstream effects.
- Test notes: integration tests for duplicate delivery and replay.

#### Task G2.2 (BUILD): Entitlement evaluation API [CP]
- Goal: compute entitlement decisions for catalog/community/playback.
- Acceptance criteria: `ALLOW/DENY` with reasons; cached snapshots invalidate on webhook updates.
- Implementation notes: separate “grants” from “snapshots”; snapshots are cacheable.
- Test notes: integration tests: purchase → allow; cancel → deny after grace.

#### Task G2.3 (SPIKE): StoreKit unification design (V2)
- Goal: design receipt validation + App Store Server Notification ingestion and mapping to entitlements.
- Acceptance criteria: ADR updated with precedence rules and reconciliation approach.
- Implementation notes: model “purchase sources” and unify into grants.
- Test notes: none (design spike).

---

## Epic H — Community + Moderation + DMCA (Week 12–15) [CP]

### Story H1: Membership tiers and gated posts (BUILD) [CP]
#### Task H1.1 (BUILD): Tier CRUD (creator) [CP]
- Goal: creator can create/update/pause tiers.
- Acceptance criteria: tiers visible on creator page; gating uses tier IDs.
- Implementation notes: version tier definitions to avoid retroactive changes surprising users.
- Test notes: integration tests for creator ownership checks.

#### Task H1.2 (BUILD): Posts CRUD with gating [CP]
- Goal: create posts (text + images) that are public or tier-gated.
- Acceptance criteria: non-entitled users cannot access gated post bodies; previews optional.
- Implementation notes: gating decision via entitlements; do not leak gated titles if policy requires.
- Test notes: integration tests for gating and caching.

### Story H2: Comments + reporting (BUILD) [CP]
#### Task H2.1 (BUILD): Commenting with rate limits [CP]
- Goal: fans can comment on posts (respect gating).
- Acceptance criteria: rate limits; spam controls; deletes are audited.
- Implementation notes: per-creator moderation permissions.
- Test notes: tests for rate limiting and authorization.

#### Task H2.2 (BUILD): Reporting and moderation actions [CP]
- Goal: user reports for posts/comments/tracks; admin actions to hide/remove/ban.
- Acceptance criteria: reports queue; actions create audit log; content becomes inaccessible fast.
- Implementation notes: include shadow-ban option; store reason codes.
- Test notes: integration tests for state changes and audit logs.

### Story H3: DMCA workflow + repeat infringer policy (BUILD) [CP]
#### Task H3.1 (SPIKE): DMCA ops checklist + rights attestation copy [CP]
- Goal: draft DMCA intake requirements + repeat infringer thresholds and rights attestation UX copy.
- Acceptance criteria: documented workflow + policy draft ready for legal review.
- Implementation notes: not legal advice; get counsel review before launch.
- Test notes: none.

#### Task H3.2 (BUILD): DMCA takedown tooling (admin) [CP]
- Goal: admin can process takedowns/counter-notices and disable content.
- Acceptance criteria: takedown hides metadata and blocks playback; logs and notifications created.
- Implementation notes: keep state machine: `PUBLISHED → TAKEDOWN`; preserve evidence.
- Test notes: integration tests for takedown effects across browse/search/playback.

---

## Epic I — Search + Discovery (Week 10–14) [CP-lite]
Search is important for usability, but can ship with a minimal implementation if needed.

### Story I1: OpenSearch indexing worker (BUILD)
#### Task I1.1 (BUILD): Outbox publisher + index consumer
- Goal: publish catalog events to Redis stream and index into OpenSearch.
- Acceptance criteria: indexing lag visible; reindex job exists.
- Implementation notes: consumer groups; idempotent writes by `trackId`.
- Test notes: integration test with local OpenSearch container.

#### Task I1.2 (BUILD): Search endpoints (creator/track)
- Goal: implement `/search` with autocomplete.
- Acceptance criteria: relevance is acceptable; filters enforce visibility.
- Implementation notes: limit expensive queries; set timeouts.
- Test notes: tests for filtering and latency budget (basic).

---

## Epic J — Analytics + Royalties/Ledger (Week 12–16) [CP-lite]

### Story J1: Daily aggregates (BUILD)
#### Task J1.1 (BUILD): Aggregation job (qualified streams)
- Goal: compute daily aggregates and qualified stream counts.
- Acceptance criteria: rerunnable per date range; ruleVersion recorded.
- Implementation notes: store raw events append-only; conservative fraud filtering in V1.
- Test notes: deterministic fixture tests for threshold logic.

### Story J2: Creator ledger + statements (BUILD)
#### Task J2.1 (BUILD): Ledger entry model (append-only)
- Goal: support membership revenue, platform fees, refunds, payouts as immutable entries.
- Acceptance criteria: statement can be regenerated deterministically; adjustments are separate entries.
- Implementation notes: reconcile to Stripe balances; do not attempt complex multi-rightsholder splits in V1.
- Test notes: unit tests for ledger arithmetic and invariants.

---

## Epic K — Observability, Security Hardening, Launch (Week 15–18) [CP]

### Story K1: Observability “golden paths” (BUILD) [CP]
#### Task K1.1 (BUILD): OTel tracing + structured logs [CP]
- Goal: traces and logs correlated for playback, pipeline, payments.
- Acceptance criteria: `traceId` present in error responses and logs; dashboards exist.
- Implementation notes: use Spring Boot OTel instrumentation; add manual spans for entitlement checks.
- Test notes: unit test that error mapper includes `traceId`.

### Story K2: Backups + restore drill (BUILD) [CP]
#### Task K2.1 (BUILD): Backup plan + staging restore drill [CP]
- Goal: documented RPO/RTO and a successful restore drill.
- Acceptance criteria: restore documented in `docs/11-devops-and-observability.md`; drill executed in staging.
- Implementation notes: Postgres PITR; OpenSearch reindex-from-source.
- Test notes: smoke tests after restore.

### Story K3: Abuse controls + cost guardrails (BUILD) [CP]
#### Task K3.1 (BUILD): Playback abuse detection v1 [CP]
- Goal: detect scraping/account sharing cheaply.
- Acceptance criteria: rate limiting + anomaly flags + admin review tooling.
- Implementation notes: hash IPs; device/session limits; monitor key requests.
- Test notes: simulated abuse test cases.

---

## “Nice-to-have” Backlog (Defer until after V1)
- Collaborative playlists
- Full ML recommendations / embeddings
- Offline playback
- Multi-DRM
- DMs and group communities
- Label/publisher ingestion (DDEX)

