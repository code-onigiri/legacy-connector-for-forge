package dev.modding.legacyconnector.compat.fastutil;

import java.util.function.BiConsumer;

/** fastutil 8.5.18's {@code ObjectBooleanBiConsumer}, see {@link FastutilCompat}. */
@FunctionalInterface
public interface ObjectBooleanBiConsumer<K> extends BiConsumer<K, Boolean> {
    void accept(K key, boolean value);

    @Override
    default void accept(K key, Boolean value) {
        accept(key, value.booleanValue());
    }

    default ObjectBooleanBiConsumer<K> andThen(ObjectBooleanBiConsumer<K> next) {
        return (key, value) -> {
            accept(key, value);
            next.accept(key, value);
        };
    }
}
