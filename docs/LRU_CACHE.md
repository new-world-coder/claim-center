# Using the local LRU cache

Create one `com.claimcenter.common.cache.LruCache<K, V>` per intended sharing boundary and supply a positive entry count. Keys and values must be non-null. Use stable keys and immutable values because callers share the stored references.

```java
var cache = new LruCache<String, String>(2);
cache.put("a", "first");
cache.put("b", "second");
cache.get("a"); // Refresh a so b is now the oldest.
cache.put("c", "third");
assert cache.get("b").isEmpty();
```

For tenant-owned claims use `tenant:{tenantId}:claim:{claimId}` with canonical IDs and the authenticated tenant. Authorize access before lookup. A cache hit does not establish permission.

A hit or overwrite moves the key to the front. A miss returns `Optional.empty()` without disturbing the order. Each operation is synchronized individually. Two callers can both miss and compute a value. The cache has no expiry or cross-instance invalidation.

Run `mvn -pl services/common test -Dtest=LruCacheTest` from the repository root. See [ADR 007](ADR/ADR-007-CACHE-DESIGN.md) for the tradeoffs.
