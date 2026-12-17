package com.claimcenter.common.cache;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A bounded, process-local cache. Keys must have stable hash codes and equality.
 * The same monitor protects the index and recency list because even a hit mutates both
 * the position of the entry and the order used by the next eviction.
 */
public final class LruCache<K, V> {
    private final int capacity;
    private final Map<K, Node<K, V>> entries = new HashMap<>();
    private final Node<K, V> head = new Node<>(null, null);
    private final Node<K, V> tail = new Node<>(null, null);

    public LruCache(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.capacity = capacity;
        head.next = tail;
        tail.prev = head;
    }

    public synchronized Optional<V> get(K key) {
        Node<K, V> node = entries.get(Objects.requireNonNull(key));
        if (node == null) {
            return Optional.empty();
        }
        unlink(node);
        prepend(node);
        return Optional.of(node.value);
    }

    public synchronized void put(K key, V value) {
        Objects.requireNonNull(key);
        Objects.requireNonNull(value);
        Node<K, V> node = entries.get(key);
        if (node == null) {
            node = new Node<>(key, value);
            entries.put(key, node);
        } else {
            unlink(node);
            node.value = value;
        }
        prepend(node);
        if (entries.size() > capacity) {
            Node<K, V> oldest = tail.prev;
            unlink(oldest);
            entries.remove(oldest.key);
        }
    }

    public synchronized int size() {
        return entries.size();
    }

    private void unlink(Node<K, V> node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    private void prepend(Node<K, V> node) {
        node.prev = head;
        node.next = head.next;
        head.next.prev = node;
        head.next = node;
    }

    private static final class Node<K, V> {
        private final K key;
        private V value;
        private Node<K, V> prev;
        private Node<K, V> next;

        private Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }
}
