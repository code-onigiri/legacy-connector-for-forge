package dev.modding.legacyconnector.core;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * What a legacy mod set through {@code server.setAnimals} and {@code server.setNpcsEnabled}, which the game had up to 1.15 (MCP {@code setCanSpawnAnimals},
 * {@code setCanSpawnNPCs}): 1.21.1 only answers {@code isSpawningAnimals} and {@code areNpcsEnabled}. As in the old versions, a switch turned off keeps
 * the creatures from spawning and removes those that are there (1.21.1's levels ask both while they tick). A server no mod touched has no entry, and its own answer stands.
 */
public final class ServerSpawnSwitches {
    private static final Map<MinecraftServer, Boolean> ANIMALS = new WeakHashMap<>();
    private static final Map<MinecraftServer, Boolean> NPCS = new WeakHashMap<>();
    private static volatile boolean used;

    private ServerSpawnSwitches() {}

    public static void setAnimals(MinecraftServer server, boolean allowed) {
        set(ANIMALS, server, allowed);
        for (ServerLevel level : server.getAllLevels()) level.setSpawnSettings(server.isSpawningMonsters(), allowed);
    }

    public static void setNpcs(MinecraftServer server, boolean allowed) {
        set(NPCS, server, allowed);
    }

    private static void set(Map<MinecraftServer, Boolean> map, MinecraftServer server, boolean allowed) {
        synchronized (map) {
            map.put(server, allowed);
        }
        used = true;
    }

    public static boolean animals(MinecraftServer server, boolean own) {
        return used ? get(ANIMALS, server, own) : own;
    }

    public static boolean npcs(MinecraftServer server, boolean own) {
        return used ? get(NPCS, server, own) : own;
    }

    private static boolean get(Map<MinecraftServer, Boolean> map, MinecraftServer server, boolean own) {
        synchronized (map) {
            return map.getOrDefault(server, own);
        }
    }
}
