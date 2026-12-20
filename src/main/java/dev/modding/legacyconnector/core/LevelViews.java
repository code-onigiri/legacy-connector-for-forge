package dev.modding.legacyconnector.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;

/**
 * The level behind a block view. Shape queries ({@code getCollisionShape}, {@code getShape}) reach blocks through any
 * {@link BlockGetter}: a level, but also a chunk or a mod's own fast view of a level (Sable's physics and ship collision walk ships
 * through one). Legacy collision code needs a world, so with a view that is not a level the legacy box could not be asked and the
 * outline (often a full block) stood in: a non-solid block (an intangible relay) became solid there. This finds the level such a
 * view reads; resolvers for mods' own view classes are registered from {@code compat}.
 */
public final class LevelViews {
    private LevelViews() {}

    private static final List<Function<BlockGetter, LevelAccessor>> RESOLVERS = new CopyOnWriteArrayList<>();
    private static final java.util.Set<Class<?>> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void register(Function<BlockGetter, LevelAccessor> resolver) {
        RESOLVERS.add(resolver);
    }

    /** The level the view reads, or null when it is no view of a level (a state-only query). */
    public static LevelAccessor of(BlockGetter getter) {
        if (getter instanceof LevelAccessor level) return level;
        if (getter instanceof net.minecraft.world.level.chunk.LevelChunk chunk) return chunk.getLevel();
        if (getter == null) return null;
        for (var r : RESOLVERS) {
            try {
                LevelAccessor level = r.apply(getter);
                if (level != null) return level;
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(r.getClass())) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Blocks").warn("Level view resolver {} failed: {}", r.getClass().getName(), e.toString());
                }
            }
        }
        return null;
    }
}
