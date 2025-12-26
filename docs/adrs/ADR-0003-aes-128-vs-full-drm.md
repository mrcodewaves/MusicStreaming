# ADR-0003: Signed URLs + AES-128 HLS (V1) vs DRM (V1)

## Status
Accepted (2025-12-26)

## Context
V1 must deter hotlinking and casual scraping, but we are not building a major-label DRM-grade system yet.
- Full DRM (Widevine/FairPlay/PlayReady) requires license server integration, certificate management, device testing, and often vendor contracts.
- As a solo developer, DRM-first would delay launch significantly.

## Decision
Use **short-TTL signed URLs** for manifests/segments and **AES-128 HLS encryption** for V1. Plan for **multi-DRM in V2** (prefer vendor integration).

## Options Considered
1) Signed URLs only (no encryption)
2) Signed URLs + AES-128 (chosen)
3) Full DRM in V1

## Pros / Cons
### 1) Signed URLs only
Pros:
- Simple; minimizes player complexity.
Cons:
- Segments are still plain; easier for casual capture and sharing.

### 2) Signed URLs + AES-128
Pros:
- Works broadly with HLS clients, including Apple.
- Keys can be controlled and rate limited.
- Meaningfully reduces casual scraping/hotlinking.
Cons:
- Not strong DRM; determined attackers can still capture audio.
- Key delivery and caching require careful design.

### 3) Full DRM in V1
Pros:
- Stronger protection; may satisfy more demanding licensors.
Cons:
- High complexity and ops burden; significant launch delay.

## Consequences
- Playback flow must not depend on custom auth headers for segment/key fetch (Apple constraints).
- Monitor key request patterns and implement rate limiting/abuse controls.
- Maintain per-track policy flags so DRM can be introduced later without schema churn.

## Rollback
If AES-128 + signing is insufficient (licensing requirements or unacceptable piracy impact):
- Integrate a DRM vendor and ship multi-DRM license flows in V2,
- optionally require DRM only for specific tracks/tiers first (policy-driven rollout).

