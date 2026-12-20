package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.LoggerFactory;

/**
 * Bridges that feed a 1.7.10 mod through the mod's own inter-mod message API (the way another 1.7.10 mod would): a hook registered for a mod
 * id runs once, right before that mod's IMC messages are delivered (after every mod's init, so the pack's items and ore dictionary are
 * complete), and queues its messages with {@code FMLInterModComms.sendMessage}.
 */
public final class ImcHooks {
    private static final Map<String, List<Runnable>> HOOKS = new ConcurrentHashMap<>();

    private ImcHooks() {}

    private static final List<Runnable> AFTER_LOAD = new CopyOnWriteArrayList<>();

    /** Runs once every legacy mod has finished postInit (all their machine recipe tables are filled). */
    public static void afterLoad(Runnable hook) {
        AFTER_LOAD.add(hook);
    }

    public static void runAfterLoad() {
        for (Runnable hook : AFTER_LOAD) {
            try {
                hook.run();
            } catch (RuntimeException | LinkageError e) {
                LoggerFactory.getLogger("LegacyConnector/IMC").warn("After-load hook failed", e);
            }
        }
        AFTER_LOAD.clear();
    }

    public static void beforeDelivery(String legacyModId, Runnable hook) {
        HOOKS.computeIfAbsent(legacyModId.toLowerCase(Locale.ROOT), k -> new CopyOnWriteArrayList<>()).add(hook);
    }

    /** Runs (once) the hooks of a mod whose messages are about to be delivered. */
    public static void beforeDelivery(String legacyModId) {
        List<Runnable> hooks = HOOKS.remove(legacyModId.toLowerCase(Locale.ROOT));
        if (hooks == null) return;
        for (Runnable hook : hooks) {
            try {
                hook.run();
            } catch (RuntimeException | LinkageError e) {
                LoggerFactory.getLogger("LegacyConnector/IMC").warn("IMC hook for {} failed", legacyModId, e);
            }
        }
    }
}
