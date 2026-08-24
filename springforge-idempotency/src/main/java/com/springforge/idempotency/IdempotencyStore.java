package com.springforge.idempotency;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where results are remembered against their idempotency key.
 *
 * <p>An interface because the right store depends on the service. A single instance can use memory;
 * anything replicated needs Redis, Valkey or a database table, because a key remembered on one
 * instance and a retry that lands on another is not idempotency at all.
 */
public interface IdempotencyStore {

    /** @return the remembered result, or null when this key has not been seen */
    Object find(String key);

    void remember(String key, Object result);

    /**
     * The default, and deliberately the weakest one that is honest about it.
     *
     * <p>In-memory and per-instance. Correct for a single node, useless behind a load balancer, and
     * lost on restart. It exists so the annotation works out of the box in a demo or a test - a
     * service that actually needs the guarantee replaces this bean, and the auto-configuration logs
     * a warning saying so rather than letting anyone assume they are covered.
     */
    final class InMemory implements IdempotencyStore {

        private record Entry(Object result, Instant storedAt) {
        }

        private final Map<String, Entry> entries = new ConcurrentHashMap<>();
        private final Duration retention;

        public InMemory(Duration retention) {
            this.retention = retention;
        }

        @Override
        public Object find(String key) {
            Entry entry = entries.get(key);
            if (entry == null) {
                return null;
            }
            // Expiry checked on read rather than by a sweeper thread. A background task to tidy a
            // map is more machinery than a demo store deserves; a real store has TTL built in.
            if (Instant.now().isAfter(entry.storedAt().plus(retention))) {
                entries.remove(key);
                return null;
            }
            return entry.result();
        }

        @Override
        public void remember(String key, Object result) {
            entries.put(key, new Entry(result, Instant.now()));
        }

        public int size() {
            return entries.size();
        }
    }
}
