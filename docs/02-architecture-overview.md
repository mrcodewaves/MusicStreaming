# Architecture Overview (Modular Monolith First, Service-Ready)

This document defines a **Kotlin + Spring Boot 3.x (JDK 21)** modular monolith that can be split into services later **without a rewrite**, using explicit seams (module facades + outbox events + schema ownership).

## 1. V1 Technology Stack (Hard Preferences)
- **API backend**: Kotlin + Spring Boot 3.x, JDK 21, Gradle (Kotlin DSL), multi-module.
- **DB (system of record)**: PostgreSQL.
- **Cache / sessions / rate limiting / queues**: Redis.
- **Search**: OpenSearch.
- **Object storage**: S3-compatible (MinIO locally) + CDN in prod.
- **Streaming**: HLS-first, CMAF-friendly packaging.
- **Media pipeline**: Kotlin worker process(es) running FFmpeg; job orchestration via Redis queue in V1 (Kafka optional later).
- **Web**: React + TypeScript + Vite (SSR not required for V1; revisit when SEO becomes a primary acquisition channel).
- **API contract**: OpenAPI 3.0 as versioned contract; generate clients for TS + Swift + Kotlin.

### Checklist
- [ ] Pick initial cloud provider (assume AWS for diagrams; works with any S3-compatible storage).
- [ ] Confirm “web-first” V1 (default: yes) and revisit triggers in `docs/01-scope-and-milestones.md`.

## 2. System Context (V1)
```mermaid
flowchart LR
  subgraph Clients
    Web[Web App<br/>React + TS]
    AdminWeb[Admin UI<br/>Web]
  end

  subgraph Edge
    CDN[CDN + WAF]
  end

  subgraph App
    API[API<br/>Spring Boot Modular Monolith]
    Worker[Worker Media<br/>FFmpeg + Kotlin]
    Indexer[Indexer/Batch Worker<br/>Kotlin]
  end

  subgraph Data
    PG[(PostgreSQL)]
    Redis[(Redis)]
    OS[(OpenSearch)]
    S3[(S3 / MinIO)]
  end

  Stripe[Stripe]
  Apple[Apple App Store Server<br/>(V2)]
  Email[Email Provider]
  OTel[Observability<br/>(OTel Collector / Vendor)]

  Web -->|HTTPS| CDN
  AdminWeb -->|HTTPS| CDN
  CDN -->|HTTPS| API

  API --> PG
  API --> Redis
  API --> OS
  API --> S3
  API --> Stripe
  API --> Email
  API --> OTel

  Worker --> Redis
  Worker --> PG
  Worker --> S3
  Worker --> OTel

  Indexer --> Redis
  Indexer --> PG
  Indexer --> OS
  Indexer --> OTel

  CDN -->|Origin fetch| S3
  API -.-> Apple
```

### Checklist
- [ ] Ensure S3 origin is private (CDN origin access only) and no public buckets.
- [ ] Confirm whether V1 needs email (password reset / verification / DMCA notices; default: yes).

## 3. Modular Monolith: Module Boundaries (V1)
Single deployable API with strict internal boundaries. Each module:
- owns its **DB schema + migrations**,
- exposes a **public facade interface** (contract) used by other modules,
- emits **integration events** via an outbox (for async work now and service extraction later).

### 3.1 Modules (V1)
- **Identity/Auth**: users, credentials, sessions, JWT/refresh rotation, RBAC.
- **Catalog**: creators, releases, tracks, metadata, visibility and access policies.
- **Media**: uploads, assets, transcode jobs, published versions, manifests/keys metadata.
- **Library**: likes, follows, playlists.
- **Playback**: playback sessions, manifest minting, event ingestion.
- **Community**: tiers, memberships, posts, comments, moderation/reporting.
- **Payments**: Stripe customers/subscriptions, webhooks, invoices/refunds.
- **Entitlements**: unified entitlement engine (Stripe now; StoreKit later).
- **Royalties/Ledger**: auditable earnings ledger + statements (simple V1).
- **Analytics**: raw events, aggregation jobs, dashboards (thin V1).
- **Search**: indexing contracts + query endpoints (OpenSearch).
- **Admin**: admin APIs, audit log, operational workflows (DMCA, user reports, pipeline DLQ).

### 3.2 Shared Kernel (strictly limited)
Shared primitives only (no business logic):
- IDs (UUIDv7/ULID), timestamps, money type, error model, pagination primitives, tracing utilities.

