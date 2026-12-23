package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.WorldProvider;
import legacyconnector.v1_12_2.net.minecraft.world.WorldServer;
import legacyconnector.v1_12_2.net.minecraft.world.WorldSettings;
import legacyconnector.v1_12_2.net.minecraft.world.WorldType;
import legacyconnector.v1_12_2.net.minecraft.world.biome.Biome;
import legacyconnector.v1_12_2.net.minecraft.world.biome.BiomeProvider;
import legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_12_2.net.minecraftforge.event.world.WorldEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.LevelEvent;
import dev.modding.legacyconnector.v1_12_2.dimension.SwitchGenerator1122;
import dev.modding.legacyconnector.v1_12_2.entity.Hosts1122;
import dev.modding.legacyconnector.v1_7_10.bridge.LegacySpawn1710;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The first spawn point of an overworld that a 1.12.2 mod shapes, by its world type or a world provider of its own: {@code WorldEvent.CreateSpawnPosition}, then
 * the biome provider's pick and a walk to a column the world provider accepts ({@code canCoordinateBeSpawn}), as {@code WorldServer.createSpawnPosition} did
 * (the 1.7.10 twin is {@link LegacySpawn1710}). Also how far from it new players appear ({@code WorldType.getSpawnFuzz}). Plain worlds keep the modern search.
 */
public final class LegacySpawn1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Spawn");

    private LegacySpawn1122() {}

    static void onCreateSpawn(LevelEvent.CreateSpawnPosition e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        try {
            if (MinecraftForge.EVENT_BUS.mcc$hasListeners(WorldEvent.CreateSpawnPosition.class)) {
                World world = WorldBridge1122.wrap(level);
                if (MinecraftForge.EVENT_BUS.post(new WorldEvent.CreateSpawnPosition(world, new WorldSettings(world.getWorldInfo())))) {
                    e.setCanceled(true);
                    return;
                }
            }
            if (level.dimension() != Level.OVERWORLD) return;
            WorldType type = WorldType.mcc$of(level);
            if (type.mcc$owner == null && !SwitchGenerator1122.replaced()) return;
            World world = WorldBridge1122.wrap(level);
            WorldProvider provider = World.mcc$get$provider(world);
            BlockPos spawn = find(level, provider);
            if (spawn == null) return;
            e.getSettings().setSpawn(spawn, 0.0F);
            LegacySpawn1710.bonusChest(level, spawn);
            e.setCanceled(true);
            LOG.info("World type {} ({}): spawn at {} {} {}, chosen by the mod", type.getName(), provider.getClass().getName(), spawn.getX(), spawn.getY(), spawn.getZ());
        } catch (RuntimeException | LinkageError failure) {
            LOG.warn("The spawn search of a 1.12.2 world failed; the modern spawn search is used: {}", failure.toString());
        }
    }

    private static BlockPos find(ServerLevel level, WorldProvider provider) {
        if (!provider.canRespawnHere()) return BlockPos.ZERO.above(provider.getAverageGroundLevel());
        BiomeProvider biomes = provider.getBiomeProvider();
        if (biomes == null) return null;
        List<Biome> spawnBiomes = biomes.getBiomesToSpawnIn();
        int[] xz = LegacySpawn1710.Search.choose(level.getSeed(), (x, z, range, random) -> {
            var found = biomes.findBiomePosition(x, z, range, spawnBiomes, random);
            return found == null ? null : new int[] {found.getX(), found.getZ()};
        }, provider::canCoordinateBeSpawn, new LegacySpawn1710.Ground(level));
        return new BlockPos(xz[0], LegacySpawn1710.height(level, xz[0], xz[1], provider.getAverageGroundLevel()), xz[1]);
    }

    /** The spawn radius of the overworld: half the fuzz (a width) of a mod's world type that has one of its own, else the game rule. */
    public static int radius(ServerLevel level, int gameRule) {
        if (level.dimension() != Level.OVERWORLD) return gameRule;
        try {
            WorldType type = WorldType.mcc$of(level);
            if (type.mcc$owner != null && Hosts1122.overrides(type.getClass(), "getSpawnFuzz", WorldServer.class, MinecraftServer.class)
                    && WorldBridge1122.wrap(level) instanceof WorldServer world) {
                return Math.max(0, type.getSpawnFuzz(world, world.getMinecraftServer()) / 2);
            }
            var old = legacyconnector.v1_7_10.net.minecraft.world.storage.WorldInfo.mcc$overworldType;
            if (old != null && old.mcc$owner != null && dev.modding.legacyconnector.v1_7_10.entity.LegacyHosts.overrides(old.getClass(), "getSpawnFuzz")) {
                return Math.max(0, old.getSpawnFuzz() / 2);
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("getSpawnFuzz failed: {}", e.toString());
        }
        return gameRule;
    }
}
