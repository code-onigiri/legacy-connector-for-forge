package dev.modding.legacyconnector.compat.fastutil;

import java.util.function.BiConsumer;

/** fastutil 8.5.18's {@code IntObjectBiConsumer}, see {@link FastutilCompat}. */
@FunctionalInterface
public interface IntObjectBiConsumer<V> extends BiConsumer<Integer, V> {
    void accept(int key, V value);

    @Override
    default void accept(Integer key, V value) {
        accept(key.intValue(), value);
    }

    default IntObjectBiConsumer<V> andThen(IntObjectBiConsumer<V> next) {
        return (key, value) -> {
            accept(key, value);
            next.accept(key, value);
        };
    }
}