### Checklist
- [ ] Enforce module dependency direction in Gradle (only depend on facades/contracts).
- [ ] Ban cross-module DB writes (read-only views only via explicit “read models” when necessary).

## 4. Explicit Seams for Future Service Extraction (Exact)
Design seams now so extracting a module later is a replacement of transport, not a rewrite.

### 4.1 Seam types
1) **Facade interfaces**: each module exposes `XxxFacade` (sync calls) returning DTOs.
2) **Outbox integration events**: stable event contracts for async side effects (indexing, analytics, notifications, pipeline).
3) **Schema ownership**: each module owns tables in `schema_name.*`; migrations live with the module.
4) **Idempotency + correlation**: every command/event has `idempotencyKey` and `traceId` so retries survive distributed extraction.

### 4.2 Extraction candidates (and triggers)
| Candidate service | Modules | Extract when |
|---|---|---|
| Media Service | Media + Worker Media | pipeline throughput, isolation needs, or separate team ownership |
| Playback Service | Playback + Entitlements | low-latency needs, independent scaling, abuse controls |
| Payments Service | Payments + Ledger | compliance, reconciliation complexity, separate access controls |
| Search/Discovery | Search + Analytics | index lag/ranking experimentation needs separate deploy cadence |
| Community Service | Community + Moderation | safety tooling and content workflows become large |

### Checklist
- [ ] Define event versioning rules and compatibility policy (producer never breaks consumers).
- [ ] Ensure each module’s facade has no Spring framework types (pure Kotlin types) to ease extraction.

## 5. Component Diagram (V1)
```mermaid
flowchart TB
  API[Spring Boot App]

  subgraph API_Modules[API Modules (single deployable)]
    Auth[Identity/Auth]
    Catalog[Catalog]
    Media[Media]
    Playback[Playback]
    Library[Library]
    Community[Community]
    Payments[Payments]
    Entitlements[Entitlements]
    Ledger[Royalties/Ledger]
    Search[Search]
    Analytics[Analytics]
    Admin[Admin]
    Shared[Shared Kernel]
  end

  API --> API_Modules

  Auth --> Shared
  Catalog --> Shared
  Media --> Shared
  Playback --> Shared
  Library --> Shared
  Community --> Shared
  Payments --> Shared
  Entitlements --> Shared
  Ledger --> Shared
  Search --> Shared
  Analytics --> Shared
  Admin --> Shared

  Playback --> Entitlements
  Community --> Entitlements
  Media --> Catalog
  Search --> Catalog
  Search --> Community
  Payments --> Entitlements
  Payments --> Ledger
  Analytics --> Playback
  Admin --> Catalog
  Admin --> Media
  Admin --> Community
  Admin --> Payments
```

### Checklist
- [ ] Make dependency edges explicit via Gradle `api`/`implementation` separation.
- [ ] Add an architectural test (or build rule) that prevents forbidden imports.

## 6. Key Data Flows (V1)

### 6.1 Upload → Transcode → Publish
```mermaid
flowchart LR
  Creator[Creator Web] -->|Presigned upload| S3Raw[(S3 raw)]
  Creator -->|Complete upload| API
  API -->|Enqueue job| RedisQ[(Redis queue)]
  Worker -->|Pull job| RedisQ
  Worker -->|Read raw| S3Raw
  Worker -->|Write HLS + keys| S3Pub[(S3 published)]
  Worker -->|Update publish state| PG[(Postgres)]
  API -->|Emit events| Outbox[(PG outbox)]
  Outbox --> Indexer
  Indexer --> OS[(OpenSearch)]
```

### 6.2 Playback (Entitlement-gated)
```mermaid
sequenceDiagram
  autonumber
  participant C as Client
  participant API as API (Playback)
  participant ENT as Entitlements
  participant CDN as CDN
  participant S3 as S3 Origin (private)

  C->>API: POST /playback/sessions {trackId}
  API->>ENT: EvaluateEntitlement(user, trackId)
  ENT-->>API: ALLOW/DENY + reason + limits
  API-->>C: {manifestUrl (signed), expiresAt}
  C->>CDN: GET manifestUrl
  CDN->>S3: Origin fetch (cached)
  C->>CDN: GET segments (ABR)
```

### Checklist
- [ ] Keep entitlement checks in API (not CDN) for V1; consider edge compute only after strong logging/controls exist.
- [ ] Ensure clients never rely on custom headers for segment/key requests (Apple constraints).

