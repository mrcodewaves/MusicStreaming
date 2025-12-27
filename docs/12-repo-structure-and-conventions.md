# Repo Structure and Conventions (Monorepo)

This repo is structured to support a **Kotlin/Spring modular monolith** + separate worker(s) + web client, with clean seams for service extraction later.

## 1. Monorepo Folder Structure (Required)
```
.
├── apps/
│   ├── web/                      # React + TypeScript (Vite)
│   │   ├── package.json
│   │   └── src/
│   ├── api/                      # Spring Boot modular monolith (Gradle multi-module)
│   │   ├── settings.gradle.kts
│   │   ├── build.gradle.kts
│   │   ├── app/                  # Spring Boot entrypoint
│   │   │   └── src/
│   │   └── modules/              # Bounded contexts as Gradle subprojects
│   │       ├── shared-kernel/
│   │       │   └── src/
│   │       ├── identity/
│   │       │   └── src/
│   │       ├── catalog/
│   │       │   └── src/
│   │       └── ...
│   └── worker-media/             # Kotlin worker for FFmpeg pipeline
│       ├── build.gradle.kts
│       └── src/
├── packages/
│   └── openapi/                  # OpenAPI 3.0 spec + generated clients
│       ├── openapi.yaml
│       └── generated/
│           ├── typescript/
│           ├── kotlin/
│           └── swift/
├── infra/
│   ├── docker/                   # local docker-compose, dev tooling
│   └── iac/                      # Terraform/OpenTofu (envs + modules)
├── scripts/                      # one-off tooling (must be referenced from Makefile/docs)
└── docs/
```

### Checklist
- [ ] Each `apps/*` and `packages/*` has a `README.md` and its own lockfile where applicable.
- [ ] Keep source code in `src/` within each component (aligns with repo guidelines).
- [ ] Keep generated clients under `packages/openapi/generated/` (never hand-edit).

## 2. Kotlin / Spring Boot Conventions (API + Workers)
### 2.1 Build + formatting
- Gradle Kotlin DSL.
- Formatting: **Spotless** + **ktlint**.
- Static analysis: **detekt** (baseline allowed initially).

### 2.2 Persistence
- Migrations: **Flyway** (schema-per-module).
- Data access (decision captured in ADR): **jOOQ** (preferred) or JPA for simple aggregates; do not mix casually.

### 2.3 Testing (API)
- Unit tests: JUnit 5 + Kotest (optional) + MockK.
- Integration tests: Testcontainers (Postgres + Redis) for module-level boundaries and critical flows.
- Contract tests: validate generated OpenAPI clients compile against the spec.

### Checklist
- [ ] `make lint` runs Spotless + detekt.
- [ ] `make test` runs unit + integration tests (Testcontainers gated to CI or local profile).
- [ ] No tests hit real Stripe/OpenSearch; use fakes or local containers.

## 3. Web Conventions (React + TypeScript)
- Vite + TypeScript strict mode.
- ESLint + Prettier.
- API access via generated OpenAPI client (no hand-written fetch wrappers beyond thin adapters).
- E2E later via Playwright (V1.5+).

### Checklist
- [ ] `npm run typecheck` and `npm run lint` are CI enforced.
- [ ] Do not store auth tokens in localStorage if avoidable; prefer httpOnly refresh cookie + in-memory access token.

## 4. Module Dependency Rules (Must Match Architecture)
### 4.1 Rules
- `apps/api/app` depends on modules, not vice versa.
- Each bounded context is a Gradle module under `apps/api/modules/*`.
- Modules may only depend on:
  - `shared-kernel` (primitives),
  - other modules’ **facades/contracts** (never their internal packages),
  - and shared infrastructure libraries (e.g., `observability`, `security`) if explicitly allowed.
- Cross-module writes are prohibited; interactions happen via facades or events.

### 4.2 Dependency diagram (intended)
```mermaid
flowchart TB
  App[apps/api/app] --> Identity[modules/identity]
  App --> Catalog[modules/catalog]
  App --> Media[modules/media]
  App --> Playback[modules/playback]
  App --> Community[modules/community]
  App --> Payments[modules/payments]
  App --> Entitlements[modules/entitlements]
  App --> Admin[modules/admin]

  Identity --> Shared[modules/shared-kernel]
  Catalog --> Shared
  Media --> Shared
  Playback --> Shared
  Community --> Shared
  Payments --> Shared
  Entitlements --> Shared
  Admin --> Shared

  Playback --> Entitlements
  Community --> Entitlements
  Payments --> Entitlements
```

### Checklist
- [ ] Enforce forbidden dependencies via Gradle constraints (or ArchUnit tests for package rules).
- [ ] Each module owns a Postgres schema (e.g., `identity.*`, `catalog.*`) and migration folder.

## 5. Project Logs
- `docs/PROGRESS.md`: running engineering log (what changed, what’s next, blockers)
- `docs/CHANGELOG.md`: user-facing milestone notes
