# DevOps and Observability (Solo-Operable)

## 1. Environments
- `local`: Docker Compose; MinIO optional; OpenSearch optional (can stub).
- `dev`: shared dev environment, auto-deploy on main.
- `staging`: production-like; used for load tests and release candidates.
- `prod`: locked down; change via CI only.

### Checklist
- [ ] Parity: staging must mirror prod configs (CDN, storage policies) as much as possible.
- [ ] Separate databases and buckets per environment.

## 2. CI/CD Pipeline (GitHub Actions recommended)
Stages:
1) Lint + typecheck
2) Unit tests
3) Build Docker images (web + api + workers)
4) Security scan (SAST + dependency)
5) Deploy to dev/staging (auto) and prod (manual approval)
6) Post-deploy smoke tests

Rollback:
- Keep previous image tag; support quick rollback in IaC.

```mermaid
flowchart LR
  PR[PR opened] --> CI[CI: lint/test/build]
  CI --> Scan[Security scans]
  Scan --> Img[Build/push images]
  Img --> Dev[Deploy dev]
  Dev --> Smoke[Smoke tests]
  Smoke --> Staging[Deploy staging]
  Staging --> Approve{Manual approve}
  Approve --> Prod[Deploy prod]
  Prod --> Monitor[Monitor + alerts]
```

### Checklist
- [ ] `main` branch is always deployable.
- [ ] Add smoke tests: login, fetch catalog, mint manifest.

## 3. Infrastructure as Code (IaC) Layout
Suggested:
- `infra/terraform` modules:
  - network
  - postgres
  - redis
  - opensearch
  - object storage
  - CDN + WAF
  - compute (ECS/K8s) and IAM

### Checklist
- [ ] Single command to provision dev/staging (e.g., `make infra-dev`).
- [ ] State management and secrets handled securely.

## 4. Deployment Model
For solo-dev and small scale:
- Containerized services
- Managed Postgres (RDS/Cloud SQL)
- Managed Redis
- Managed OpenSearch (optional; can self-host early but risk)
- Workers as separate deployment (same codebase)

### Checklist
- [ ] Separate autoscaling for API vs workers.
- [ ] Ensure workers can be drained safely (job visibility timeouts).

## 5. Observability with OpenTelemetry
### 5.1 What to instrument
- API latency, error rates, database query timings
- Playback session mint latency and deny reasons
- Media pipeline job durations and failure reasons
- Stripe webhook processing

### 5.2 Signals
- Metrics: request counts, latency p95/p99, job queue depth
- Logs: structured JSON with trace IDs
- Traces: end-to-end for critical flows

### Checklist
- [ ] Build a “golden dashboard” for playback and pipeline.
- [ ] Alerts for: 5xx rate, playback denies spike, queue depth, pipeline DLQ growth.

## 6. SLOs (Initial)
- API availability: 99.9%
- Playback manifest mint p95: < 200ms
- Pipeline success rate: > 99% for valid uploads

### Checklist
- [ ] Establish error budgets and incident response policy.
- [ ] Add synthetic checks from outside the cluster.

## 7. Runbooks (Minimum)
- Stripe webhook backlog
- Pipeline DLQ processing
- Origin/CDN errors
- Database connection saturation
- “User cannot play gated track” investigation

### Checklist
- [ ] Store runbooks in `docs/runbooks/` (create later).
- [ ] Practice one incident drill before beta.

## 8. Backups and Restore Drills (Launch requirement)
### 8.1 What to back up
- Postgres: daily full + PITR (managed DB), plus schema migrations tracked in repo.
- Redis: treat as cache/queue (no critical data); backup not required for correctness but helpful for debugging.
- Object storage: versioning enabled; lifecycle policies; cross-region replication later.
- OpenSearch: snapshots (or accept reindex from source-of-truth in Postgres for V1).

### 8.2 Restore drills (staging)
Run before public launch and every quarter:
- Restore Postgres to a point-in-time and run smoke tests.
- Validate a full reindex from Postgres to OpenSearch.
- Validate a “media origin unavailable” scenario and recovery steps.

### Checklist
- [ ] Document RPO/RTO targets (even if modest in V1).
- [ ] Automate a monthly restore drill in staging (as feasible).

## 9. Cost Guardrails (CDN egress + storage)
High risk in streaming products is uncontrolled bandwidth and storage growth.

Guardrails:
- Enforce encoding ladder caps (e.g., 256 kbps only for paid tiers if needed).
- Segment TTL and cache tuning; prefer CDN caching over origin hits.
- Budget alerts: CDN egress, object storage, OpenSearch nodes, DB storage.
- Abuse controls that also protect cost: rate limiting + anomaly detection.

### Checklist
- [ ] Add per-environment budgets and alerts before beta invites.
- [ ] Track “cost per 1,000 listening hours” as a first-class KPI.
