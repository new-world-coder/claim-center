package com.claimcenter.common.cache;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import org.junit.jupiter.api.Test;

class LruCacheTest {
    @Test
    void rejectsInvalidCapacityAndNulls() {
        assertThrows(IllegalArgumentException.class, () -> new LruCache<>(0));
        LruCache<String, String> cache = new LruCache<>(1);
        assertThrows(NullPointerException.class, () -> cache.put(null, "value"));
        assertThrows(NullPointerException.class, () -> cache.put("key", null));
        assertThrows(NullPointerException.class, () -> cache.get(null));
        assertEquals(0, cache.size());
    }

    @Test
    void capacityOneReplacesPreviousKey() {
        LruCache<Integer, String> cache = new LruCache<>(1);
        assertTrue(cache.get(1).isEmpty());
        cache.put(1, "first");
        cache.put(2, "second");
        assertTrue(cache.get(1).isEmpty());
        assertEquals(Optional.of("second"), cache.get(2));
        assertEquals(1, cache.size());
    }

    @Test
    void overwritingRefreshesRecencyWithoutGrowing() {
        LruCache<Integer, String> cache = new LruCache<>(2);
        cache.put(1, "old");
        cache.put(2, "cold");
        cache.put(1, "new");
        assertEquals(2, cache.size());
        cache.put(3, "third");
        assertTrue(cache.get(2).isEmpty());
        assertEquals(Optional.of("new"), cache.get(1));
    }

    @Test
    void repeatedHitsKeepHotEntry() {
        LruCache<Integer, Integer> cache = new LruCache<>(2);
        cache.put(0, 0);
        cache.put(1, 1);
        for (int i = 2; i < 100; i++) {
            assertEquals(Optional.of(0), cache.get(0));
            cache.put(i, i);
            assertTrue(cache.get(i - 1).isEmpty());
        }
    }

    @Test
    void concurrentReadsAndWritesRetainEveryKeyWithinCapacity() throws Exception {
        LruCache<Integer, Integer> cache = new LruCache<>(8);
        concurrently(worker -> {
            for (int i = 0; i < 500; i++) {
                cache.put(worker, i);
                assertEquals(Optional.of(i), cache.get(worker));
            }
        });
        assertEquals(8, cache.size());
        for (int key = 0; key < 8; key++) {
            assertEquals(Optional.of(499), cache.get(key));
        }
    }

    @Test
    void concurrentEvictionsKeepExactlyOneEntryPerResidentKey() throws Exception {
        LruCache<Integer, Integer> cache = new LruCache<>(4);
        concurrently(worker -> {
            for (int i = 0; i < 500; i++) {
                int key = (i + worker) % 16;
                cache.put(key, key);
                cache.get(key).ifPresent(value -> assertEquals(Integer.valueOf(key), value));
                assertTrue(cache.size() <= 4);
            }
        });
        int hits = 0;
        for (int key = 0; key < 16; key++) {
            if (cache.get(key).isPresent()) {
                hits++;
            }
        }
        assertEquals(4, hits);
        for (int key = 16; key < 20; key++) {
            cache.put(key, key);
        }
        for (int key = 16; key < 20; key++) {
            assertEquals(Optional.of(key), cache.get(key));
        }
    }

    private static void concurrently(IntConsumer task) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                int worker = i;
                results.add(pool.submit(() -> {
                    start.await();
                    task.accept(worker);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(10, TimeUnit.SECONDS);
            }
        }
    }
}
