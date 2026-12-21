package dev.modding.legacyconnector.core;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.world.ForgeChunkManager;

/**
 * Legacy chunk loader tickets backed by Forge 1.20.1's {@link ForgeChunkManager}.
 */
public final class LegacyChunkLoading {
    public static final ResourceLocation ID = new ResourceLocation("legacyconnector", "legacy_chunk_loading");
    private static final String MOD_ID = "legacyconnector";

    /** Chunks asked for that were not loaded yet: loaded by a temporary ticket first, then forced natively. */
    private static final TicketType<String> PENDING_TICKET = TicketType.<String>create("legacyconnector_forced_pending", java.util.Comparator.<String>naturalOrder());
    private static final Map<ServerLevel, Map<String, Pending>> PENDING = new ConcurrentHashMap<>();

    private record Pending(UUID owner, int x, int z) {}

    private LegacyChunkLoading() {}

    public static void init() {
        // Legacy tickets get fresh owner UUIDs on restore. Do not reinstate the previous session's owners too.
        ForgeChunkManager.setForcedChunkLoadingCallback(MOD_ID, (level, helper) ->
                helper.getEntityTickets().keySet().forEach(helper::removeAllTickets));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent e) -> {
            if (e.phase != net.minecraftforge.event.TickEvent.Phase.END || PENDING.isEmpty()) return;
            for (Iterator<Map.Entry<ServerLevel, Map<String, Pending>>> it = PENDING.entrySet().iterator(); it.hasNext();) {
                var entry = it.next();
                ServerLevel level = entry.getKey();
                Map<String, Pending> map = entry.getValue();
                synchronized (map) {
                    for (Iterator<Map.Entry<String, Pending>> pi = map.entrySet().iterator(); pi.hasNext();) {
                        var p = pi.next();
                        Pending pending = p.getValue();
                        if (level.getChunkSource().getChunkNow(pending.x, pending.z) == null) continue;
                        pi.remove();
                        ForgeChunkManager.forceChunk(level, MOD_ID, pending.owner, pending.x, pending.z, true, true);
                        level.getChunkSource().removeRegionTicket(PENDING_TICKET, new ChunkPos(pending.x, pending.z), 2, p.getKey(), true);
                    }
                    if (map.isEmpty()) it.remove();
                }
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel s) PENDING.remove(s);
        });
    }

    private static String key(UUID owner, int x, int z) {
        return owner + ":" + x + ":" + z;
    }

    /** Forces or releases a chunk for a legacy ticket (any thread: it is run on the server thread). */
    public static void force(ServerLevel level, UUID owner, int x, int z, boolean add) {
        var server = level.getServer();
        if (server.isSameThread()) forceNow(level, owner, x, z, add);
        else server.execute(() -> forceNow(level, owner, x, z, add));
    }

    private static void forceNow(ServerLevel level, UUID owner, int x, int z, boolean add) {
        String key = key(owner, x, z);
        if (add) {
            if (level.getChunkSource().getChunkNow(x, z) != null) {
                ForgeChunkManager.forceChunk(level, MOD_ID, owner, x, z, true, true);
                return;
            }
            Map<String, Pending> map = PENDING.computeIfAbsent(level, l -> new HashMap<>());
            synchronized (map) {
                if (map.put(key, new Pending(owner, x, z)) != null) return;
            }
            level.getChunkSource().addRegionTicket(PENDING_TICKET, new ChunkPos(x, z), 2, key, true);
            return;
        }
        Map<String, Pending> map = PENDING.get(level);
        if (map != null) {
            boolean wasPending;
            synchronized (map) {
                wasPending = map.remove(key) != null;
            }
            if (wasPending) {
                level.getChunkSource().removeRegionTicket(PENDING_TICKET, new ChunkPos(x, z), 2, key, true);
                return;
            }
        }
        ForgeChunkManager.forceChunk(level, MOD_ID, owner, x, z, false, true);
    }
}
