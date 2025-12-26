# Search and Discovery

## 1. Indexing Pipeline
### 1.1 Data sources
- Creators, releases, tracks, tags/genres
- Popularity signals from aggregations (plays, likes, follows)

### 1.2 Flow (Outbox-driven)
```mermaid
flowchart LR
  PG[(Postgres)] -->|outbox events| Pub[Outbox Publisher]
  Pub --> Q[Queue/Stream]
  Q --> Indexer[Index Worker]
  Indexer --> OS[(OpenSearch)]
  Indexer --> PG
```

### Checklist
- [ ] Emit events on publish/unpublish/metadata updates.
- [ ] Provide a full reindex command (admin-only).

## 1.3 Outbox event contract (V1)
Outbox record (stored in Postgres):
- `id` (UUIDv7), `type`, `version`, `occurredAt`, `traceId`, `aggregateType`, `aggregateId`, `payloadJson`

Recommended event types:
- `catalog.creator.upserted.v1`
- `catalog.track.upserted.v1`
- `catalog.track.unpublished.v1`
- `community.post.published.v1` (for creator post search later)

Example payload (track upsert):
```json
{
  "trackId": "01J...",
  "creatorId": "01J...",
  "releaseId": "01J...",
  "title": "Example Track",
  "artistName": "Creator Name",
  "isPublished": true,
  "isGated": false,
  "publishedAt": "2025-12-26T05:10:00Z",
  "genres": ["indie", "electronic"],
  "durationMs": 215000
}
```

### Checklist
- [ ] Make consumers idempotent by event `id` + `(type, aggregateId, version)` guardrails.
- [ ] Provide a replay tool by time range and event type.

## 2. MVP Search Features
- Autocomplete (prefix search)
- Full search across creators/tracks/releases
- Filters: type (creator/track), creatorId, “gated” visibility (only show allowed)

### Checklist
- [ ] Apply entitlement filtering at query time or via per-user post-filter.
- [ ] Ensure unpublished/taken down content is excluded.

## 3. Ranking Signals (MVP)
Combine:
- Text relevance (BM25)
- Popularity (plays last 7d, likes, follows) with decay
- Freshness boost for new releases
- Personalization boost:
  - user follows creator
  - user liked track/related tracks

### Checklist
- [ ] Start simple and log ranking inputs for tuning.
- [ ] Add “query analytics” event to improve relevance over time.

## 3.1 MVP ranking implementation (practical)
V1 recommended approach:
1) OpenSearch query returns top N by BM25 + basic boosts.
2) API applies lightweight business filters (published, takedown, gating visibility) and returns results.
3) Store search telemetry for later tuning:
   - query string, latency, result count, top result IDs, user context (logged in, follows count).

```mermaid
flowchart LR
  Query[Search query] --> OS[(OpenSearch)]
  OS --> TopN[Top N hits]
  TopN --> API[API filters + boosts]
  API --> Resp[Response + telemetry]
  Resp --> Events[(SearchPerformed event)]
```

### Checklist
- [ ] Do not leak existence of gated/taken-down content to unauthorized users (treat as “not found” where appropriate).
- [ ] Cap N and enforce timeouts to prevent expensive wildcard queries.

## 4. Recommendations Plan (Phased)
### Phase 1 (V1): Curated + “related by co-listens”
- Curated modules: “New from creators you follow”, “Trending”
- Related: compute co-listen graph from listening events

### Phase 2 (V2): Collaborative filtering / embeddings
- Track embeddings from co-listen sequences
- User embeddings from listening history
- Candidate generation + ranking service

### Checklist
- [ ] Ensure event schema supports: `userId`, `trackId`, `sessionId`, `position`, `context`.
- [ ] Build daily batch job to generate “related tracks” table.

## 5. Required Events (Schema hooks)
Minimum event types:
- `PlaybackStarted`, `PlaybackProgress`, `PlaybackCompleted`
- `SearchPerformed` (query, results count, latency)
- `TrackLiked`, `CreatorFollowed`

### Checklist
- [ ] Version event schema and store raw JSON alongside parsed columns.
- [ ] Ensure PII handling rules (hash or omit where possible).

## 6. OpenSearch Index Design (V1)
### 6.1 Indices + aliases
- `creators_v1_0001` (write index), alias `creators_v1_current`
- `tracks_v1_0001` (write index), alias `tracks_v1_current`

Rotation approach:
- Reindex to `*_0002` and atomically switch alias (zero downtime).

### 6.2 Analyzer/mapping sketch (tracks)
```json
{
  "settings": {
    "analysis": {
      "analyzer": {
        "autocomplete": { "tokenizer": "standard", "filter": ["lowercase", "asciifolding", "edge_ngram"] }
      },
      "filter": {
        "edge_ngram": { "type": "edge_ngram", "min_gram": 2, "max_gram": 20 }
      }
    }
  },
  "mappings": {
    "properties": {
      "trackId": {"type": "keyword"},
      "creatorId": {"type": "keyword"},
      "title": {"type": "text", "analyzer": "standard", "fields": {"ac": {"type": "text", "analyzer": "autocomplete"}}},
      "artistName": {"type": "text", "fields": {"ac": {"type": "text", "analyzer": "autocomplete"}}},
      "genres": {"type": "keyword"},
      "publishedAt": {"type": "date"},
      "isPublished": {"type": "boolean"},
      "isGated": {"type": "boolean"},
      "popularity7d": {"type": "float"}
    }
  }
}
```

### Checklist
- [ ] Protect OpenSearch with network policy and auth; do not expose publicly.
- [ ] Index only non-PII; user personalization happens at query-time in API.
