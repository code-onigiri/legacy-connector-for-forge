package dev.modding.legacyconnector.core.host;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;

/**
 * The size of a legacy entity's type. Every legacy mob type is built with the default 0.6 x 1.8 (the entity class sets its size in its
 * constructor, which runs only when an entity is made). Spawners and natural spawning test the TYPE's box for room before they make the
 * entity (1.12 and 1.7.10 made it first and tested its own box), so a mob smaller than that box was never spawned where only it fits (a
 * 0.9-high mob that must stand under a ceiling). The size an entity's constructor sets becomes its type's size, once per type.
 */
public final class LegacyTypeSize {
    private static final Set<EntityType<?>> SIZED = ConcurrentHashMap.newKeySet();

    private LegacyTypeSize() {}

    /** Called with a size the legacy entity set while it was being constructed. */
    public static void constructed(EntityType<?> type, float width, float height) {
        if (type == null || width <= 0 || height <= 0 || !SIZED.add(type)) return;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        // the layer's own fallback types stand for many legacy classes
        if (id == null || "legacyconnector".equals(id.getNamespace())) return;
        EntityDimensions now = type.getDimensions();
        if (now.width == width && now.height == height) return;
        ((dev.modding.legacyconnector.mixin.EntityTypeDimensionsAccessor) type)
                .legacyconnector$setDimensions(now.fixed ? EntityDimensions.fixed(width, height) : EntityDimensions.scalable(width, height));
    }
}
