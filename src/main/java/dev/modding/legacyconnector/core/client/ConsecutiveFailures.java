package dev.modding.legacyconnector.core.client;

import java.util.concurrent.ConcurrentHashMap;

/**
 * When to give up on a mod's callback that the layer may skip: after {@code limit} failures with no success between them. One failure is
 * often passing (a tile entity that has not arrived yet) and must not switch the callback off for the rest of the session.
 */
public final class ConsecutiveFailures<K> {
    private final ConcurrentHashMap<K, Integer> failures = new ConcurrentHashMap<>();
    private final int limit;

    public ConsecutiveFailures(int limit) {
        this.limit = limit;
    }

    /** Records a failure; true for the first one since the last success. */
    public boolean failed(K key) {
        return failures.merge(key, 1, Integer::sum) == 1;
    }

    public void succeeded(K key) {
        if (!failures.isEmpty()) failures.computeIfPresent(key, (k, n) -> n >= limit ? n : null);
    }

    public boolean givenUp(K key) {
        Integer n = failures.get(key);
        return n != null && n >= limit;
    }
}
