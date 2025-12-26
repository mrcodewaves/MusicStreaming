# Domain Model (Entities, Bounded Contexts, Ownership)

This is the DDD-aligned domain model for the modular monolith. The key production rule is **ownership**: each bounded context owns its data, invariants, and write paths.

## 1. Bounded Contexts + Ownership Rules (Required)

### 1.1 Identity/Auth
Owns:
- `User`, `Credential`, `DeviceSession`, `Role`
Exposes:
- Token issuance/refresh, session revocation, RBAC claims
Reads:
- None (avoid importing business domains into auth)
Emits events:
- `UserRegistered`, `SessionRevoked`, `RoleChanged`

### 1.2 Catalog (Artists/Albums/Tracks/Metadata)
Owns:
- `Creator`, `Release`, `Track`, `GenreTag`, `TrackAccessPolicy`
Exposes:
- Catalog browsing, creator pages, publish/unpublish state
Reads:
- Entitlement decisions (via facade), media publish state (read-only)
Emits events:
- `CreatorCreated`, `ReleasePublished`, `TrackPublished`, `TrackUnpublished`, `TrackMetadataUpdated`

### 1.3 Media (Assets/Transcodes/Manifests/Keys)
Owns:
- `UploadIntent`, `Asset`, `TranscodeJob`, `TrackVersion`, `ManifestRef`, `KeyRef`
Exposes:
- Presigned upload intents, pipeline state, “current version” resolution
Reads:
- Catalog track/release identifiers (as foreign keys only)
Emits events:
- `UploadCompleted`, `TranscodeSucceeded`, `TranscodeFailed`, `TrackVersionPublished`

### 1.4 Library (Likes/Playlists/Follows)
Owns:
- `Like`, `Playlist`, `PlaylistItem`, `Follow`
Exposes:
- Library CRUD, playlist ordering
Reads:
- Catalog metadata for rendering (read-only)
Emits events:
- `TrackLiked`, `TrackUnliked`, `PlaylistCreated`, `CreatorFollowed`

### 1.5 Playback (Sessions/Events)
Owns:
- `PlaybackSession`, `PlaybackEventRaw`, `PlaybackAggregate*`
Exposes:
- Start playback session, mint manifest URL, ingest playback events
Reads:
- Entitlement decisions, media current version/manifests
Emits events:
- `PlaybackStarted`, `PlaybackQualified`, `PlaybackSuspicious`

### 1.6 Fanbase/Community (Tiers/Posts/Comments/Moderation)
Owns:
- `MembershipTier`, `Membership`, `Post`, `PostGate`, `Comment`, `Report`, `ModerationAction`
Exposes:
- Creator tiers, posts feed, gated content, comments + reporting
Reads:
- Entitlement decisions for gating, catalog entities for linking posts to releases
Emits events:
- `TierCreated`, `MembershipActivated`, `PostPublished`, `CommentCreated`, `ContentReported`

### 1.7 Payments/Entitlements
Owns:
- Stripe: `StripeCustomer`, `StripeSubscription`, `StripeEventReceipt`
- Entitlements: `EntitlementGrant`, `EntitlementSnapshot`, `ProductPlan`
Exposes:
- Checkout flows, webhook processing, entitlement evaluation APIs
Reads:
- Catalog/community product definitions (plan mapping), ledger for reconciliation
Emits events:
- `PaymentSucceeded`, `PaymentFailed`, `EntitlementGranted`, `EntitlementRevoked`

### 1.8 Royalties/Ledger (Audit-First Money Model)
Owns:
- `CreatorAccount`, `LedgerEntry`, `Payout`, `Statement`
Exposes:
- Statement generation, payout runs, reconciliation views
Reads:
- Payments events and (optionally) qualified play aggregates
Emits events:
- `LedgerEntryPosted`, `PayoutInitiated`, `StatementGenerated`

### Checklist
- [ ] Each context has its own Postgres schema and migrations folder.
- [ ] Cross-context writes happen only via facades (sync) or outbox events (async).

## 2. Domain Entities (V1 + V2 notes)
### 2.1 Shared identifiers
- IDs: UUIDv7 (preferred) or ULID; never expose sequential integers publicly.
- Public IDs: use the same IDs as internal IDs (acceptable with UUIDv7) or add opaque public IDs.

