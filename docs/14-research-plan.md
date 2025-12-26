# Research Plan (Timeboxed Spikes + Required Outputs)

Goal: run small, timeboxed spikes that unblock V1 while producing durable artifacts (ADRs, checklists, and implementation-ready commands/config).

```mermaid
flowchart LR
  R1[Rights + DMCA] --> R2[Encoding + Cost]
  R2 --> R3[CDN Signing + Keys]
  R3 --> R4[DRM Landscape]
  R1 --> R5[StoreKit + Entitlements]
  R6[OpenAPI Client Gen] --> R0[Implementation]
  R2 --> R0
  R3 --> R0
  R5 --> R0
```

## Spike R1: Rights Attestation Copy + DMCA Ops Checklist (6–10 hours) [REQUIRED]
**Goal**: make V1 legally defensible with creator-uploaded content only.  
**Outputs**:
- `docs/legal/rights-attestation-copy.md` (draft copy + UX requirements)
- `docs/legal/dmca-ops-checklist.md` (intake → takedown → counter-notice → repeat infringer)
- Update `docs/10-security-privacy-compliance.md` with final workflow shape

### Checklist
- [ ] Define repeat infringer thresholds and escalation steps.
- [ ] Identify required notification templates (creator, claimant).
- [ ] Get legal counsel review before public launch.

## Spike R2: Encoding Ladder Tradeoffs + Cost Model (8–12 hours) [REQUIRED]
**Goal**: pick a ladder that balances quality, egress cost, and device compatibility.  
**Outputs**:
- `docs/benchmarks/encoding-ladder-report.md` (sample encodes + listening tests)
- `docs/benchmarks/cost-model.md` (cost per 1,000 listening hours; scenarios)
- Update `docs/05-media-pipeline.md` with confirmed ladder

### Checklist
- [ ] Test at least 5 tracks across genres (dynamic range matters).
- [ ] Validate on Safari + Chrome + Firefox.
- [ ] Confirm 4s segments vs 6s segments with rebuffer metrics.

## Spike R3: CDN Signing + HLS Key Delivery (4–8 hours) [REQUIRED]
**Goal**: finalize how to protect manifests/segments/keys without brittle header auth.  
**Outputs**:
- `docs/benchmarks/cdn-signing-approach.md` (signed URL vs signed cookie; TTL recommendations)
- `docs/benchmarks/hls-key-delivery.md` (AES-128 key URI strategy; Apple constraints)
- Update `docs/06-playback-and-entitlements.md` with final approach

### Checklist
- [ ] Ensure origin cannot be accessed directly (no public bucket).
- [ ] Validate TTL choices don’t cause playback failures under poor networks.
- [ ] Define abuse monitoring for key requests.

## Spike R4: DRM Vendor Landscape + Adoption Triggers (6–10 hours) [REQUIRED]
**Goal**: define when to move from AES-128 to DRM and what vendor path looks like.  
**Outputs**:
- `docs/benchmarks/drm-vendor-landscape.md` (providers, pricing signals, integration complexity)
- Update ADR `docs/adrs/ADR-0003-aes-128-vs-full-drm.md` with triggers/criteria

### Checklist
- [ ] Identify requirements that force DRM (label deals, premium exclusives).
- [ ] Compare Widevine/FairPlay/PlayReady coverage and operational needs.

## Spike R5: StoreKit Constraints + Entitlement Unification (4–8 hours) [REQUIRED]
**Goal**: plan for iOS subscriptions/IAP and unify with Stripe into one entitlement system.  
**Outputs**:
- `docs/mobile/storekit-constraints.md` (rules summary and architecture constraints)
- ADR `docs/adrs/ADR-0008-stripe-storekit-entitlements.md` (precedence + reconciliation)

### Checklist
- [ ] Decide what can be purchased on web vs must be purchased in-app.
- [ ] Plan App Store Server Notifications ingestion and receipt validation.

## Spike R6: OpenAPI Client Generation (TS + Swift + Kotlin) (4–8 hours) [REQUIRED]
**Goal**: make OpenAPI the stable contract and generate clients reproducibly.  
**Outputs**:
- `docs/engineering/openapi-generation.md` (exact commands + pinned versions)
- `packages/openapi/` layout decisions (generated output paths, linting, CI checks)

### Checklist
- [ ] TS client: confirm bundler compatibility and auth strategy.
- [ ] Swift client: confirm SPM packaging and naming conventions.
- [ ] Kotlin client: confirm Android-friendly (OkHttp) client generation.

