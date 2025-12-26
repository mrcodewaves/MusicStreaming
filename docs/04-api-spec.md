# API Spec (REST + OpenAPI 3.0 Contract) — `/api/v1`

## 1. API Principles
- Versioned base path: `/api/v1`
- JSON over HTTPS only
- Idempotency for state-changing endpoints (via `Idempotency-Key`)
- Pagination with cursor (preferred) and stable ordering
- Consistent error format (`code`, `message`, `details`, `traceId`)

### Checklist
- [ ] Define global error codes table.
- [ ] Standardize pagination and filtering patterns.

## 2. Auth Model (OIDC-style, not full OIDC provider)
### 2.1 Tokens
- **Access token**: JWT, 15 minutes
- **Refresh token**: opaque, 30 days, rotated on use
- Refresh reuse detection: revoke session on detected reuse

```mermaid
sequenceDiagram
  autonumber
  participant C as Client
  participant API as API
  participant DB as Postgres

  C->>API: POST /auth/login
  API->>DB: create DeviceSession + refresh hash
  API-->>C: access JWT + refresh (httpOnly cookie or opaque token)
  C->>API: POST /auth/refresh (with refresh)
  API->>DB: rotate refresh + invalidate old
  API-->>C: new access JWT + new refresh
```

### 2.2 Device sessions
- Each login creates `DeviceSession`
- Server stores refresh token hash and metadata
- User can revoke sessions; admin can force revoke

### Checklist
- [ ] Implement refresh rotation and reuse detection.
- [ ] Bind sessions to device fingerprint (soft) + user agent/IP logging.

## 3. Endpoint Groups

### 3.1 Auth
- `POST /auth/register`
- `POST /auth/login`
- `POST /auth/refresh`
- `POST /auth/logout`
- `GET /auth/sessions`
- `DELETE /auth/sessions/{sessionId}`

### 3.2 Users
- `GET /me`
- `PATCH /me`
- `GET /users/{userId}` (public profile)

### 3.3 Creators (Publishing)
- `POST /creators` (become creator)
- `GET /creators/{creatorId}`
- `PATCH /creators/{creatorId}`
- `GET /creators/{creatorId}/tracks`
- `GET /creators/{creatorId}/posts`

### 3.4 Media (Upload + Jobs)
- `POST /media/uploads` (create upload intent; returns presigned URL)
- `POST /media/uploads/{uploadId}/complete`
- `GET /media/jobs/{jobId}`

### 3.5 Catalog (Releases/Tracks)
- `POST /releases`
- `PATCH /releases/{releaseId}`
- `POST /releases/{releaseId}/tracks`
- `PATCH /tracks/{trackId}`
- `POST /tracks/{trackId}/publish`
- `POST /tracks/{trackId}/unpublish`

### 3.6 Playback
- `POST /playback/sessions` (start playback, returns manifest URL)
- `POST /playback/sessions/{sessionId}/events` (progress/heartbeat)

### 3.7 Library
- `POST /library/likes/{trackId}`
- `DELETE /library/likes/{trackId}`
- `GET /library/likes`
- `POST /playlists`
- `PATCH /playlists/{playlistId}`
- `POST /playlists/{playlistId}/items`
- `DELETE /playlists/{playlistId}/items/{itemId}`
- `POST /library/follows/{creatorId}`
- `DELETE /library/follows/{creatorId}`

### 3.8 Community (Fanbase)
- `GET /creators/{creatorId}/tiers`
- `POST /creators/{creatorId}/tiers` (creator only)
- `POST /memberships` (purchase intent)
- `GET /memberships` (my memberships)
- `POST /posts`
- `GET /posts/{postId}`
- `POST /posts/{postId}/comments`
- `GET /posts/{postId}/comments`
- `POST /posts/{postId}/reactions`

### 3.9 Payments
- `POST /payments/checkout` (Stripe Checkout session)
- `POST /payments/webhooks/stripe` (raw body)
- `GET /billing/portal` (Stripe customer portal link)

### 3.10 Admin
- `GET /admin/reports`
- `POST /admin/moderation/actions`
- `POST /admin/dmca/takedowns`
- `GET /admin/audit`

### Checklist
- [ ] Confirm which endpoints are public vs authenticated vs role-gated.
- [ ] Add `X-Request-Id` propagation and return `traceId`.

