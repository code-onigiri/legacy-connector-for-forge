package dev.modding.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.world.WorldServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 1.12.2 counterpart of the 1.7.10 DimensionHooks1710: stale teleporter portals and structure markers. */
public final class DimensionHooks1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    private static volatile int failures;

    private DimensionHooks1122() {}

    public static void register(IEventBus bus) {
        dev.modding.legacyconnector.v1_12_2.compat.StructureMarkers1122.register(bus);
        bus.addListener(LegacySpawn1122::onCreateSpawn);
        bus.addListener((TickEvent.LevelTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel level) || (level.getGameTime() % 20L) != 0L) return;
            try {
                if (WorldBridge1122.wrap(level) instanceof WorldServer ws) ws.mcc$removeStalePortals(level.getGameTime());
            } catch (Throwable t) {
                if (failures++ < 3) LOG.warn("A teleporter's removeStalePortalLocations failed", t);
            }
        });
    }
}
