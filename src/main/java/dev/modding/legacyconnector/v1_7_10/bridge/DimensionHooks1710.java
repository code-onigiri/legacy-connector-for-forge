package dev.modding.legacyconnector.v1_7_10.bridge;

import legacyconnector.v1_7_10.net.minecraft.world.WorldServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hooks of a mod's world provider and teleporters that 1.7.10's server called.
 */
public final class DimensionHooks1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    private static volatile int failures;

    private DimensionHooks1710() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener((TickEvent.LevelTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel level && (level.getGameTime() % 20L) == 0L) staleTeleporters(level);
        });
    }

    private static void staleTeleporters(ServerLevel level) {
        if (!(((dev.modding.legacyconnector.core.perf.LegacySlot) level).legacyconnector$slot1710() instanceof WorldServer ws)) return;
        try {
            ws.mcc$removeStalePortals(level.getGameTime());
        } catch (Throwable t) {
            if (failures++ < 3) LOG.warn("A teleporter's removeStalePortalLocations failed", t);
        }
    }
}