## 4. OpenAPI Outline (Skeleton)
This is a **contract-first outline** intended to drive implementation; it is not complete.

```yaml
openapi: 3.0.3
info:
  title: MusicStreaming API
  version: 1.0.0
servers:
  - url: https://api.example.com/api/v1
paths:
  /health:
    get:
      summary: Health check
      responses:
        "200":
          description: OK
  /auth/login:
    post:
      summary: Login
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/LoginRequest"
      responses:
        "200":
          description: OK
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/AuthTokens"
        "401":
          $ref: "#/components/responses/Unauthorized"
  /playback/sessions:
    post:
      summary: Start playback session
      security:
        - bearerAuth: []
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: "#/components/schemas/StartPlaybackRequest"
      responses:
        "200":
          description: OK
          content:
            application/json:
              schema:
                $ref: "#/components/schemas/StartPlaybackResponse"
        "403":
          $ref: "#/components/responses/Forbidden"
components:
  securitySchemes:
    bearerAuth:
      type: http
      scheme: bearer
      bearerFormat: JWT
  responses:
    Unauthorized:
      description: Unauthorized
      content:
        application/json:
          schema:
            $ref: "#/components/schemas/ErrorResponse"
    Forbidden:
      description: Forbidden
      content:
        application/json:
          schema:
            $ref: "#/components/schemas/ErrorResponse"
  schemas:
    ErrorResponse:
      type: object
      required: [code, message, traceId]
      properties:
        code: { type: string }
        message: { type: string }
        traceId: { type: string }
        details: { type: object, additionalProperties: true }
        retryable: { type: boolean }
        timestamp: { type: string, format: date-time }
    LoginRequest:
      type: object
      required: [email, password]
      properties:
        email: { type: string, format: email }
        password: { type: string, minLength: 8 }
        deviceName: { type: string }
    AuthTokens:
      type: object
      required: [accessToken, refreshToken, expiresInSeconds]
      properties:
        accessToken: { type: string }
        refreshToken: { type: string }
        expiresInSeconds: { type: integer }
    StartPlaybackRequest:
      type: object
      required: [trackId]
      properties:
        trackId: { type: string }
        context:
          type: object
          additionalProperties: true
    StartPlaybackResponse:
      type: object
      required: [sessionId, manifestUrl, expiresAt]
      properties:
        sessionId: { type: string }
        manifestUrl: { type: string }
        expiresAt: { type: string, format: date-time }
```

### Checklist
- [ ] Keep `packages/openapi/openapi.yaml` as source of truth; generate clients from it in CI.
- [ ] In the API, validate runtime behavior matches the contract (smoke tests + generated-client compilation).

## 5. Error Format (Standard)
All error responses use the same schema:
```json
{
  "code": "PLAYBACK_NOT_ENTITLED",
  "message": "You need an active membership tier to play this track.",
  "details": {"trackId": "01J..."},
  "traceId": "4f7a3f0c8c2a1d7e",
  "retryable": false,
  "timestamp": "2025-12-26T05:10:00Z"
}
```

### Error code guidelines
- `AUTH_*`: authentication failures, token/session issues
- `PERMISSION_*`: RBAC failures
- `CATALOG_*`: publish state / visibility issues
- `MEDIA_*`: upload/pipeline issues
- `PLAYBACK_*`: entitlement/abuse/availability issues
- `PAYMENTS_*`: webhook/purchase state issues
- `COMPLIANCE_*`: takedown/repeat infringer enforcement

### Checklist
- [ ] Ensure every error includes a stable `code` and a `traceId`.
- [ ] Never include secrets or tokens in `details`.

## 6. OpenAPI Client Generation Plan (TS / Swift / Kotlin)
**Contract location**: `packages/openapi/openapi.yaml`

**Generator**: OpenAPI Generator (pinned version; run in CI).
- TypeScript: `typescript-fetch` (or `typescript-axios` if preferred)
- Swift: `swift5`
- Kotlin: `kotlin` (client) for Android/V2

**Compatibility rules**
- Additive changes are allowed in `/api/v1`.
- Breaking changes require `/api/v2` (new endpoints, schemas, or fields).
- Every schema field has clear nullability semantics; avoid ambiguous optionality.

### Checklist
- [ ] Add `make openapi-generate` to regenerate clients deterministically.
- [ ] CI checks that generated clients are up to date (diff fails build).
