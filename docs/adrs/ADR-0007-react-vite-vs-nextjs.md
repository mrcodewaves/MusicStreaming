# ADR-0007: React + Vite (V1) vs Next.js (V1)

## Status
Accepted (2025-12-26)

## Context
V1 is web-first and must ship with minimal operational overhead. We need a modern React + TypeScript developer experience and fast iteration.

Potential future need: SEO for creator pages and public catalog pages (acquisition channel), which SSR/SSG can help with.

## Decision
Use **React + TypeScript + Vite** for the V1 web app (SPA). Revisit Next.js if SEO becomes a primary growth lever or if SSR is required for public pages.

## Options Considered
1) Vite SPA (chosen)
2) Next.js (SSR/SSG)

## Pros / Cons
### 1) Vite SPA
Pros:
- Simple architecture; fast local dev and build times.
- No additional server runtime needed beyond the API + CDN.
- Keeps backend as Kotlin/Spring (no “secondary backend” pressure).
Cons:
- SEO is limited without extra work (pre-rendering or separate marketing site).
- Social sharing previews for deep links may require additional infrastructure.

### 2) Next.js
Pros:
- SSR/SSG/ISR enables SEO-friendly creator/catalog pages.
- Strong ecosystem for routing and data fetching patterns.
Cons:
- Adds a Node runtime/server layer (extra ops and security surface).
- More complexity for auth/session handling across SSR boundaries.

## Consequences
- V1 should focus on product correctness (streaming/payments/moderation).
- If SEO becomes critical, add:
  - either a separate Next.js marketing/creator-pages app,
  - or introduce pre-rendering for selected public routes.

## Rollback
If SPA limitations block growth:
- Introduce Next.js for public pages only (creator landing + catalog browse),
- keep the authenticated “app” portion as SPA, backed by the same OpenAPI contract.

