package dev.modding.legacyconnector.compat.fastutil;

import java.util.function.BiConsumer;

/** fastutil 8.5.18's {@code ObjectLongBiConsumer}, see {@link FastutilCompat}. */
@FunctionalInterface
public interface ObjectLongBiConsumer<K> extends BiConsumer<K, Long> {
    void accept(K key, long value);

    @Override
    default void accept(K key, Long value) {
        accept(key, value.longValue());
    }

    default ObjectLongBiConsumer<K> andThen(ObjectLongBiConsumer<K> next) {
        return (key, value) -> {
            accept(key, value);
            next.accept(key, value);
        };
    }
}