### 2.2 Core entities by context (V1)
- Identity/Auth: `User`, `DeviceSession`, `Role`, `Credential`
- Catalog: `Creator`, `Release`, `Track`, `TrackAccessPolicy`
- Media: `UploadIntent`, `Asset`, `TranscodeJob`, `TrackVersion`, `ManifestRef`, `KeyRef`
- Library: `Like`, `Playlist`, `PlaylistItem`, `Follow`
- Playback: `PlaybackSession`, `PlaybackEventRaw`
- Community: `MembershipTier`, `Membership`, `Post`, `PostGate`, `Comment`, `Report`, `ModerationAction`
- Payments/Entitlements: `ProductPlan`, `StripeCustomer`, `StripeSubscription`, `StripeEventReceipt`, `EntitlementGrant`, `EntitlementSnapshot`
- Ledger: `CreatorAccount`, `LedgerEntry`, `Payout`, `Statement`

### 2.3 Planned expansions (V2 without rewrite)
- Many-to-many: `TrackContributor` and `ReleaseContributor` (splits/collabs).
- Territory: `TerritoryRule` on `TrackAccessPolicy`.
- DRM policies: `PlaybackProtectionPolicy` per track/version.

### Checklist
- [ ] Define which entities are append-only (`LedgerEntry`, `PlaybackEventRaw`) vs mutable (`CreatorProfile`).
- [ ] Decide soft-delete vs hard-delete per entity (align with compliance requirements).

## 3. Relationship Rules and Invariants (V1)
- A `Creator` is owned by a `User` (creator admin).
- A `Release` belongs to one `Creator` (V1 simplification; V2 adds collaborators).
- A `Track` belongs to one `Release`.
- A `TrackVersion` belongs to one `Track` and is immutable once published.
- `TrackAccessPolicy` is the single source of truth for gating (public/members-only/early access).
- A `MembershipTier` belongs to one `Creator`; a `Membership` links `User ↔ MembershipTier` with `status` + `currentPeriodEnd`.
- A `Post` belongs to one `Creator` and references optional `ReleaseId`/`TrackId`; `PostGate` controls visibility.

### Checklist
- [ ] Keep gating policies in Catalog/Community and evaluated by Entitlements (no duplicated “if tier then allow” logic).
- [ ] Make “publish” state transitions explicit and auditable.

## 4. Mermaid ER Diagram (V1)
```mermaid
erDiagram
  USER ||--o{ DEVICE_SESSION : has
  USER ||--o{ CREDENTIAL : authenticates
  USER ||--o{ PLAYBACK_SESSION : starts
  USER ||--o{ PLAYLIST : owns
  USER ||--o{ PLAYLIST_ITEM : adds
  USER ||--o{ USER_LIKE : likes
  USER ||--o{ USER_FOLLOW : follows

  USER ||--o{ CREATOR : owns
  CREATOR ||--o{ RELEASE : publishes
  RELEASE ||--o{ TRACK : contains
  TRACK ||--o{ TRACK_VERSION : has
  TRACK ||--|| TRACK_ACCESS_POLICY : gated_by
  TRACK_VERSION ||--|| MANIFEST_REF : has
  TRACK_VERSION ||--|| KEY_REF : may_use

  CREATOR ||--o{ MEMBERSHIP_TIER : offers
  MEMBERSHIP_TIER ||--o{ MEMBERSHIP : enrolls
  USER ||--o{ MEMBERSHIP : purchases

  CREATOR ||--o{ POST : writes
  POST ||--o{ POST_GATE : gated_by
  POST ||--o{ COMMENT : has
  USER ||--o{ COMMENT : writes

  USER ||--o{ REPORT : submits
  REPORT ||--o{ MODERATION_ACTION : results_in

  USER ||--o{ STRIPE_CUSTOMER : maps
  STRIPE_CUSTOMER ||--o{ STRIPE_SUBSCRIPTION : has
  USER ||--o{ ENTITLEMENT_SNAPSHOT : receives
  ENTITLEMENT_SNAPSHOT ||--o{ ENTITLEMENT_GRANT : contains

  CREATOR ||--|| BALANCE_ACCOUNT : owns
  BALANCE_ACCOUNT ||--o{ LEDGER_ENTRY : records
  BALANCE_ACCOUNT ||--o{ PAYOUT : pays
  BALANCE_ACCOUNT ||--o{ STATEMENT : summarizes
```

### Checklist
- [ ] Confirm DB schema naming conventions (snake_case).
- [ ] Decide which entities get soft-delete vs hard-delete.

## 5. Integration Events (Outbox)
Emit domain events for:
- `TrackPublished`, `TrackUnpublished`
- `MembershipPurchased`, `MembershipCanceled`
- `PostPublished`
- `StripeWebhookProcessed`

### Checklist
- [ ] Assign event versioning strategy (`type`, `version`, `schema`).
- [ ] Create replay tooling for outbox reprocessing.
