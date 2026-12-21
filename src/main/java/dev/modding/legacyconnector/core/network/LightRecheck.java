package dev.modding.legacyconnector.core.network;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/**
 * Re-checks the light of a block whose emission changed while its block state did not (a lamp following the redstone beside it).
 * The server checks its own light engine at once, but 1.21.1 sends light packets only to players at the edge of their view distance:
 * everyone else computes light from the block changes they receive, and this block did not change. So the client is told to check the
 * position too, two ticks later, after the block changes that caused it have been sent.
 */
public final class LightRecheck {
    private static final String FAMILY = "light";
    private static final int DELAY = 2;
    private static final Map<ServerLevel, Map<BlockPos, Long>> PENDING = new ConcurrentHashMap<>();
    private static volatile boolean installed;

    private LightRecheck() {}

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        LegacyNetwork.registerReceiver(FAMILY, (payload, context) -> {
            if (!context.isClientSide()) return;
            context.enqueueWork(() -> ClientSide.apply(payload.data()));
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) flush(level);
        });
        // a level's pending checks go with it: keyed by the level object, they kept every world of a session (and its chunks) alive
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) PENDING.remove(level);
        });
    }

    /** Server thread only (other threads and client levels check their own light engine and need nothing sent). */
    public static void check(Level level, BlockPos pos) {
        level.getChunkSource().getLightEngine().checkBlock(pos);
        if (level instanceof ServerLevel server && server.getServer().isSameThread()) {
            PENDING.computeIfAbsent(server, k -> new HashMap<>()).put(pos.immutable(), server.getGameTime() + DELAY);
        }
    }

    private static void flush(ServerLevel level) {
        Map<BlockPos, Long> pending = PENDING.get(level);
        if (pending == null || pending.isEmpty()) return;
        long now = level.getGameTime();
        Map<ChunkPos, List<BlockPos>> due = new HashMap<>();
        for (var it = pending.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            if (entry.getValue() > now && entry.getValue() <= now + DELAY) continue;
            due.computeIfAbsent(new ChunkPos(entry.getKey()), k -> new ArrayList<>()).add(entry.getKey());
            it.remove();
        }
        due.forEach((chunk, positions) -> dev.modding.legacyconnector.core.network.LegacyNetwork.sendToPlayersTrackingChunk(level, chunk,
                new LegacyPayload(FAMILY, "", 0, encode(positions))));
    }

    static byte[] encode(List<BlockPos> positions) {
        ByteBuffer buffer = ByteBuffer.allocate(positions.size() * Long.BYTES);
        for (BlockPos pos : positions) buffer.putLong(pos.asLong());
        return buffer.array();
    }

    // Keep ClientLevel out of the dedicated server's bytecode verification.
    private static final class ClientSide {
        static void apply(byte[] data) {
            Level level = net.minecraft.client.Minecraft.getInstance().level;
            if (level == null) return;
            ByteBuffer buffer = ByteBuffer.wrap(data);
            while (buffer.remaining() >= Long.BYTES) level.getChunkSource().getLightEngine().checkBlock(BlockPos.of(buffer.getLong()));
        }
    }
}
