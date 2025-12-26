# Project Charter — Music Streaming + Publishing + Fanbase Platform

## 1. Vision
Build a production-grade platform that combines:
- **Spotify-like core**: searchable catalog, streaming playback, library (likes/playlists), and discovery at small scale.
- **Patreon-like fanbase**: creator memberships/tiers, gated posts/releases, and community interaction around creators.

The platform launches **legally** by focusing on a **limited catalog** where rights are clear and enforceable (see assumptions).

```mermaid
flowchart LR
  Creator[Creator] -->|Upload + publish| Platform[Platform]
  Platform -->|HLS via CDN| Fan[Fan]
  Fan -->|Follow + library| Platform
  Fan -->|Memberships (Stripe)| Platform
  Platform -->|Analytics + payouts| Creator
```

### Checklist
- [ ] Confirm this product positioning (creator-first streaming + community).
- [ ] Confirm target geography for initial launch (default: US + EU later).
- [ ] Confirm initial monetization (default: subscriptions + memberships).

## 2. Target Users
### 2.1 Creators (artists, labels-as-creators)
Needs:
- Upload and publish tracks reliably.
- Monetize via memberships and/or track access gating.
- See listening analytics and revenue statements.
- Moderate community.

### Checklist
- [ ] Validate creator onboarding and publishing requirements.
- [ ] Validate what “exclusive/early access” must mean in V1.

### 2.2 Fans (listeners + supporters)
Needs:
- Stream music with low friction.
- Follow creators, receive updates, join memberships.
- Participate in comments/community for creators they follow.

### Checklist
- [ ] Validate fan onboarding and payment expectations.
- [ ] Define minimum community features for retention.

## 3. Differentiators (Why this exists)
1) **Unified** creator publishing + streaming + memberships (single platform; no linking multiple tools).
2) **Gated releases**: membership tiers can unlock early access or bonus tracks.
3) **Community-first**: posts + comments tied to releases and creator pages.
4) **Solo-dev operability**: built to run at small scale with managed services and simple ops.

### Checklist
- [ ] Pick the 1–2 differentiators to emphasize on landing pages.
- [ ] Decide whether “gated music” is V1 must-have (default: yes).

## 4. Legal Launch Strategy (Explicit Assumptions)
To launch legally at small scale **without major-label licensing**:
- **Catalog source**: creators upload their own recordings and **attest they own or control** rights to distribute.
- **Terms**: creators grant platform a non-exclusive license to host, transcode, and stream the content to end users.
- **Takedowns**: implement DMCA process + repeat infringer policy.
- **Royalties**: V1 focuses on **creator earnings & payouts** from platform revenue (subscriptions/memberships), not complex multi-rightsholder label publishing splits.

This avoids “Spotify-scale licensing” for major catalogs while still being a real, legal streaming business.

### Checklist
- [ ] Draft creator upload agreement with rights attestation + indemnification.
- [ ] Draft DMCA policy and publish it publicly.
- [ ] Implement takedown tooling before public launch.

## 5. V1 Non-Goals (Explicit)
Not in V1:
- Multi-DRM (Widevine/FairPlay/PlayReady) license server.
- Offline downloads in web/mobile.
- Label/publisher DDEX ingestion and multi-rightsholder royalty accounting.
- Full recommendation ML; start with curated + simple related.
- Real-time chat/DMs (design only).
- Podcast hosting.
- Live audio.
- Smart speaker integrations.

### Checklist
- [ ] Lock these non-goals to prevent scope creep.
- [ ] Revisit at V1.5 planning.

## 6. Success Metrics
### 6.1 Product metrics (small-scale)
- 7-day retention (fans): target ≥ 20% for early cohorts.
- Creator activation: ≥ 60% of onboarded creators publish ≥ 1 track + 1 post.
- Conversion to paid (fans): ≥ 2–5% of active listeners in early stage.
- Playback reliability: manifest mint p95 < 200ms; playback start p95 < 2s (in-region).

### Checklist
- [ ] Add baseline analytics events for these metrics.
- [ ] Decide “activation” definitions for creators and fans.

### 6.2 Operational metrics
- On-call burden: < 2 incidents/week requiring manual intervention.
- Infra cost per 1,000 hours streamed within defined budget (set after beta).

### Checklist
- [ ] Instrument cost tracking (CDN egress + object storage + compute).
- [ ] Create incident runbooks for top failure modes.

## 7. Launch Criteria (V1 “go/no-go”)
Must be true to launch publicly:
- Rights attestation flow + DMCA takedown workflow operational.
- Streaming works end-to-end (upload → transcode → HLS playback).
- Payments work (Stripe), entitlements enforced.
- Basic moderation (report + hide/delete + ban).
- Minimum observability: logs, metrics, tracing, alerting for playback failures.
- Backups and restore tested for DB + object storage.

### Checklist
- [ ] Run a “legal readiness” checklist review.
- [ ] Run a load test to expected beta scale + 2× buffer.
- [ ] Perform a tabletop incident drill for “CDN/origin outage”.
