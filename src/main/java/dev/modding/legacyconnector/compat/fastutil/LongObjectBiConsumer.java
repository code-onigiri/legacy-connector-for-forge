package dev.modding.legacyconnector.compat.fastutil;

import java.util.function.BiConsumer;

/** fastutil 8.5.18's {@code LongObjectBiConsumer}, see {@link FastutilCompat}. */
@FunctionalInterface
public interface LongObjectBiConsumer<V> extends BiConsumer<Long, V> {
    void accept(long key, V value);

    @Override
    default void accept(Long key, V value) {
        accept(key.longValue(), value);
    }

    default LongObjectBiConsumer<V> andThen(LongObjectBiConsumer<V> next) {
        return (key, value) -> {
            accept(key, value);
            next.accept(key, value);
        };
    }
}
