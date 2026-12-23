package dev.modding.legacyconnector.v1_7_10.bridge;

import legacyconnector.v1_7_10.net.minecraft.world.WorldProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Legacy numeric dimension ids: 0 overworld, -1 nether, 1 end, other dimensions by hashed id. */
public final class DimensionBridge {
    private DimensionBridge() {}

    public static ServerLevel level(MinecraftServer server, int id) {
        id = legacyconnector.v1_7_10.net.minecraftforge.common.DimensionManager.mcc$resolve(id);
        ServerLevel loaded = loadedInternal(server, id);
        if (loaded != null) return loaded;
        // a mod dimension registered while the server runs: its world is created on first use, as in 1.7.10
        return dev.modding.legacyconnector.v1_7_10.dimension.RuntimeDimensions.getOrCreate(server, id);
    }

    /** The level of a dimension that exists already, without creating one (packets sent to a dimension nobody is in). */
    public static ServerLevel loaded(MinecraftServer server, int id) {
        return loadedInternal(server, legacyconnector.v1_7_10.net.minecraftforge.common.DimensionManager.mcc$resolve(id));
    }

    /** The loaded level of an internal dimension id (DimensionIds), else null. */
    public static ServerLevel loadedInternal(MinecraftServer server, int id) {
        if (server == null) return null; // no server runs yet (mods loading)
        if (id == 0) return server.overworld();
        if (id == -1) return server.getLevel(net.minecraft.world.level.Level.NETHER);
        if (id == 1) return server.getLevel(net.minecraft.world.level.Level.END);
        ServerLevel named = server.getLevel(dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.levelKey(id));
        if (named != null) return named;
        for (ServerLevel level : server.getAllLevels()) {
            if (WorldProvider.mcc$internalId(level.dimension()) == id) return level;
        }
        return null;
    }
}
