# Scope and Milestones (Solo-Dev Realistic)

## 1. Feature Sets

### 1.1 V1 (Legal streaming + creator publishing + memberships)
**Creator**
- Creator onboarding + identity verification (lightweight).
- Upload audio + artwork; publish track + release notes.
- Creator page (bio, links, catalog, posts).
- Membership tiers (monthly) and gated posts/releases.
- Basic analytics: plays, listeners, membership revenue.

**Fan**
- Accounts, follow creators.
- Search creators/tracks/albums.
- Stream playback (HLS).
- Likes and simple playlists.
- Membership purchase via Stripe.
- Comments on posts (gated based on membership).

**Platform**
- Moderation: report content, takedown, ban users, audit log.
- DMCA request intake + takedown workflow.
- Observability + backups.
- Admin console for catalog, users, payments reconciliation.

**Must-have vs Nice-to-have (V1)**
- Must: upload→transcode→playback; Stripe; entitlements; DMCA; admin.
- Nice: collaborative playlists; rich discovery feed; advanced analytics.

### Checklist
- [ ] Confirm V1 excludes mobile clients (web only).
- [ ] Confirm album support in V1 (default: “EP/Album as collection” minimal).

### 1.2 V1.5 (Stabilize + growth + tooling)
- Improved search ranking + “related by co-listens”.
- Queue, repeat/shuffle; playback resume.
- More robust analytics dashboard for creators.
- Community improvements: reactions, pinned posts, basic notifications/email.
- Abuse prevention: rate limiting, device/session management, anti-scraping.
- Operational hardening: staging environment parity, DR drill, cost optimizations.

### Checklist
- [ ] Define top 3 UX gaps from V1 beta to address.
- [ ] Set SLOs and alerting based on real usage.

### 1.3 V2 (Scale + advanced rights + mobile)
- Native mobile apps (V2):
  - iOS/iPadOS/macOS: Swift + SwiftUI
  - Android: Kotlin
- Optional “mobile shell” for V1 only if needed: installable PWA (no offline audio).
- DASH support + CMAF fully; multi-DRM integration.
- Advanced recommendations (embeddings + ranking).
- Label/publisher ingestion (DDEX), multi-rightsholder royalty accounting.
- Creator collaboration tools (splits per track).
- DMs and group/community features.

### Checklist
- [ ] Decide when mobile becomes critical (trigger: daily active listeners threshold).
- [ ] Decide if/when to onboard labels and publishers.

## 2. Milestones (Dependency-Ordered)

```mermaid
flowchart LR
  M0[M0 Foundations] --> M1[M1 Creator Publishing]
  M1 --> M2[M2 Playback + Library]
  M2 --> M3[M3 Payments + Entitlements]
  M3 --> M4[M4 Community + Moderation + DMCA]
  M4 --> M5[M5 Beta Hardening]
  M0 --> M3
```

### Milestone M0 — Foundations (Week 1–2)
Dependencies: none
- Repo + CI + IaC skeleton
- Local dev env (Docker Compose)
- Auth baseline + user model
- Basic web shell (React)

Risks: over-engineering infra too early.

### Checklist
- [ ] `make dev` brings up web+api+db+redis.
- [ ] CI runs unit tests + lint on PR.

### Milestone M1 — Creator Publishing MVP (Week 3–6)
Dependencies: M0
- Creator onboarding + creator page
- Upload audio/artwork to object storage (presigned upload)
- Media pipeline v1: transcode + HLS packaging
- Admin tools for publish/unpublish

Risks: encoding pipeline complexity; storage/CDN misconfig.

### Checklist
- [ ] A creator can publish a track visible to fans.
- [ ] HLS plays on Chrome/Safari/Firefox.

### Milestone M2 — Playback + Library (Week 7–9)
Dependencies: M1
- Playback session + manifest minting
- Likes + playlists
- Listening event capture

Risks: entitlement edge cases; “play counted” logic.

### Checklist
- [ ] Playback start p95 < 2s in staging.
- [ ] Listening events recorded and visible in admin.

### Milestone M3 — Payments + Entitlements (Week 10–12)
Dependencies: M0, M2
- Stripe subscriptions for platform premium (optional) and/or creator memberships (required)
- Entitlement service enforcing access (gated posts/tracks)
- Creator earnings ledger (minimal)

Risks: webhook reliability; refunds/chargebacks; compliance (tax/VAT later).

### Checklist
- [ ] Webhook replay safe (idempotent).
- [ ] Entitlements enforced server-side for manifests and gated content.

### Milestone M4 — Community + Moderation + DMCA (Week 13–15)
Dependencies: M3
- Posts, comments, reactions (optional)
- Report/flag, takedown, user bans
- DMCA intake form + workflow + audit log

Risks: abuse/spam; moderation load.

### Checklist
- [ ] Moderators can remove content quickly.
- [ ] DMCA takedown produces audit trail + notifications.

### Milestone M5 — Beta Launch Hardening (Week 16–18 + buffer)
Dependencies: M4
- Observability (OTel), dashboards, alerts
- Backups + restore drill
- Load test at expected beta scale
- CDN tuning + cost guardrails

Risks: operational instability; cost surprises.

### Checklist
- [ ] Restore drill completed and documented.
- [ ] Load test report meets SLO targets.

## 3. Solo-Dev Timeline (Weeks) + Buffer
Total: **18 weeks + 3-week buffer** (≈ 21 weeks)
- Buffer usage: pipeline fixes, payments edge cases, abuse mitigation.

### Checklist
- [ ] Re-estimate at end of each milestone based on actual velocity.
- [ ] Keep backlog groomed weekly (30–45 minutes).

## 4. Risk Register (Top Items)
- Rights disputes / takedown volume.
- Encoding pipeline failures and long tail of device playback issues.
- Payments webhook drift and entitlement bugs (revenue-impacting).
- Cost spikes from CDN egress.
- Abuse: scraping, account sharing, spam comments.

### Checklist
- [ ] Create an incident playbook for each risk category.
- [ ] Implement cost budgets + alerts before beta.

## 5. Web-First vs Mobile-First Decision (Explicit)
**Decision**: **Web-first** for V1.

Rationale:
- Lowest operational and review overhead (no App Store release gate while iterating).
- Safari supports HLS; other browsers use hls.js; scope is controllable.
- V1 product risk is correctness in **pipeline + playback + payments + moderation**, not native UX polish.

### Trigger conditions to start native mobile (begin V2 work)
Start iOS/Android when one or more are true:
- ≥ 40% of active listeners are on mobile web and retention is materially worse than desktop.
- Background playback or offline playback is required to compete/retain.
- App Store rules force you to support IAP for key monetization flows.

### Checklist
- [ ] Instrument retention and playback reliability by device class (mobile vs desktop).
- [ ] If mobile is a must, ship a PWA shell first and validate demand before native builds.
