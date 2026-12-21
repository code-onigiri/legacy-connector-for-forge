package dev.modding.legacyconnector.core.util;

import java.lang.reflect.Field;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Shared cached accessors for modern {@link BlockBehaviour} and {@link Explosion} internals used across
 * both the 1.7.10 ({@code LegacyBlockCore}) and 1.12.2 ({@code Legacy1122BlockCore}) block adapters.
 */
public final class ModernBlockAccess {
    private static final Field BLOCK_PROPERTIES = resolveField(BlockBehaviour.class, "properties");
    private static final Field EXPLOSION_RADIUS = resolveField(Explosion.class, "radius");

    private ModernBlockAccess() {}

    private static Field resolveField(Class<?> owner, String name) {
        try {
            return SrgReflect.field(owner, name);
        } catch (NoSuchFieldException e) {
            return null;
        }
    }

    public static BlockBehaviour.Properties properties(BlockBehaviour block) {
        if (block != null && BLOCK_PROPERTIES != null) {
            try {
                return (BlockBehaviour.Properties) BLOCK_PROPERTIES.get(block);
            } catch (IllegalAccessException ignored) {
            }
        }
        return BlockBehaviour.Properties.of();
    }

    public static float explosionRadius(Explosion explosion) {
        if (explosion != null && EXPLOSION_RADIUS != null) {
            try {
                return EXPLOSION_RADIUS.getFloat(explosion);
            } catch (IllegalAccessException ignored) {
            }
        }
        return 4.0F;
    }
}
