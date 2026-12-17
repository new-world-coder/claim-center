# ADR 007 — Bound the process-local cache by entry count

Status: Proposed

## Context

A reusable local cache needs predictable eviction and safe concurrent updates. No measured claim-read hot spot justifies introducing caching into the request path yet.

## Decision

Index each node by key in a hash map and keep the same nodes in a doubly linked list. The front holds the most recently accessed entry. Moving a node and removing the tail take constant time. Lookup and insertion take expected O(1) time, with O(capacity) storage.

Use one monitor for lookup and promotion, update and promotion, and insertion and eviction. Separate locks could let a reader promote a node after another thread evicts it. Serializing hits limits throughput, so measure contention before adopting this in a hot path.

Tenant-owned claim keys must use `tenant:{tenantId}:claim:{claimId}`. Keep authorization and invalidation decisions with the caller. Eviction, restarts and independent replicas make this unsuitable for durable idempotency.

## Alternatives

- An unbounded `HashMap` retains cold entries indefinitely.
- A `ConcurrentHashMap` alone has no recency ordering and cannot coordinate a separate list atomically.
- Redis adds network latency and operational dependencies for a use case that needs no shared state.

## Consequences

The capacity limits entries, not bytes. Each process maintains its own order. No service reads or writes this cache by default. See the [usage guide](../LRU_CACHE.md).
