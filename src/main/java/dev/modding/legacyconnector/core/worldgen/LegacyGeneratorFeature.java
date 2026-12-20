package dev.modding.legacyconnector.core.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code legacyconnector:legacy_generator}: runs exactly one legacy world generator (named by the config, see {@link LegacyGenerators})
 * for the chunk the feature is placed in, with the legacy per-chunk seeding and the mod's generation lock. The feature's own random is
 * not used: the legacy seed formula makes generation the same as on the legacy version. Never throws: a failing generator is logged
 * (throttled) and the chunk goes on.
 */
public class LegacyGeneratorFeature extends Feature<LegacyGeneratorFeature.Config> {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/WorldGen");
    private static final AtomicInteger FAILURES = new AtomicInteger();
    private static final Set<ResourceLocation> UNKNOWN = ConcurrentHashMap.newKeySet();

    /** The id of the legacy generator to run ({@code <modid>:legacy_worldgen/<name>}). */
    public record Config(ResourceLocation generator) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("generator").forGetter(Config::generator)).apply(i, Config::new));
    }

    public LegacyGeneratorFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        dev.modding.legacyconnector.core.ServerWork.enter(); // server work on a generation worker (see ServerWork)
        try {
            dev.modding.legacyconnector.core.SafeLog.repair(); // a thread whose log4j state broke (see SafeLog)
            if (dev.modding.legacyconnector.core.worldgen.LegacyWorldGenFeature.legacyGeneratorsOff()) return false;
            ResourceLocation id = ctx.config().generator();
            LegacyGenerators.Generator g = LegacyGenerators.byId(id);
            if (g == null) {
                if (UNKNOWN.add(id)) LOG.warn("No legacy world generator {} is loaded; its feature does nothing", id);
                return false;
            }
            int chunkX = ctx.origin().getX() >> 4;
            int chunkZ = ctx.origin().getZ() >> 4;
            // what the run builds becomes a locatable structure start (LegacyGeneratorStructures); generation itself is unchanged
            LegacyGeneratorStructures.Observation observed = LegacyGeneratorStructures.begin(ctx.level(), id);
            var audit = dev.modding.legacyconnector.core.worldgen.GenAudit.begin(g.modId(), g.generator(), dev.modding.legacyconnector.core.worldgen.GenAudit.dimensionOf(ctx.level()));
            try {
                g.runner().run(ctx.level(), chunkX, chunkZ);
                return true;
            } catch (RuntimeException | LinkageError e) {
                dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("legacy world generator " + id, g.generator(), e);
                if (observed != null) observed.undone = true; // a failed run is not recorded
                int n = FAILURES.incrementAndGet();
                if (n <= 3) {
                    dev.modding.legacyconnector.core.SafeLog.error(LOG, "Legacy world generator {} ({}) failed in chunk {},{}", id, g.generator().getClass().getName(), chunkX, chunkZ, e);
                } else if (n % 200 == 0) {
                    dev.modding.legacyconnector.core.SafeLog.error(LOG, "Legacy world generators failed {} times so far (last: {}: {})", n, id, e.toString());
                }
                return false;
            } finally {
                dev.modding.legacyconnector.core.worldgen.GenAudit.end(audit);
                LegacyGeneratorStructures.end(observed);
            }
        } finally {
            dev.modding.legacyconnector.core.ServerWork.exit();
        }
    }
}
