# Playback and Entitlements

## 1. Playback Request Flow (Exact)
```mermaid
sequenceDiagram
  autonumber
  participant U as Fan Web Client
  participant API as API (Playback)
  participant ENT as Entitlements
  participant CDN as CDN
  participant S3 as Origin (private)

  U->>API: POST /playback/sessions {trackId, context}
  API->>ENT: CheckEntitlement(user, trackId, context)
  ENT-->>API: ALLOW/DENY + reason + limits
  API->>API: Create PlaybackSession + signed manifest URL (TTL)
  API-->>U: {sessionId, manifestUrl, expiresAt}
  U->>CDN: GET manifestUrl
  CDN->>S3: Fetch manifest (cache)
  CDN-->>U: manifest
  U->>CDN: GET segments (ABR)
  U->>API: POST /playback/sessions/{id}/events (progress)
```

### Checklist
- [ ] Ensure manifest URL TTL is short (e.g., 2–5 minutes).
- [ ] Ensure segments are only accessible via CDN (origin private).

## 2. Entitlement Checks (V1 rules)
### 2.1 Inputs
- User authentication state (required for gated content; optional for public tracks)
- Memberships and subscription plan
- Track/release gating policy (public vs tier-gated vs early access)
- Device/session limits
- Territory rules (optional V1; default allow)

### 2.2 Decision output
- `ALLOW` or `DENY` with machine-readable reason:
  - `NOT_LOGGED_IN`, `NO_MEMBERSHIP`, `PAYMENT_REQUIRED`, `TERRITORY_BLOCKED`,
    `DEVICE_LIMIT`, `ABUSE_SUSPECTED`, `CONTENT_TAKEDOWN`

### 2.3 Entitlement sources (unified model)
V1 sources:
- Stripe creator memberships (required)
- (Optional) Stripe platform subscription (later)

V2 sources:
- Apple StoreKit / App Store Server Notifications (subscriptions)
- Google Play Billing (if needed later)

All sources are normalized into **Entitlement Grants** and evaluated by a single **Entitlements module**.

### Checklist
- [ ] Centralize entitlement decisions in one module (no scattered checks).
- [ ] Log denied decisions with reason and traceId.

## 3. Device Limits and Abuse Detection (Minimum viable)
### 3.1 Device/session limits
- Limit concurrent playback sessions per user (e.g., 1–2).
- Limit active refresh sessions (e.g., 5 devices max).

### 3.2 Abuse detection signals (V1)
- Excessive manifest requests per minute per user/IP
- Key endpoint request rate anomalies (if AES-128)
- High fanout of different tracks with minimal play time (scraping)

Actions:
- Soft throttling (429)
- Temporary playback lock (minutes)
- Flag for admin review

### Checklist
- [ ] Implement rate limits (per IP + per user).
- [ ] Add an admin “unlock” action and audit log.

## 4. Counting Plays (Event integrity)
Define “play counted”:
- Count a “stream” only after **N seconds** of listening (e.g., 30s) OR **50%** for short tracks, whichever is smaller.
- Store raw events; compute payable/analytics counts in batch to allow rule changes.

### Checklist
- [ ] Implement raw event ingestion with schema version.
- [ ] Build an aggregation job (daily counts per track/creator).

## 5. Offline Playback (Design only; V2)
Approach:
- Download packaged CMAF segments for selected renditions.
- Encrypt locally with per-device key; require periodic license renewal.
- Entitlement snapshot stored with expiry; revoke on cancellation.

Dependencies:
- DRM or stronger encryption.
- Background downloads and storage management on mobile.

### Checklist
- [ ] Ensure pipeline outputs CMAF-compatible fragments.
- [ ] Add “downloadability policy” per track/tier for future.

## 6. Apple Playback Considerations (Important)
Constraints:
- AVPlayer/HLS clients often **cannot attach custom auth headers** to every segment/key request.
- Even when possible on web, header-based auth is brittle across players and caching layers.

V1 strategy (works for Apple):
- Use **short-TTL signed URLs** for manifests and segments (CDN-signed URL/cookie or S3 presign behind API entitlement checks).
- For AES-128 HLS keys, expose key URIs as **signed URLs** (query-string signature), not “Authorization header required” endpoints.
- Keep signature TTL short and rotate playback session IDs frequently (every playback start).

### Checklist
- [ ] Ensure segment/key URLs work without custom headers in Safari and iOS.
- [ ] Rate limit key requests per session/device/IP and log anomalies.
