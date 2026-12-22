package dev.modding.legacyconnector.compat.fastutil;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.objects.AbstractObject2LongMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMaps;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongMaps;

/**
 * fastutil API newer than the 8.5.12 Minecraft 1.20.1 ships, as GT New Horizons uses it (its GTNHextLib brings 8.5.18; a second copy of the
 * game's own packages cannot be loaded): the unboxed {@code forEach} of the maps and {@code Object2LongMap.entry}.
 */
public final class FastutilCompat {
    private FastutilCompat() {}

    public static <V> void forEach(Int2ObjectMap<V> map, IntObjectBiConsumer<? super V> consumer) {
        Int2ObjectMaps.fastForEach(map, e -> consumer.accept(e.getIntKey(), e.getValue()));
    }

    public static <V> void forEach(Long2ObjectMap<V> map, LongObjectBiConsumer<? super V> consumer) {
        Long2ObjectMaps.fastForEach(map, e -> consumer.accept(e.getLongKey(), e.getValue()));
    }

    public static <K> void forEach(Object2LongMap<K> map, ObjectLongBiConsumer<? super K> consumer) {
        Object2LongMaps.fastForEach(map, e -> consumer.accept(e.getKey(), e.getLongValue()));
    }

    public static <K> void forEach(Object2BooleanMap<K> map, ObjectBooleanBiConsumer<? super K> consumer) {
        Object2BooleanMaps.fastForEach(map, e -> consumer.accept(e.getKey(), e.getBooleanValue()));
    }

    public static <K> Object2LongMap.Entry<K> entry(K key, long value) {
        return new AbstractObject2LongMap.BasicEntry<>(key, value);
    }
}
