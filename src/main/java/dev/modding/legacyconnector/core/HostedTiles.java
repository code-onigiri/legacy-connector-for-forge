package dev.modding.legacyconnector.core;

import com.google.common.collect.MapMaker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkStatus;

/**
 * The block entities that host a legacy version's tile entities, by level (one instance per shim, both sides). It answers the legacy worlds' list of
 * loaded tile entities without a walk over the chunks, which a client level cannot offer and which costs time on every read. Levels and hosts are held
 * weakly, so an abandoned client level or a host made for drawing an item goes away by itself.
 *
 * @param <H> the host class (its level is the key it is filed under)
 */
public final class HostedTiles<H> {
    private static final class Hosts<H> {
        /** Host to the number it came in with: 1.7.10 and 1.12.2 listed tile entities in the order they were added. */
        final Map<H, Long> all = new MapMaker().weakKeys().makeMap();
        final AtomicInteger changes = new AtomicInteger();
    }

    private final Map<Object, Hosts<H>> levels = new MapMaker().weakKeys().makeMap();
    private final AtomicLong order = new AtomicLong();

    public void add(Object level, H host) {
        if (level == null) return;
        Hosts<H> h = levels.computeIfAbsent(level, k -> new Hosts<>());
        if (h.all.putIfAbsent(host, order.getAndIncrement()) == null) h.changes.incrementAndGet();
    }

    public void remove(Object level, H host) {
        Hosts<H> h = level == null ? null : levels.get(level);
        if (h != null && h.all.remove(host) != null) h.changes.incrementAndGet();
    }

    /** A host of the level has another legacy tile entity now, or one that is listed differently. */
    public void changed(Object level) {
        Hosts<H> h = level == null ? null : levels.get(level);
        if (h != null) h.changes.incrementAndGet();
    }

    /** Another number after every change of the level's hosts. */
    public int changes(Object level) {
        Hosts<H> h = level == null ? null : levels.get(level);
        return h == null ? 0 : h.changes.get();
    }

    /** The hosts of the level that pass the test, in no particular order. Callable from any thread. */
    public List<H> hosts(Object level, Predicate<H> test) {
        Hosts<H> h = level == null ? null : levels.get(level);
        List<H> out = new ArrayList<>();
        if (h != null) for (H host : h.all.keySet()) if (test.test(host)) out.add(host);
        return out;
    }

    /** The hosts of the level, the longest known first. Callable from any thread. */
    public List<H> hosts(Object level) {
        Hosts<H> h = level == null ? null : levels.get(level);
        if (h == null) return List.of();
        List<Map.Entry<H, Long>> entries = new ArrayList<>(h.all.size());
        for (Map.Entry<H, Long> e : h.all.entrySet()) entries.add(Map.entry(e.getKey(), e.getValue()));
        entries.sort(Map.Entry.comparingByValue());
        List<H> out = new ArrayList<>(entries.size());
        for (Map.Entry<H, Long> e : entries) out.add(e.getKey());
        return out;
    }

    /**
     * Whether the host stands in a loaded chunk of its level: a block entity made to draw an item or a preview has the level too, but no chunk holds it.
     * Never loads a chunk or waits for one; only on the level's own thread.
     */
    public static boolean inChunk(Level level, BlockEntity host) {
        if (level == null || host.isRemoved() || host.getLevel() != level) return false;
        var pos = host.getBlockPos();
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        // the server's getChunk waits for a chunk that is on its way, also when it is asked not to load one: a tile entity reading the list while its
        // own chunk is made ready would wait for itself
        net.minecraft.world.level.chunk.ChunkAccess chunk = level instanceof ServerLevel server ? server.getChunkSource().getChunkNow(x, z) : level.getChunk(x, z, ChunkStatus.FULL, false);
        return chunk instanceof LevelChunk full && full.getBlockEntities().get(pos) == host;
    }
}
