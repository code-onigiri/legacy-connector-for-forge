package dev.modding.legacyconnector.v1_7_10.dimension;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Monitors of legacy world generation on the server. The old server generated terrain, biomes and population of every dimension on its one
 * thread, so mods keep state between calls in statics: biome layer array caches shared by all their chunk managers (LOTR's, a copy of the
 * vanilla {@code IntCache}), generator fields, shared random sources. Modern worldgen runs on many workers, and a monitor per chunk manager still
 * let two dimensions (or two managers of one dimension: the biome source's and the level's) into the same static cache, which stayed corrupt for
 * the rest of the session.
 *
 * <p>Every call the layer makes into a mod's chunk manager or chunk provider on the server holds the monitor of the mod that wrote that code
 * ({@link #monitor}): its jar's module, the unit those statics live in. So one mod's dimensions (LOTR's Middle-earth and Utumno, Alfheim's four)
 * still generate one call at a time, while the dimensions of different mods generate in parallel; they had all queued on one global monitor
 * before. The layer's own 1.7.10 classes (vanilla providers and managers some mods reuse) share one monitor of their own. The shim's
 * {@code IntCache} hands out fresh arrays, so vanilla layers keep no shared state.
 */
public final class LegacyGeneration {
    private static final Map<Object, Object> MONITORS = new ConcurrentHashMap<>();

    private LegacyGeneration() {}

    private static volatile boolean modeLogged;

    /**
     * Whether a mod runs the game's feature step on parallel workers (C2ME; vanilla runs it on one queue per level). Nothing in the layer
     * depends on the answer, the monitors and mod locks hold either way; it only goes to the log once, so a report says how its legacy
     * generation ran. ScalableLux parallelizes lighting, which runs no legacy code.
     */
    public static boolean parallelFeatures() {
        var list = net.minecraftforge.fml.ModList.get();
        boolean c2me = list != null && list.isLoaded("c2me");
        if (!modeLogged) {
            modeLogged = true;
            boolean lux = list != null && list.isLoaded("scalablelux");
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/WorldGen").info(
                    "Legacy generation: {} feature step{}; legacy code holds its mod's generation monitor and lock (one call per mod at a time), "
                            + "different mods run in parallel", c2me ? "C2ME's parallel" : "the game's serial",
                    lux ? ", ScalableLux lighting (runs no legacy code)" : "");
        }
        return c2me;
    }

    /** The generation monitor of the mod whose code {@code legacy} is (a chunk provider, a chunk manager). */
    public static Object monitor(Object legacy) {
        if (!modeLogged) parallelFeatures();
        if (legacy == null) return LegacyGeneration.class;
        Class<?> type = legacy.getClass();
        Module module = type.getModule();
        Object key = module.isNamed() ? module : type.getClassLoader() != null ? type.getClassLoader() : LegacyGeneration.class;
        return MONITORS.computeIfAbsent(key, k -> new Object());
    }

    // ------------------------------------------------------------------ turn order

    /**
     * Waits for this thread's turn at {@code monitor} for chunk {@code cx, cz} of legacy dimension {@code dimension}: among the callers waiting
     * there, the one whose chunk is nearest a player goes first. One mod's generation runs one call at a time ({@link #monitor}), and the
     * workers took the monitor in no order: a player arriving in fresh land waited for the few chunks around him behind the whole view
     * distance of others (9 s for Alfheim's terrain, whose fills and biome tiles share its monitor). The turn only orders the callers; each
     * still takes the monitor itself, so a caller that sees no progress at the gate for a second goes on to the monitor directly (a turn
     * held by a thread that waits on something this caller holds cannot stall either). A thread already holding the monitor needs no turn.
     */
    public static dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn(Object monitor, int dimension, int cx, int cz) {
        if (dev.modding.legacyconnector.core.worldgen.GenerationTurns.held(monitor)) return dev.modding.legacyconnector.core.worldgen.GenerationTurns.NONE;
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.isSameThread()) return dev.modding.legacyconnector.core.worldgen.GenerationTurns.NONE; // the server thread never queues behind workers
        var level = dimension == 0 ? server.overworld()
                : server.getLevel(dimension == 1 ? net.minecraft.world.level.Level.END : LegacyDimensions.levelKey(dimension));
        return level == null ? dev.modding.legacyconnector.core.worldgen.GenerationTurns.NONE
                : dev.modding.legacyconnector.core.worldgen.GenerationTurns.turn(monitor, level, cx, cz);
    }
}
