package dev.modding.legacyconnector.core;

import com.google.common.collect.BiMap;
import com.google.common.collect.ForwardingMap;
import com.google.common.collect.ForwardingSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Live views of the tables legacy loaders kept as fields (Forge's registry maps, FML's entity tables, a chunk's tile entities) over the
 * layer's own stores. A view reads the store on every call, so a mod that keeps the reference sees later changes, and its writes go to the
 * store through the given callbacks: putting an entry registers it, removing one removes it from the store.
 */
public final class LiveMaps {
    private LiveMaps() {}

    /** A map view: {@code read} answers the current contents, {@code put} and {@code remove} change the store. */
    public static <K, V> Map<K, V> map(Supplier<Map<K, V>> read, BiConsumer<K, V> put, Consumer<K> remove) {
        return new LiveMap<>(read, put, remove);
    }

    /** A bimap view; its inverse is live and writable too. */
    public static <K, V> BiMap<K, V> biMap(Supplier<BiMap<K, V>> read, BiConsumer<K, V> put, Consumer<K> remove) {
        return new LiveBiMap<>(read, put, remove);
    }

    private static final class LiveMap<K, V> extends ForwardingMap<K, V> {
        private final Supplier<Map<K, V>> read;
        private final BiConsumer<K, V> put;
        private final Consumer<K> remove;

        LiveMap(Supplier<Map<K, V>> read, BiConsumer<K, V> put, Consumer<K> remove) {
            this.read = read;
            this.put = put;
            this.remove = remove;
        }

        @Override protected Map<K, V> delegate() {
            Map<K, V> m = read.get();
            return m == null ? Map.of() : m;
        }

        @Override public V put(K key, V value) {
            V old = get(key);
            put.accept(key, value);
            return old;
        }

        @Override public void putAll(Map<? extends K, ? extends V> map) {
            for (var e : map.entrySet()) put(e.getKey(), e.getValue());
        }

        @SuppressWarnings("unchecked")
        @Override public V remove(Object key) {
            V old = get(key);
            if (old != null || containsKey(key)) remove.accept((K) key);
            return old;
        }

        @Override public void clear() {
            for (K key : new java.util.ArrayList<>(delegate().keySet())) remove.accept(key);
        }

        @Override public Set<K> keySet() {
            return new LiveKeys<>(this, () -> delegate().keySet());
        }
    }

    private static final class LiveBiMap<K, V> extends ForwardingMap<K, V> implements BiMap<K, V> {
        private final Supplier<BiMap<K, V>> read;
        private final BiConsumer<K, V> put;
        private final Consumer<K> remove;

        LiveBiMap(Supplier<BiMap<K, V>> read, BiConsumer<K, V> put, Consumer<K> remove) {
            this.read = read;
            this.put = put;
            this.remove = remove;
        }

        @Override protected BiMap<K, V> delegate() {
            BiMap<K, V> m = read.get();
            return m == null ? com.google.common.collect.ImmutableBiMap.of() : m;
        }

        @Override public V put(K key, V value) {
            V old = get(key);
            put.accept(key, value);
            return old;
        }

        @Override public V forcePut(K key, V value) {
            return put(key, value);
        }

        @Override public void putAll(Map<? extends K, ? extends V> map) {
            for (var e : map.entrySet()) put(e.getKey(), e.getValue());
        }

        @SuppressWarnings("unchecked")
        @Override public V remove(Object key) {
            V old = get(key);
            if (old != null || containsKey(key)) remove.accept((K) key);
            return old;
        }

        @Override public void clear() {
            for (K key : new java.util.ArrayList<>(delegate().keySet())) remove.accept(key);
        }

        @Override public Set<K> keySet() {
            return new LiveKeys<>(this, () -> delegate().keySet());
        }

        @Override public Set<V> values() {
            return delegate().values();
        }

        @Override public BiMap<V, K> inverse() {
            return new LiveBiMap<>(() -> delegate().inverse(), (v, k) -> put.accept(k, v), v -> {
                K key = delegate().inverse().get(v);
                if (key != null) remove.accept(key);
            });
        }
    }

    /** A key set whose removals remove the entry from the map. */
    private static final class LiveKeys<K> extends ForwardingSet<K> {
        private final Map<K, ?> map;
        private final Supplier<Set<K>> keys;

        LiveKeys(Map<K, ?> map, Supplier<Set<K>> keys) {
            this.map = map;
            this.keys = keys;
        }

        @Override protected Set<K> delegate() {
            return new java.util.LinkedHashSet<>(keys.get());
        }

        @Override public boolean remove(Object key) {
            boolean had = map.containsKey(key);
            map.remove(key);
            return had;
        }

        @Override public java.util.Iterator<K> iterator() {
            java.util.Iterator<K> it = delegate().iterator();
            return new java.util.Iterator<>() {
                K last;

                @Override public boolean hasNext() {
                    return it.hasNext();
                }

                @Override public K next() {
                    return last = it.next();
                }

                @Override public void remove() {
                    map.remove(last);
                }
            };
        }
    }
}
