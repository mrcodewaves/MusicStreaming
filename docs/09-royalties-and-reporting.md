# Royalties and Reporting (V1: Creator Earnings + Auditability)

## 1. Payable Stream Rules (V1)
Because catalog is creator-owned, royalties are simplified into “creator earnings”.

### 1.1 Definitions
- **Qualified stream**: a listening event that meets threshold:
  - `msPlayed >= min(30_000, trackDurationMs * 0.5)`
- **Unique listener**: distinct `userId` per track per day (for analytics)
- **Excluded**: suspected fraud (scraping), repeated rapid skips, test accounts

### Checklist
- [ ] Store raw events and compute qualified streams in batch.
- [ ] Keep fraud filters conservative in V1; flag for review instead of auto-deny.

## 2. Event Integrity Requirements
- Events must include:
  - `eventId` (UUID), `occurredAt`, `receivedAt`
  - `userId`, `trackId`, `sessionId`, `msPlayed`, `client`
  - `ipHash` (privacy-preserving), `userAgent`
- Deduplicate by `(eventId)` and also by `(sessionId, trackId, occurredAt window)` for client retries.
- Store both raw JSON and parsed columns.

### Checklist
- [ ] Implement idempotent ingestion endpoint.
- [ ] Validate timestamps and clamp impossible values.

## 3. Data Pipeline (Small-scale)
### 3.1 Storage
- `listening_events_raw` (append-only)
- `listening_events_parsed` (structured)
- `stream_aggregates_daily` (per creator/track/day)

### 3.2 Processing
- Nightly batch job:
  - pull raw events
  - dedupe
  - compute qualified streams
  - aggregate counts

```mermaid
flowchart LR
  API[Ingest Events] --> RAW[(Raw Events)]
  RAW --> JOB[Daily Aggregation Job]
  JOB --> AGG[(Daily Aggregates)]
  AGG --> DASH[Creator Analytics]
  AGG --> LEDGER[Revenue Allocation]
```

### Checklist
- [ ] Make jobs re-runnable for any date range.
- [ ] Version aggregation logic (store `ruleVersion` on aggregates).

## 4. Contract Terms Evaluation (V1 minimal)
Revenue sources:
- Creator memberships (fan pays creator)
- Platform subscription (optional) allocated by listening share (future)

V1 recommended:
- Membership revenue flows directly to creator ledger, minus platform fee.
- Listening-based revenue share deferred to V2 unless platform subscription is core.

### Checklist
- [ ] Implement a creator ledger with immutable entries.
- [ ] Provide a reconciliation report matching Stripe payouts/invoices to ledger.

## 5. Statement Generation (Minimal viable)
Monthly statement per creator:
- Total membership revenue
- Platform fees
- Refunds/chargebacks adjustments
- Payouts issued and pending
- Qualified streams and top tracks (for transparency)

Outputs:
- PDF or HTML export
- CSV export for creators

### Checklist
- [ ] Generate statements deterministically (reproducible from ledger + aggregates).
- [ ] Store statement artifacts and checksums.

## 6. Auditability Approach
- Immutable tables:
  - raw events, ledger entries, payout records, admin actions
- Every mutation is an append event; avoid “update in place” for money-related objects.
- All admin actions require reason text and are logged.

### Checklist
- [ ] Implement an audit log schema and write middleware.
- [ ] Add “export all my data” (DSAR) hooks for future compliance.

## 7. Disputes and Corrections (V1 process, simple and auditable)
Common cases:
- Creator disputes qualified stream counts.
- Refunds/chargebacks require revenue adjustment.
- Fraud signals require retroactive exclusion of streams (rare; conservative in V1).

Recommended V1 approach:
- Never mutate historical ledger entries; post **adjustment entries** with references:
  - `adjustmentReason`, `sourceEventId`, `effectiveDate`
- Re-generate statements deterministically from:
  - ledger entries + (optional) aggregated qualified stream tables + adjustment entries
- Provide a lightweight “case” record for disputes (admin notes + timestamps).

### Checklist
- [ ] Add an admin workflow: open dispute → investigate → post adjustment → regenerate statement.
- [ ] Keep correction rules conservative and documented (avoid arbitrary manual edits).
