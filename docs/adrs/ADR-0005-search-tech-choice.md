# ADR-0005: OpenSearch (V1) vs PostgreSQL Full-Text Search (V1)

## Status
Accepted (2025-12-26)

## Context
We need search for creators, tracks, and releases with:
- autocomplete/typeahead,
- relevance tuning and ranking signals,
- filtering by publish state and gating,
- scalability without impacting transactional DB performance.

Postgres FTS is attractive for simplicity, but has limitations for advanced ranking and autocomplete UX.

## Decision
Use **OpenSearch** for V1 search, with async indexing via outbox events. Maintain a browse/DB fallback when search is degraded.

## Options Considered
1) PostgreSQL FTS
2) OpenSearch (chosen)
3) Hosted search (Algolia)

## Pros / Cons
### 1) PostgreSQL FTS
Pros:
- Minimal infrastructure and operational overhead.
- Strong transactional consistency.
Cons:
- Autocomplete and advanced ranking are harder.
- Search load competes with core transactional workload.

### 2) OpenSearch
Pros:
- Better relevance tuning, analyzers, autocomplete patterns.
- Separates search workload from Postgres.
Cons:
- Additional infra component; indexing lag must be handled.

### 3) Hosted search (Algolia)
Pros:
- Great developer experience and ranking features.
Cons:
- Cost and vendor lock-in; complicates private content/gating scenarios.

## Consequences
- Implement a reindex job and monitor indexing lag.
- Treat OpenSearch as a derived system; Postgres remains source of truth.
- Ensure search never leaks gated/taken-down content to unauthorized users.

## Rollback
If OpenSearch ops overhead is too high for V1:
- Implement minimal Postgres FTS for creator/track search and disable advanced ranking temporarily,
- keep outbox events so OpenSearch can be reintroduced later without redesign.

