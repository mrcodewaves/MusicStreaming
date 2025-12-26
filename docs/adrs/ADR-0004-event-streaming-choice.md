# ADR-0004: Redis Queue/Streams (V1) vs Kafka (V1)

## Status
Accepted (2025-12-26)

## Context
We need asynchronous processing for:
- media pipeline job orchestration,
- search indexing,
- analytics aggregation triggers,
- notifications.

Kafka is a strong long-term solution but adds operational overhead and costs. V1 must be solo-operable while preserving a clean migration path.

## Decision
Use **Postgres transactional outbox + Redis queues/streams** in V1. Keep event contracts stable so we can migrate to Kafka/managed streaming later.

## Options Considered
1) Redis queues/streams + Postgres outbox (chosen)
2) Kafka from day 1
3) Managed queue (SQS/PubSub) + outbox

## Pros / Cons
### 1) Redis + outbox
Pros:
- Redis is already required; low incremental ops cost.
- Outbox provides transactional consistency and replay capability.
- Fast to implement and good enough for early scale.
Cons:
- Less ideal for high throughput and long retention.
- Requires careful consumer idempotency and DLQ patterns.

### 2) Kafka
Pros:
- Strong durability, replay, ecosystem, scaling.
Cons:
- Operationally heavy for V1; slows iteration.

### 3) Managed queue + outbox
Pros:
- Reduced ops burden vs Kafka; strong durability.
Cons:
- Adds vendor coupling; may complicate local dev parity.

## Consequences
- Every consumer must be idempotent (by event ID) and support retries + DLQ.
- We must ship a replay tool (time range/event type) to support backfills and recovery.
- Migration path: swap Redis transport for Kafka while keeping outbox and event schemas stable.

## Rollback
If Redis becomes unreliable/insufficient:
- Move the transport to Kafka (managed if possible) and keep the outbox publisher unchanged,
- run dual-publish during migration to avoid consumer downtime.

