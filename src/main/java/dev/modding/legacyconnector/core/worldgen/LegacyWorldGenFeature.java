package dev.modding.legacyconnector.core.worldgen;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.slf4j.LoggerFactory;

/**
 * One feature placed once per chunk in every biome (first in the generated biome modifier {@code legacyconnector:legacy_worldgen}),
 * which runs every registered legacy chunk decorator: the populate terrain events, and the legacy world generators that have no
 * placed feature of their own ({@link LegacyGenerators}: registered after the generated pack was built). Legacy decorators wrote into
 * the 2x2 chunk area offset by +8; a modern WorldGenRegion allows writes into all neighbours of the decorated chunk, so those writes
 * are legal.
 */
public class LegacyWorldGenFeature extends Feature<NoneFeatureConfiguration> {
    private static final java.util.concurrent.atomic.AtomicInteger FAILURES = new java.util.concurrent.atomic.AtomicInteger();

    /** Implemented by each legacy family's world generator bridge. */
    public interface Decorator {
        void decorate(WorldGenLevel level, int chunkX, int chunkZ, long seed);
    }

    private static final List<Decorator> DECORATORS = new CopyOnWriteArrayList<>();

    public LegacyWorldGenFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** Set while a legacy generator's populate decorates a chunk (ModernTerrain1710): the legacy world generators stay out. */
    private static final ThreadLocal<Boolean> GENERATORS_OFF = new ThreadLocal<>();

    /**
     * Runs a decoration without the legacy world generators (this feature, the per-generator features and their deep passes). 1.7.10's
     * {@code IChunkProvider.populate} placed the dimension's own features only; the generators ran from {@code GameRegistry.generateWorld},
     * which a mod regenerating a chunk calls separately.
     */
    public static void withoutLegacyGenerators(Runnable decoration) {
        Boolean previous = GENERATORS_OFF.get();
        GENERATORS_OFF.set(Boolean.TRUE);
        try {
            decoration.run();
        } finally {
            if (previous == null) GENERATORS_OFF.remove();
        }
    }

    /** Whether the legacy world generators are left out of the decoration running on this thread. */
    public static boolean legacyGeneratorsOff() {
        return GENERATORS_OFF.get() != null;
    }

    public static void addDecorator(Decorator decorator) {
        DECORATORS.add(decorator);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        dev.modding.legacyconnector.core.ServerWork.enter(); // server work on a generation worker (see ServerWork)
        try {
            dev.modding.legacyconnector.core.SafeLog.repair(); // a thread whose log4j state broke (see SafeLog)
            if (DECORATORS.isEmpty() || legacyGeneratorsOff()) return false;
            WorldGenLevel level = ctx.level();
            int chunkX = ctx.origin().getX() >> 4;
            int chunkZ = ctx.origin().getZ() >> 4;
            for (Decorator d : DECORATORS) {
                try {
                    d.decorate(level, chunkX, chunkZ, level.getSeed());
                } catch (RuntimeException | LinkageError e) {
                    int n = FAILURES.incrementAndGet();
                    if (n <= 3) {
                        dev.modding.legacyconnector.core.SafeLog.error(LoggerFactory.getLogger("LegacyConnector/WorldGen"), "Legacy world generator failed in chunk {},{}", chunkX, chunkZ, e);
                    } else if (n % 200 == 0) {
                        dev.modding.legacyconnector.core.SafeLog.error(LoggerFactory.getLogger("LegacyConnector/WorldGen"), "Legacy world generators failed {} times so far (last: {})", n, e.toString());
                    }
                }
            }
            return true;
        } finally {
            dev.modding.legacyconnector.core.ServerWork.exit();
        }
    }
}
