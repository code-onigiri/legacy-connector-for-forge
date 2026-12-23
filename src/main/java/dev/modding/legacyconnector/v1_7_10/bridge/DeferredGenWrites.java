package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import dev.modding.legacyconnector.core.worldgen.PackedChunkWrites;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Blocks a legacy populator places beyond the chunks its generation region covers. 1.7.10 generated or loaded any chunk a
 * populator wrote to; a modern region only holds the chunk being decorated and its neighbours, and the writes were dropped.
 * Witchery's Torment dimension builds its six 63-block mazes while populating chunk (0, 0), so the far half of every level was
 * missing and the Lord of Torment, spawned at z 36, fell into the void. The writes are kept per chunk and placed once that chunk
 * is loaded as a full chunk (at once, if it already is).
 *
 * <p>A position waits once, with the last block written there ({@link PackedChunkWrites}); how much may wait is limited by memory, and what finds no
 * room is dropped with a warning that says how many blocks.
 */
public final class DeferredGenWrites {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/WorldGen");
    /**
     * What all waiting writes may take together, and those of one generator (a runaway generator must not exhaust the heap, nor use up the room
     * of every other one: a mod that builds a huge island from a populator). By memory, not by number: see {@link PackedChunkWrites}.
     */
    private static final long MAX_BYTES = 64L << 20;
    private static final int PER_SOURCE = (int) ((MAX_BYTES / 2) / 28); // PackedChunkWritesTest: a write takes 28 bytes at most in a well filled chunk
    /** Beta's writes keep a saved, ordered record each and are limited by number, on their own. */
    private static final int MAX_INTERCEPTED = 1_000_000;

    /**
     * A write that is not a plain block: a block entity to fill, a redstone update, a Beta interception write (which has a saved record of its own), or
     * a block over such a one. Plain blocks and metadata changes are packed in {@link Waiting#blocks}.
     */
    private record Write(BlockPos pos, BlockState state, int meta, Consumer<BlockEntity> attach, boolean intercepted, long durable) {
        Write(BlockPos pos, BlockState state, int meta) {
            this(pos, state, meta, null, false, 0);
        }
    }

    /**
     * What waits for one chunk. The packed blocks (a block state id, or {@code -1 - metadata} for a metadata change of the block found there) are placed
     * first, each position's last one only, then the others in order. Guarded by itself.
     */
    private static final class Waiting {
        final PackedChunkWrites blocks = new PackedChunkWrites();
        final java.util.ArrayList<Write> others = new java.util.ArrayList<>(0);
        /** What {@link #BYTES} holds for it. */
        int charged;

        int bytes() {
            return 160 + blocks.bytes() + others.size() * 72;
        }

        boolean isEmpty() {
            return blocks.size() == 0 && others.isEmpty();
        }
    }

    /**
     * What fills the block entity of a waiting block, and the same as a tag of that block entity's own (as {@code saveCustomOnly} gives it; null when
     * there is nothing to keep), for a server that stops before the block is placed.
     */
    private record Fill(Consumer<BlockEntity> attach, Function<BlockState, net.minecraft.nbt.CompoundTag> contents) implements Consumer<BlockEntity> {
        @Override
        public void accept(BlockEntity be) {
            attach.accept(be);
        }
    }

    /** The blocks of Beta interception writes, per position (what a populator that reads the block back sees). */
    private static final Map<ServerLevel, Map<BlockPos, BlockState>> STATES = new ConcurrentHashMap<>();
    /** Stand-ins for the tile entities of deferred blocks, per position. */
    private static final Map<ServerLevel, Map<BlockPos, Object>> TILES = new ConcurrentHashMap<>();

    /** The attach write that still counts, per position: one queued for a block that was replaced since is skipped. */
    private static final Map<ServerLevel, Map<BlockPos, Consumer<BlockEntity>>> ATTACHES = new ConcurrentHashMap<>();

    private static final Map<ServerLevel, Map<Long, Waiting>> PENDING = new ConcurrentHashMap<>();
    /** Chunks with writes on their border that wait for a neighbouring chunk, by that neighbour. */
    private static final Map<ServerLevel, Map<Long, java.util.Set<Long>>> NEIGHBOURS = new ConcurrentHashMap<>();
    /** Beta interception writes waiting. */
    private static final AtomicInteger COUNT = new AtomicInteger();
    /** Heap taken by {@link #PENDING}, and the packed blocks in it. */
    private static final java.util.concurrent.atomic.AtomicLong BYTES = new java.util.concurrent.atomic.AtomicLong();
    private static final AtomicInteger BLOCKS = new AtomicInteger();
    private static volatile boolean listening;

    /** Generators by number (0 = unknown, and every one past the last number), the blocks each has waiting and lost, and the loss it is reported at next. */
    private static final Map<String, Integer> SOURCES = new ConcurrentHashMap<>();
    private static final AtomicInteger NEXT_SOURCE = new AtomicInteger(1);
    private static final java.util.concurrent.atomic.AtomicIntegerArray OWN = new java.util.concurrent.atomic.AtomicIntegerArray(PackedChunkWrites.MAX_SOURCE + 1);
    private static final Map<String, long[]> DROPPED = new ConcurrentHashMap<>();
    /** Sources whose first deferred write was logged (once each). */
    private static final java.util.Set<String> loggedSources = ConcurrentHashMap.newKeySet();

    private static int source(String name) {
        if (name == null) return 0;
        Integer known = SOURCES.get(name);
        if (known != null) return known;
        return SOURCES.computeIfAbsent(name, k -> {
            int n = NEXT_SOURCE.getAndIncrement();
            return n <= PackedChunkWrites.MAX_SOURCE ? n : 0;
        });
    }

    /** Counts blocks that found no room, and says how many: at the first loss of a generator, then whenever its total has doubled. */
    private static void dropped(String name, int blocks) {
        if (blocks <= 0) return;
        String who = name == null ? "(unknown)" : name;
        long total;
        long[] t = DROPPED.computeIfAbsent(who, k -> new long[] {0, 1});
        synchronized (t) {
            total = t[0] += blocks;
            if (total < t[1]) return;
            t[1] = total * 2;
        }
        LOG.warn("{} block(s) placed by {} past its chunks were dropped, {} so far: too many wait for chunks that do not exist yet ({} of its own, at most {}; {} KiB in all, at most {})",
                blocks, who, total, OWN.get(source(name)), PER_SOURCE, BYTES.get() >> 10, MAX_BYTES >> 10);
    }

    /** Brings {@link #BYTES} up to date with a chunk's writes; {@code gone}: they have left the queue. */
    private static void charge(Waiting w, boolean gone) {
        int now = gone ? 0 : w.bytes();
        BYTES.addAndGet(now - w.charged);
        w.charged = now;
    }

    /** Takes the writes waiting for a chunk out of the queue, or null. */
    private static Waiting take(ServerLevel level, long key) {
        Map<Long, Waiting> byChunk = PENDING.get(level);
        Waiting w = byChunk == null ? null : byChunk.remove(key);
        if (w != null) release(w);
        return w;
    }

    private static void release(Waiting w) {
        synchronized (w) {
            charge(w, true);
            BLOCKS.addAndGet(-w.blocks.size());
            w.blocks.forEach((x, y, z, value, source) -> OWN.decrementAndGet(source));
        }
    }

    private DeferredGenWrites() {
    }

    private static final AtomicInteger QUEUED_TOTAL = new AtomicInteger(), APPLIED_GEN = new AtomicInteger(), APPLIED_LOADED = new AtomicInteger();

    /** Counters for diagnostics: writes queued, placed during their chunk's generation, placed in loaded chunks, and still waiting. */
    public static String stats() {
        int waitingChunks = 0;
        for (var m : PENDING.values()) waitingChunks += m.size();
        return "queued=" + QUEUED_TOTAL.get() + " placedDuringGeneration=" + APPLIED_GEN.get() + " placedInLoadedChunks=" + APPLIED_LOADED.get()
                + " waiting=" + (BLOCKS.get() + COUNT.get()) + " bytes=" + BYTES.get() + " inChunks=" + waitingChunks;
    }

    /** Chunks of a level that still have writes waiting (diagnostics): packed chunk positions. */
    public static long[] pendingChunks(ServerLevel level) {
        Map<Long, Waiting> m = PENDING.get(level);
        if (m == null) return new long[0];
        return m.keySet().stream().mapToLong(Long::longValue).toArray();
    }

    /**
     * Set in a packed block state id whose direction comes from the walls (1.7.10 and older: LegacyFrontFacing, LegacyTorchSupport), which can be read only when
     * the block is placed. A metadata write to the waiting block clears it, and so does saving to disk.
     */
    static final int FROM_WALLS = 1 << 30;
    /** The same for an unpacked block write: its {@code meta} (not {@link #REDSTONE_UPDATE}, which places nothing). */
    static final int META_FROM_WALLS = -3;

    /** The packed value of a waiting block after a metadata write: the block with that metadata, and a direction of its own from then on. */
    static int withMetadata(int waiting, int meta) {
        return net.minecraft.world.level.block.Block.getId(BlockBridge.withMeta(stateOf(waiting), meta));
    }

    static BlockState stateOf(int value) {
        return net.minecraft.world.level.block.Block.stateById(value & ~FROM_WALLS);
    }

    public static void block(ServerLevel level, BlockPos pos, BlockState state) {
        block(level, pos, state, false);
    }

    /** @param fromWalls whether 1.7.10 took the block's direction from the walls: any furnace, dispenser or chest, and a torch with metadata 0 */
    public static void block(ServerLevel level, BlockPos pos, BlockState state, boolean fromWalls) {
        if (level.isOutsideBuildHeight(pos)) return;
        BlockState old = pendingState(level, pos);
        // writing the block that is already waiting there changes nothing (cave carvers line their walls again at every step)
        if (old == state) return;
        // another block ends the tile entity: a generator that builds over its own work (Advanced Lightsabers' Sith tomb clears and places
        // its chests twice) gets a new stand-in, copied after the new block; reusing the old one left the second chest empty, and
        // The Betweenlands' dungeon, which puts urns, rune doors and alcoves on one spot in turn, got the earlier block's tile entity
        if (old != null && !sameBlock(old, state)) {
            Map<BlockPos, Object> tiles = TILES.get(level);
            if (tiles != null && tiles.remove(pos) != null) {
                Map<BlockPos, Consumer<BlockEntity>> attaches = ATTACHES.get(level);
                if (attaches != null) attaches.remove(pos);
            }
        }
        if (overIntercepted(level, pos, state, fromWalls ? META_FROM_WALLS : -1)) return;
        int id = net.minecraft.world.level.block.Block.getId(state);
        plain(level, pos, fromWalls ? id | FROM_WALLS : id);
    }

    /** A write over a waiting Beta one keeps its turn after it; false when there is none. */
    private static boolean overIntercepted(ServerLevel level, BlockPos pos, BlockState state, int meta) {
        Map<BlockPos, BlockState> states = STATES.get(level);
        if (states == null || states.isEmpty()) return false;
        BlockPos key = pos.immutable();
        if (states.computeIfPresent(key, (p, was) -> state != null ? state : BlockBridge.withMeta(was, meta)) == null) return false;
        add(level, new Write(key, state, meta));
        return true;
    }

    /** Records a packed write: with the generator run of this thread, else in the queue. */
    private static void plain(ServerLevel level, BlockPos pos, int value) {
        String name = dev.modding.legacyconnector.core.worldgen.InPlaceStructureGuard.currentSource();
        int source = source(name);
        Run run = RUN.get();
        if (run == null) {
            if (loggedSources.add(name == null ? "?" : name)) logFirst(level, name, pos);
            if (!queue(level, key(pos), w -> merge(w, pos.getX(), pos.getY(), pos.getZ(), value, source, true, false))) dropped(name, 1);
            return;
        }
        if (run.name == null) run.name = name;
        Waiting w = run.top().at(level, key(pos));
        // the run is held no larger than the queue would let it grow
        int before = w.blocks.size();
        if (run.blocks >= PER_SOURCE && w.blocks.get(pos.getX(), pos.getY(), pos.getZ()) == PackedChunkWrites.NONE) {
            run.dropped++;
            return;
        }
        merge(w, pos.getX(), pos.getY(), pos.getZ(), value, source, false, false);
        run.blocks += w.blocks.size() - before;
    }

    private static void logFirst(ServerLevel level, String name, BlockPos pos) {
        LOG.info("Legacy generator {} writes past its generation region (first at {} in {}); those blocks are placed when their chunk loads",
                name == null ? "(unknown)" : name, pos, level.dimension().location());
    }

    /** The block of an unpacked write is about to stand: it waits no more. */
    private static void forget(ServerLevel level, Write w) {
        Map<BlockPos, BlockState> states = STATES.get(level);
        if (states == null) return;
        if (w.state != null) states.remove(w.pos, w.state);
        else states.remove(w.pos);
    }

    /**
     * Puts one packed write into a chunk's: a write to a waiting position replaces the one there, a metadata change of a waiting block becomes that
     * block's. {@code counted}: the chunk is in the queue, whose limits hold unless {@code always}. False when there was no room.
     */
    private static boolean merge(Waiting w, int x, int y, int z, int value, int source, boolean counted, boolean always) {
        int had = w.blocks.get(x, y, z);
        boolean inPlace = false;
        if (had == PackedChunkWrites.NONE) {
            if (counted && !always && (BYTES.get() >= MAX_BYTES || source != 0 && OWN.get(source) >= PER_SOURCE)) return false;
        } else if (had >= 0) {
            BlockState was = stateOf(had);
            if (value < 0) {
                value = withMetadata(had, -1 - value);
                inPlace = true;
            } else {
                inPlace = sameBlock(was, stateOf(value)); // its tile entity stays, so does its turn
            }
        }
        if (counted) {
            if (had != PackedChunkWrites.NONE) OWN.decrementAndGet(w.blocks.sourceOf(x, y, z));
            else BLOCKS.incrementAndGet();
            OWN.incrementAndGet(source);
        }
        w.blocks.put(x, y, z, value, source, inPlace);
        return true;
    }

    /**
     * Whether two states are the same block to legacy code: the members of one flattened legacy block (its metadata) are, so a metadata change keeps the
     * tile entity, as 1.7.10/1.12 {@code TileEntity.shouldRefresh} did.
     */
    private static boolean sameBlock(BlockState a, BlockState b) {
        if (a.is(b.getBlock())) return true;
        if (a.getBlock() instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter x
                && b.getBlock() instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter y) return x.baseBlock() == y.baseBlock();
        if (a.getBlock() instanceof dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block) return false;
        return a.getBlock().getClass() == b.getBlock().getClass(); // a vanilla block's colours and kinds were one block
    }

    /** A Beta generation callback already handled this write before it entered the deferred queue. */
    public static void interceptedBlock(ServerLevel level, BlockPos pos, BlockState state) {
        // vb1_7_3 not supported in this port
    }

    public static void restoreIntercepted(ServerLevel level,long durable,BlockPos pos,BlockState state,boolean attachment,net.minecraft.nbt.CompoundTag tile){
        // vb1_7_3 not supported in this port
    }

    /** Called after the original populator has finished filling its retained stand-ins. */
    public static void snapshotInterceptedTiles(ServerLevel level){
        // vb1_7_3 not supported in this port
    }

    /** The stand-in tile entity of a deferred block, or null. */
    public static Object standIn(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Object> m = TILES.get(level);
        return m == null ? null : m.get(pos);
    }

    /** The populator set a tile entity itself: it replaces the stand-in (when a block is waiting there). */
    public static boolean replaceStandIn(ServerLevel level, BlockPos pos, Object tile) {
        Map<BlockPos, Object> m = TILES.get(level);
        if (m == null || !m.containsKey(pos)) return false;
        m.put(pos.immutable(), tile);
        return true;
    }

    /** The block still waiting to be placed at the position (by the generator run of this thread, or in the queue), or null. */
    public static BlockState pendingState(ServerLevel level, BlockPos pos) {
        Map<BlockPos, BlockState> m = STATES.get(level);
        BlockState intercepted = m == null ? null : m.get(pos);
        if (intercepted != null) return intercepted;
        if (level.isOutsideBuildHeight(pos)) return null;
        long key = key(pos);
        Run run = RUN.get();
        if (run != null) {
            for (int i = run.layers.size() - 1; i >= 0; i--) {
                BlockState held = stateIn(run.layers.get(i).get(level, key), pos);
                if (held != null) return held;
            }
        }
        Map<Long, Waiting> byChunk = PENDING.get(level);
        return byChunk == null || byChunk.isEmpty() ? null : stateIn(byChunk.get(key), pos);
    }

    /**
     * The block of an earlier run that waits for a chunk the generator can write itself (a neighbour of the one it decorates, not decorated yet), or
     * null. The old game had it in the chunk already, so the generator must see it, and what it writes there replaces it ({@link #overwritten}).
     */
    public static BlockState waitingInReach(ServerLevel level, BlockPos pos) {
        Map<Long, Waiting> byChunk = PENDING.get(level);
        if (byChunk == null || byChunk.isEmpty()) return null;
        Waiting w = byChunk.get(key(pos));
        return w == null || level.isOutsideBuildHeight(pos) ? null : stateIn(w, pos);
    }

    /** A generator writes a block straight into a chunk: an older one that still waits for this position must not be placed over it later. */
    public static void overwritten(ServerLevel level, BlockPos pos) {
        Map<Long, Waiting> byChunk = PENDING.get(level);
        if (byChunk == null || byChunk.isEmpty()) return;
        long key = key(pos);
        if (!byChunk.containsKey(key)) return;
        boolean[] gone = {false};
        int[] was = {PackedChunkWrites.NONE, 0};
        var others = new java.util.ArrayList<Write>(0);
        byChunk.computeIfPresent(key, (k, w) -> {
            synchronized (w) {
                int source = w.blocks.sourceOf(pos.getX(), pos.getY(), pos.getZ());
                was[0] = w.blocks.get(pos.getX(), pos.getY(), pos.getZ());
                was[1] = source;
                if (w.blocks.remove(pos.getX(), pos.getY(), pos.getZ())) {
                    gone[0] = true;
                    BLOCKS.decrementAndGet();
                    OWN.decrementAndGet(source);
                }
                gone[0] |= w.others.removeIf(o -> o.durable == 0 && !o.intercepted && o.pos.equals(pos) && others.add(o));
                if (gone[0]) charge(w, w.isEmpty());
                return w.isEmpty() ? null : w;
            }
        });
        if (!gone[0]) return;
        VERSION.incrementAndGet();
        Map<BlockPos, Object> tiles = TILES.get(level);
        Object tile = tiles == null ? null : tiles.remove(pos);
        Map<BlockPos, Consumer<BlockEntity>> attaches = ATTACHES.get(level);
        Consumer<BlockEntity> attach = attaches == null ? null : attaches.remove(pos);
        Run run = RUN.get();
        if (run != null) run.top().cleared.add(new Cleared(level, pos.immutable(), was[0], was[1], others, tile, attach));
    }

    /**
     * A generator changes the metadata of a block of an earlier run that waits for a chunk it can write itself ({@link #waitingInReach}): the waiting
     * block takes it on, and keeps its tile entity. False when no block waits there.
     */
    public static boolean metaInReach(ServerLevel level, BlockPos pos, int meta) {
        if (waitingInReach(level, pos) == null) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        int source = source(dev.modding.legacyconnector.core.worldgen.InPlaceStructureGuard.currentSource());
        Run run = RUN.get();
        queue(level, key(pos), w -> {
            if (run != null) run.top().cleared.add(new Cleared(level, pos.immutable(), w.blocks.get(x, y, z), w.blocks.sourceOf(x, y, z), java.util.List.of(), null, null));
            return merge(w, x, y, z, -1 - meta, source, true, true);
        }, false);
        return true;
    }

    /** What a generator run replaced of the waiting writes of earlier ones: back in the queue when the run is undone. */
    private record Cleared(ServerLevel level, BlockPos pos, int value, int source, java.util.List<Write> others, Object tile, Consumer<BlockEntity> attach) {
        void restore() {
            long key = key(pos);
            if (value != PackedChunkWrites.NONE) putBack(level, key, pos.getX(), pos.getY(), pos.getZ(), value, source);
            if (!others.isEmpty()) queue(level, key, w -> w.others.addAll(others), false);
            if (tile != null) TILES.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).put(pos, tile);
            if (attach != null) ATTACHES.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).put(pos, attach);
        }
    }

    private static BlockState stateIn(Waiting w, BlockPos pos) {
        if (w == null) return null;
        int value;
        synchronized (w) {
            value = w.blocks.get(pos.getX(), pos.getY(), pos.getZ());
        }
        return value < 0 ? null : stateOf(value); // a metadata change alone names no block
    }

    /**
     * The stand-in tile entity of the deferred block at the position: made by {@code factory} (given the pending state) on first
     * request, and handed to {@code attach} when the block is placed, so what the populator stored in it (chest loot) is not lost.
     * Null when no block is waiting there or the factory made none.
     */
    public static Object tile(ServerLevel level, BlockPos pos, Function<BlockState, Object> factory, Consumer<BlockEntity> attach) {
        return tile(level,pos,factory,attach,false);
    }
    /** @param contents what the stand-in holds now, as a tag of the block entity the given block makes; null for nothing. Saved with the waiting blocks. */
    public static Object tile(ServerLevel level, BlockPos pos, Function<BlockState, Object> factory, Consumer<BlockEntity> attach,
            Function<BlockState, net.minecraft.nbt.CompoundTag> contents) {
        return tile(level, pos, factory, new Fill(attach, contents), false);
    }
    public static Object interceptedTile(ServerLevel level,BlockPos pos,Function<BlockState,Object> factory,Consumer<BlockEntity> attach){
        return tile(level,pos,factory,attach,true);
    }
    private static Object tile(ServerLevel level, BlockPos pos, Function<BlockState, Object> factory, Consumer<BlockEntity> attach,boolean intercepted) {
        BlockState state = pendingState(level, pos);
        if (state == null) return null;
        BlockPos key = pos.immutable();
        Map<BlockPos, Object> tiles = TILES.computeIfAbsent(level, l -> new ConcurrentHashMap<>());
        Object existing = tiles.get(key);
        if (existing != null) return existing;
        if(intercepted&&!reserveIntercepted())return null;
        boolean reserved=intercepted;
        try{
        Object made = factory.apply(state);
        if (made == null){if(reserved)COUNT.decrementAndGet();return null;}
        long durable = 0L;
        Object raced = tiles.putIfAbsent(key, made);
        if (raced != null){if(reserved){COUNT.decrementAndGet();}return raced;}
        if (!intercepted) ATTACHES.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).put(key, attach);
        add(level, new Write(key, null, -1, attach,intercepted,durable));
        return made;
        }catch(RuntimeException|Error error){if(reserved)COUNT.decrementAndGet();throw error;}
    }

    /** {@link Write#meta} of a write that places nothing: the redstone block there is told to look at its power. */
    static final int REDSTONE_UPDATE = -2;

    /**
     * 1.7.10's pistons, redstone torches, wire, repeaters and lamps worked out their state as generation placed them ({@code onBlockAdded});
     * a generation region runs nothing, so a structure's piston door stood open until something changed beside it (Advanced Lightsabers'
     * Sith tomb). They get a neighbour update once their chunk is loaded.
     */
    public static void updateRedstoneWhenLoaded(ServerLevel level, BlockPos pos, BlockState state) {
        var block = state.getBlock();
        if (block instanceof net.minecraft.world.level.block.piston.PistonBaseBlock || block instanceof net.minecraft.world.level.block.RedstoneTorchBlock
                || block instanceof net.minecraft.world.level.block.RedStoneWireBlock || block instanceof net.minecraft.world.level.block.DiodeBlock
                || block instanceof net.minecraft.world.level.block.RedstoneLampBlock) {
            add(level, new Write(pos.immutable(), null, REDSTONE_UPDATE));
        }
    }

    public static void meta(ServerLevel level, BlockPos pos, int meta) {
        if (level.isOutsideBuildHeight(pos) || overIntercepted(level, pos, null, meta)) return;
        // a generator that reads the block back sees the new metadata: a waiting block takes it on
        BlockState waiting = pendingState(level, pos);
        if (waiting != null) block(level, pos, BlockBridge.withMeta(waiting, meta));
        else plain(level, pos, -1 - meta);
    }

    /**
     * The writes of one generator run on this thread, not yet queued. A generator fills what it placed after placing it (Roguelike Dungeons
     * puts the loot into all its chests when the whole dungeon stands); queued at once, the server thread or the worker decorating that
     * chunk placed the block and copied the still empty stand-in tile entity while the generator was running (#124).
     */
    private static final class Run {
        /** One per nested {@link #beginRun}: what an undone call wrote is its own layer and goes without touching the rest. */
        final java.util.ArrayList<Layer> layers = new java.util.ArrayList<>();
        /** Entities the run added to a generation region: the region's proto chunk saved them at once, before the generator was done with them. */
        final java.util.List<Object[]> entities = new java.util.ArrayList<>();
        /** The generator that wrote first, the packed blocks held (over all layers) and those that found no room. */
        String name;
        int blocks;
        int dropped;

        Layer top() {
            return layers.get(layers.size() - 1);
        }
    }

    private static final class Layer {
        final Map<ServerLevel, Map<Long, Waiting>> chunks = new java.util.LinkedHashMap<>();
        final java.util.ArrayList<Cleared> cleared = new java.util.ArrayList<>(0);

        Waiting get(ServerLevel level, long key) {
            Map<Long, Waiting> byChunk = chunks.get(level);
            return byChunk == null ? null : byChunk.get(key);
        }

        Waiting at(ServerLevel level, long key) {
            return chunks.computeIfAbsent(level, l -> new java.util.LinkedHashMap<>()).computeIfAbsent(key, k -> new Waiting());
        }
    }

    private static final ThreadLocal<Run> RUN = new ThreadLocal<>();

    /** Starts (or nests into) a generator run; the result is the mark {@link #discardSince} takes. */
    public static int beginRun() {
        Run run = RUN.get();
        if (run == null) RUN.set(run = new Run());
        run.layers.add(new Layer());
        return run.layers.size() - 1;
    }

    /** Ends a run started by {@link #beginRun}; when it is the outermost one its writes are queued. */
    public static void endRun() {
        Run run = RUN.get();
        if (run == null) return;
        Layer done = run.layers.remove(run.layers.size() - 1);
        if (!run.layers.isEmpty()) {
            Layer outer = run.top();
            outer.cleared.addAll(done.cleared);
            done.chunks.forEach((level, byChunk) -> byChunk.forEach((key, w) -> {
                Waiting into = outer.get(level, key);
                if (into == null) {
                    outer.chunks.computeIfAbsent(level, l -> new java.util.LinkedHashMap<>()).put(key, w);
                    return;
                }
                run.blocks -= w.blocks.size() + into.blocks.size();
                mergeAll(into, w, key, false);
                run.blocks += into.blocks.size();
            }));
            return;
        }
        RUN.remove();
        done.chunks.forEach((level, byChunk) -> byChunk.forEach((key, w) -> {
            if (w.isEmpty()) return;
            if (w.blocks.size() > 0 && loggedSources.add(run.name == null ? "?" : run.name)) logFirst(level, run.name, new ChunkPos(key).getWorldPosition());
            queue(level, key, into -> {
                run.dropped += mergeAll(into, w, key, true);
                return true;
            });
        }));
        dropped(run.name, run.dropped);
        resaveEntities(run);
    }

    /** Adds a chunk's writes to those of another holder of the same chunk; the number that found no room. */
    private static int mergeAll(Waiting into, Waiting from, long key, boolean counted) {
        int[] lost = {0};
        from.blocks.forEach((x, y, z, value, source) -> {
            if (!merge(into, x, y, z, value, source, counted, false)) lost[0]++;
        });
        into.others.addAll(from.others);
        return lost[0];
    }

    /**
     * Remembers an entity a generator added through its region (1.7.10: {@code spawnEntityInWorld} during populate); a proto chunk saves an
     * entity the moment it is added, so what the generator sets afterwards (The Queen's guard mode) would be lost. Outside a run it does nothing.
     */
    public static void entityAdded(net.minecraft.world.level.WorldGenLevel region, net.minecraft.world.entity.Entity entity) {
        Run run = RUN.get();
        if (run != null && run.entities.size() < 4096) run.entities.add(new Object[] {region, entity});
    }

    /** Saves the entities of the finished run again into their proto chunks (replacing the tag saved at the spawn). Never throws. */
    private static void resaveEntities(Run run) {
        for (Object[] r : run.entities) {
            try {
                var region = (net.minecraft.world.level.WorldGenLevel) r[0];
                var e = (net.minecraft.world.entity.Entity) r[1];
                if (e.isRemoved() || e.isPassenger()) continue;
                var chunk = region.getChunk(e.blockPosition());
                if (!(chunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto)) continue;
                var list = proto.getEntities();
                java.util.UUID id = e.getUUID();
                for (int i = 0; i < list.size(); i++) {
                    var tag = list.get(i);
                    if (tag.hasUUID("UUID") && tag.getUUID("UUID").equals(id)) {
                        var fresh = new net.minecraft.nbt.CompoundTag();
                        e.save(fresh);
                        list.set(i, fresh);
                        break;
                    }
                }
            } catch (RuntimeException ex) {
                // the chunk is gone or the entity cannot be saved: keep what the spawn saved
            }
        }
    }

    /** Drops the writes the current run made since the mark (a generator call that is undone). */
    public static void discardSince(int mark) {
        Run run = RUN.get();
        if (run == null) return;
        for (int i = Math.max(mark, 0); i < run.layers.size(); i++) {
            Layer layer = run.layers.get(i);
            layer.chunks.forEach((level, byChunk) -> byChunk.values().forEach(w -> {
                run.blocks -= w.blocks.size();
                for (Write other : w.others) {
                    if (other.attach == null) continue;
                    Map<BlockPos, Object> tiles = TILES.get(level);
                    if (tiles != null) tiles.remove(other.pos);
                }
            }));
            layer.chunks.clear();
        }
        for (int i = run.layers.size() - 1; i >= Math.max(mark, 0); i--) {
            var cleared = run.layers.get(i).cleared;
            for (int k = cleared.size() - 1; k >= 0; k--) cleared.get(k).restore();
            cleared.clear();
        }
    }

    private static long key(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /** Runs on a later server tick: from the thread itself execute() would run it at once, inside the chunk's own load. */
    private static void later(ServerLevel level, Runnable task) {
        var server = level.getServer();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), task));
    }

    /** The key of an unloaded chunk next to a block near a chunk border (diagonals included), else Long.MIN_VALUE. */
    private static long missingNeighbour(ServerLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        int lx = pos.getX() & 15, lz = pos.getZ() & 15;
        // onPlace and neighbour checks reach two blocks out (a hopper reads the signal of its neighbours' neighbours)
        int dx0 = lx <= 1 ? -1 : 0, dx1 = lx >= 14 ? 1 : 0, dz0 = lz <= 1 ? -1 : 0, dz1 = lz >= 14 ? 1 : 0;
        for (int dx = dx0; dx <= dx1; dx++) {
            for (int dz = dz0; dz <= dz1; dz++) {
                if ((dx | dz) != 0 && level.getChunkSource().getChunkNow(cx + dx, cz + dz) == null) return ChunkPos.asLong(cx + dx, cz + dz);
            }
        }
        return Long.MIN_VALUE;
    }

    private static void add(ServerLevel level, Write write) {
        Run run = RUN.get();
        if (run != null && write.durable == 0) {
            run.top().at(level, key(write.pos)).others.add(write);
            return;
        }
        queue(level, write, key(write.pos));
    }

    private static void queue(ServerLevel level, Write write, long key) {
        queue(level, key, w -> w.others.add(write));
    }

    /** Changes what waits for a chunk; {@code change} answers whether it could. */
    private static boolean queue(ServerLevel level, long key, java.util.function.Predicate<Waiting> change) {
        return queue(level, key, change, true);
    }

    /**
     * @param look whether to look at once if the chunk is loaded already. Not for writes that were just looked at and wait for a chunk beside theirs
     * ({@link #waitsForNeighbour}): their own chunk is loaded, so the next look put them back and asked for another one, without end. The server
     * thread runs its tasks before the levels' chunk tasks, so no chunk was finished any more, the one they waited for included.
     */
    private static boolean queue(ServerLevel level, long key, java.util.function.Predicate<Waiting> change, boolean look) {
        listen();
        boolean[] is = {false, false};
        PENDING.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).compute(key, (k, w) -> {
            is[0] = w == null;
            if (w == null) w = new Waiting();
            synchronized (w) {
                int before = w.blocks.size() + w.others.size();
                is[1] = change.test(w);
                QUEUED_TOTAL.addAndGet(w.blocks.size() + w.others.size() - before);
                if (w.isEmpty()) {
                    is[0] = false;
                    return null;
                }
                charge(w, false);
            }
            return w;
        });
        VERSION.incrementAndGet();
        // the chunk may be loaded already (generated earlier): place the blocks on the server thread, once the populator is done
        if (is[0] && look) {
            later(level, () -> {
                if (level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key)) != null) apply(level, key);
            });
        }
        return is[1];
    }

    /** A durable permit stays reserved while a write is queued, processing, or waiting for another chunk. */
    private static boolean reserveIntercepted(){
        for(;;){int count=COUNT.get();if(count>=MAX_INTERCEPTED)return false;
            if(COUNT.compareAndSet(count,count+1))return true;}
    }


    // ---- persistence: writes still waiting for their chunk survive a restart ----

    private static final AtomicInteger VERSION = new AtomicInteger();
    private static final Map<ServerLevel, Integer> SAVED = new ConcurrentHashMap<>();
    private static final java.util.Set<ServerLevel> RESTORED = ConcurrentHashMap.newKeySet();
    private static volatile boolean installed;

    /**
     * Keeps the pending writes of each level in a file of its own ({@code data/legacyconnector_deferred.nbt} in the dimension's folder):
     * saved with the level, restored when it loads. Without it a tree or a building that reached into a chunk nobody had generated yet was
     * cut off for good once the server restarted before that chunk came. 1.7.10 mod blocks may also need a tile to identify
     * what was placed (GregTech ore species, for example). Beta interception writes keep their own store.
     */
    public static synchronized void install() {
        if (installed) return;
        installed = true;
        var bus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.addListener((net.minecraftforge.event.level.LevelEvent.Load e) -> {
            if (e.getLevel() instanceof ServerLevel level) restore(level);
        });
        bus.addListener((net.minecraftforge.event.level.LevelEvent.Save e) -> {
            if (e.getLevel() instanceof ServerLevel level) save(level);
        });
    }

    private static java.nio.file.Path file(ServerLevel level) {
        var root = level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        return net.minecraft.world.level.dimension.DimensionType.getStorageFolder(level.dimension(), root).resolve("data").resolve("legacyconnector_deferred.nbt");
    }

    private static void save(ServerLevel level) {
        try {
            Map<Long, Waiting> byChunk = PENDING.get(level);
            Integer last = SAVED.get(level);
            int version = VERSION.get();
            if (last != null && last == version) return;
            var f = file(level);
            var palette = new java.util.LinkedHashMap<BlockState, Integer>();
            var data = new java.util.ArrayList<int[]>();
            if (byChunk != null) {
                byChunk.forEach((key, waiting) -> {
                    int baseX = ChunkPos.getX(key) << 4, baseZ = ChunkPos.getZ(key) << 4;
                    synchronized (waiting) {
                        waiting.blocks.forEach((x, y, z, value, source) -> {
                            int saved = value < 0 ? value : palette.computeIfAbsent(stateOf(value), k -> palette.size());
                            data.add(new int[] {baseX + x, y, baseZ + z, saved});
                        });
                        for (Write w : waiting.others) {
                            if (w.attach != null || w.durable != 0 || w.intercepted || w.meta == REDSTONE_UPDATE || (w.state == null && w.meta < 0)) continue;
                            int saved = w.state != null ? palette.computeIfAbsent(w.state, k -> palette.size()) : -1 - w.meta;
                            data.add(new int[] {w.pos.getX(), w.pos.getY(), w.pos.getZ(), saved});
                        }
                    }
                });
            }
            var tiles = tileContents(level);
            var redstone = redstoneUpdates(level);
            if (data.isEmpty() && tiles.isEmpty() && redstone.length == 0) {
                if (RESTORED.contains(level) || java.nio.file.Files.exists(f)) java.nio.file.Files.deleteIfExists(f);
                SAVED.put(level, version);
                return;
            }
            var tag = new net.minecraft.nbt.CompoundTag();
            var list = new net.minecraft.nbt.ListTag();
            for (BlockState st : palette.keySet()) list.add(net.minecraft.nbt.NbtUtils.writeBlockState(st));
            tag.put("palette", list);
            if (!tiles.isEmpty()) tag.put("tiles", tiles);
            int[] flat = new int[data.size() * 4];
            for (int i = 0; i < data.size(); i++) System.arraycopy(data.get(i), 0, flat, i * 4, 4);
            tag.putIntArray("writes", flat);
            java.nio.file.Files.createDirectories(f.getParent());
            net.minecraft.nbt.NbtIo.writeCompressed(tag, f.toFile());
            SAVED.put(level, version);
        } catch (java.io.IOException | RuntimeException e) {
            LOG.warn("Could not save the pending generation writes of {}", level.dimension().location(), e);
        }
    }

    private static void restore(ServerLevel level) {
        try {
            var f = file(level);
            if (!java.nio.file.Files.exists(f)) return;
            var tag = net.minecraft.nbt.NbtIo.readCompressed(f.toFile());
            var lookup = level.holderLookup(net.minecraft.core.registries.Registries.BLOCK);
            var list = tag.getList("palette", 10);
            BlockState[] palette = new BlockState[list.size()];
            for (int i = 0; i < palette.length; i++) palette[i] = net.minecraft.nbt.NbtUtils.readBlockState(lookup, list.getCompound(i));
            int[] flat = tag.getIntArray("writes");
            RESTORED.add(level);
            int source = source("restored");
            int n = 0;
            for (int i = 0; i + 3 < flat.length; i += 4) {
                var pos = new BlockPos(flat[i], flat[i + 1], flat[i + 2]);
                int v = flat[i + 3];
                if (v >= palette.length || v >= 0 && palette[v] == null) continue;
                int value = v >= 0 ? net.minecraft.world.level.block.Block.getId(palette[v]) : v;
                queue(level, key(pos), waiting -> merge(waiting, pos.getX(), pos.getY(), pos.getZ(), value, source, true, true));
                n++;
            }
            for (var entry : tag.getList("tiles", 10)) {
                var saved = (net.minecraft.nbt.CompoundTag) entry;
                var pos = new BlockPos(saved.getInt("x"), saved.getInt("y"), saved.getInt("z"));
                if (pendingState(level, pos) == null) continue;
                tile(level, pos, state -> {
                    var te = TileEntityBridge.createAndLoad(new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound(saved));
                    if (te != null) te.worldObj = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level);
                    return te;
                }, be -> {
                    if (be instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockEntity host
                            && standIn(level, pos) instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity te)
                        host.replaceLegacy(te);
                });
            }
            SAVED.put(level, VERSION.get());
            LOG.info("Restored {} pending legacy generation writes of {}", n, level.dimension().location());
        } catch (java.io.IOException | RuntimeException e) {
            LOG.warn("Could not restore the pending generation writes of {}", level.dimension().location(), e);
        }
    }

    /** What the waiting block entities hold, for the save: position and tag. One that cannot be written is left out. */
    static net.minecraft.nbt.ListTag tileContents(ServerLevel level) {
        var out = new net.minecraft.nbt.ListTag();
        Map<BlockPos, Consumer<BlockEntity>> attaches = ATTACHES.get(level);
        Map<Long, Waiting> byChunk = PENDING.get(level);
        if (attaches == null || byChunk == null) return out;
        attaches.forEach((pos, attach) -> {
            Waiting w = attach instanceof Fill ? byChunk.get(key(pos)) : null;
            // a generator run that has not ended holds its writes itself: its blocks are not saved either
            BlockState state = stateIn(w, pos);
            if (state == null) return;
            var contents = dev.modding.legacyconnector.core.NbtSaveGuard.attempt(() -> ((Fill) attach).contents.apply(state), attach,
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()), pos.toShortString());
            if (contents == null || contents.isEmpty()) return;
            var entry = new net.minecraft.nbt.CompoundTag();
            entry.putLong("pos", pos.asLong());
            entry.put("contents", contents.copy());
            out.add(entry);
        });
        return out;
    }

    /** Puts saved contents back in the queue behind their blocks; returns how many. */
    static int restoreTiles(ServerLevel level, net.minecraft.nbt.ListTag tiles, net.minecraft.core.HolderLookup.Provider registries) {
        for (int i = 0; i < tiles.size(); i++) {
            var pos = BlockPos.of(tiles.getCompound(i).getLong("pos"));
            var contents = tiles.getCompound(i).getCompound("contents");
            var fill = new Fill(be -> be.load(contents), state -> contents);
            ATTACHES.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).put(pos, fill);
            add(level, new Write(pos, null, -1, fill, false, 0));
        }
        return tiles.size();
    }

    private static long[] redstoneUpdates(ServerLevel level) {
        var out = new it.unimi.dsi.fastutil.longs.LongArrayList();
        Map<Long, Waiting> byChunk = PENDING.get(level);
        if (byChunk != null) byChunk.forEach((key, w) -> {
            synchronized (w) {
                for (Write o : w.others) if (o.meta == REDSTONE_UPDATE && o.durable == 0) out.add(o.pos.asLong());
            }
        });
        return out.toLongArray();
    }

    private static synchronized void listen() {
        if (listening) return;
        listening = true;
        // writes for chunks that are still to be generated are placed during their own generation
        dev.modding.legacyconnector.core.worldgen.LegacyWorldGenFeature.addDecorator(
                (region, chunkX, chunkZ, seed) -> applyDuringGeneration(region, chunkX, chunkZ));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.ChunkEvent.Load e) -> {
            if (!(e.getLevel() instanceof ServerLevel level) || !(e.getChunk() instanceof LevelChunk chunk)) return;
            long key = chunk.getPos().toLong();
            Map<Long, Waiting> byChunk = PENDING.get(level);
            if (byChunk != null && byChunk.containsKey(key)) later(level, () -> apply(level, key));
            Map<Long, java.util.Set<Long>> neighbours = NEIGHBOURS.get(level);
            if (neighbours != null && neighbours.containsKey(key)) {
                later(level, () -> {
                    java.util.Set<Long> waiting = neighbours.remove(key);
                    if (waiting == null) return;
                    // one that is not loaded now has its own load to come
                    for (long k : waiting) if (level.getChunkSource().getChunkNow(ChunkPos.getX(k), ChunkPos.getZ(k)) != null) apply(level, k);
                });
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel level) {
                STATES.remove(level);
                TILES.remove(level);
                ATTACHES.remove(level);
                NEIGHBOURS.remove(level);
                Map<Long, Waiting> dropped = PENDING.remove(level);
                if (dropped != null) dropped.values().forEach(DeferredGenWrites::release);
            }
        });
    }

    /**
     * Send to clients, but no shape updates: those read the neighbouring blocks, and a write on a chunk border waits forever on
     * the neighbouring chunk when it is still being generated (the server thread hung entering a Thaumcraft dimension).
     */
    private static final int WRITE_FLAGS = 2 | 16 | 32;

    /**
     * Places the writes waiting for a chunk that is being generated, straight into it through the generation region (called from
     * the legacy decoration feature of that chunk). Most writes target chunks that do not exist yet; placed here they are plain
     * world-generation writes: no neighbour or shape updates, no block-change hooks (Sable's per-block hook made the main-thread
     * path below 3% of the server tick in ATM10), nothing sent to clients. Writes to chunks that are already loaded keep using it.
     */
    public static void applyDuringGeneration(net.minecraft.world.level.WorldGenLevel region, int chunkX, int chunkZ) {
        ServerLevel level = region.getLevel();
        long key = ChunkPos.asLong(chunkX, chunkZ);
        Waiting waiting = take(level, key);
        if (waiting == null) return;
        APPLIED_GEN.addAndGet(waiting.blocks.size() + waiting.others.size());
        VERSION.incrementAndGet();
        waiting.blocks.forEach((x, y, z, value, source) -> {
            BlockPos pos = new BlockPos((chunkX << 4) + x, y, (chunkZ << 4) + z);
            try {
                if (value >= 0) {
                    placeInRegion(region, pos, legacyconnector.v1_7_10.net.minecraft.world.World.mcc$deepslateOre(region, stateOf(value), pos, true), (value & FROM_WALLS) != 0);
                } else {
                    BlockState current = region.getBlockState(pos);
                    BlockState next = BlockBridge.withMeta(current, -1 - value);
                    if (next != current && region.setBlock(pos, next, 2)) refreshShapes(region, pos);
                }
            } catch (RuntimeException e) {
                LOG.debug("Deferred legacy generation write at {} failed", pos, e);
            }
        });
        for (Write w : waiting.others) {
            if (w.meta == REDSTONE_UPDATE) {
                // the chunk is not full yet: waits for its load
                queue(level, w, key);
                continue;
            }
            if(w.durable!=0){applyIntercepted(level,region,w,key);continue;}
            try {
                if (w.attach != null) {
                    if (replaced(level, w)) continue;
                    BlockEntity be = region.getBlockEntity(w.pos);
                    if (be != null) w.attach.accept(be);
                    Map<BlockPos, Object> tiles = TILES.get(level);
                    if (tiles != null) tiles.remove(w.pos);
                    continue;
                }
                BlockState next = w.state != null ? legacyconnector.v1_7_10.net.minecraft.world.World.mcc$deepslateOre(region, w.state, w.pos, true)
                        : BlockBridge.withMeta(region.getBlockState(w.pos), w.meta);
                forget(level, w);
                if (w.state != null) placeInRegion(region, w.pos, next, w.meta == META_FROM_WALLS);
                else if (region.setBlock(w.pos, next, 2)) refreshShapes(region, w.pos);
            } catch (RuntimeException e) {
                LOG.debug("Deferred legacy generation write at {} failed", w.pos, e);
            }
        }
    }

    private static void placeInRegion(net.minecraft.world.level.WorldGenLevel region, BlockPos pos, BlockState state, boolean fromWalls) {
        BlockState placed = settle(region, pos, state, fromWalls);
        if (!region.setBlock(pos, placed, 2)) return;
        refreshShapes(region, pos);
        if (region instanceof net.minecraft.server.level.WorldGenRegion r) dev.modding.legacyconnector.core.worldgen.LegacyRailShapes.connect(r, pos, placed);
        if (fromWalls) legacyconnector.v1_7_10.net.minecraft.world.World.mcc$deferredFrontAdded(region, pos, placed);
    }

    /** Torches, fronts and double chests take their direction from the blocks around them, which can be read only now. */
    private static BlockState settle(net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockState state, boolean fromWalls) {
        state = dev.modding.legacyconnector.core.LegacyTorchSupport.settle(level, pos, state, fromWalls);
        state = dev.modding.legacyconnector.core.LegacyFrontFacing.settle(level, pos, state, fromWalls);
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock)) return state;
        var joined = dev.modding.legacyconnector.core.LegacyChestJoin.join(pos, state, at -> level.hasChunkAt(at) ? level.getBlockState(at) : null,
                at -> dev.modding.legacyconnector.core.LegacyFrontFacing.solidAt(level, at));
        if (joined == null) return state;
        level.setBlock(joined.partnerPos(), joined.partner(), WRITE_FLAGS);
        return joined.self();
    }

    /** Whether the block this attach write was made for has been replaced by another one since; else it is used up now. */
    private static boolean replaced(ServerLevel level, Write w) {
        Map<BlockPos, Consumer<BlockEntity>> attaches = ATTACHES.get(level);
        return attaches == null || !attaches.remove(w.pos, w.attach);
    }

    /** A block that has to wait for a chunk beside its own goes back to what waits for its chunk, until that one loads. */
    static void putBack(ServerLevel level, long key, int x, int y, int z, int value, int source) {
        queue(level, key, w -> merge(w, x, y, z, value, source, true, true), false);
    }

    private static void apply(ServerLevel level, long key) {
        Waiting waiting = take(level, key);
        if (waiting == null) return;
        APPLIED_LOADED.addAndGet(waiting.blocks.size() + waiting.others.size());
        VERSION.incrementAndGet();
        int baseX = ChunkPos.getX(key) << 4, baseZ = ChunkPos.getZ(key) << 4;
        waiting.blocks.forEach((x, y, z, value, source) -> {
            BlockPos pos = new BlockPos(baseX + x, y, baseZ + z);
            try {
                // a block on a chunk border whose neighbouring chunk is not loaded (onPlace of hoppers, rails, redstone reads the
                // neighbours, and waits on the main thread for that chunk): wait for the neighbour's load instead
                if (waitsForNeighbour(level, pos, key)) {
                    putBack(level, key, x, y, z, value, source);
                    return;
                }
                BlockState current = value < 0 ? level.getBlockState(pos) : null;
                BlockState next = value >= 0 ? settle(level, pos, legacyconnector.v1_7_10.net.minecraft.world.World.mcc$deepslateOre(level, stateOf(value), pos, true), (value & FROM_WALLS) != 0)
                        : BlockBridge.withMeta(current, -1 - value);
                if (next == current) return;
                if (level.setBlock(pos, next, WRITE_FLAGS) || value >= 0) refreshShapes(level, pos);
            } catch (RuntimeException e) {
                LOG.debug("Deferred legacy generation write at {} failed", pos, e);
            }
        });
        for (Write w : waiting.others) {
            try {
                if (waitsForNeighbour(level, w.pos, key)) {
                    queue(level, key, there -> there.others.add(w), false);
                    continue;
                }
                if(w.durable!=0){applyIntercepted(level,level,w,key);continue;}
                if (w.meta == REDSTONE_UPDATE) {
                    BlockState there = level.getBlockState(w.pos);
                    there.neighborChanged(level, w.pos, there.getBlock(), w.pos, false);
                    continue;
                }
                if (w.attach != null) {
                    if (replaced(level, w)) continue;
                    BlockEntity be = level.getBlockEntity(w.pos);
                    if (be != null) w.attach.accept(be);
                    Map<BlockPos, Object> tiles = TILES.get(level);
                    if (tiles != null) tiles.remove(w.pos);
                    continue;
                }
                BlockState next = w.state != null ? settle(level, w.pos, legacyconnector.v1_7_10.net.minecraft.world.World.mcc$deepslateOre(level, w.state, w.pos, true), w.meta == META_FROM_WALLS)
                        : BlockBridge.withMeta(level.getBlockState(w.pos), w.meta);
                forget(level, w);
                level.setBlock(w.pos, next, WRITE_FLAGS);
                refreshShapes(level, w.pos);
            } catch (RuntimeException e) {
                if(w.durable!=0)retain(level,w,key);
                LOG.debug("Deferred legacy generation write at {} failed", w.pos, e);
            }
        }
    }

    /** Whether a write must wait for a chunk beside its own, whose load then looks at this chunk again. */
    private static boolean waitsForNeighbour(ServerLevel level, BlockPos pos, long key) {
        long missing = missingNeighbour(level, pos);
        if (missing == Long.MIN_VALUE) return false;
        NEIGHBOURS.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).computeIfAbsent(missing, k -> ConcurrentHashMap.newKeySet()).add(key);
        return true;
    }

    /**
     * Shape-dependent state (fence, pane and wall connections, the snowy flag of grass under a removed snow layer, stair shapes) follows the
     * neighbours in the native game; a legacy write without shape updates (generation, a deferred write, a builder's edit mode) left it stale. The
     * block at the position and its six neighbours take the state their neighbours give them now. Only a block's own properties change: a shape
     * update that would replace the block (an unsupported torch, a door without its partner) is not applied.
     */
    public static void refreshShapes(net.minecraft.world.level.LevelAccessor access,BlockPos pos){
        refresh(access,pos);
        for(var side:net.minecraft.core.Direction.values())refresh(access,pos.relative(side));
    }
    private static void refresh(net.minecraft.world.level.LevelAccessor access,BlockPos at){
        if(!access.hasChunkAt(at))return;
        BlockState current=access.getBlockState(at);
        // two-block halves (doors, tall plants) are written half by half and repaired by the builder itself
        if(current.getProperties().isEmpty()||current.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF))return;
        BlockState updated=current;
        for(var side:net.minecraft.core.Direction.values()){
            var neighbour=at.relative(side);
            if(!access.hasChunkAt(neighbour))continue;
            var next=updated.updateShape(side,access.getBlockState(neighbour),access,at,neighbour);
            if(next.getBlock()!=current.getBlock())return;
            updated=next;
        }
        if(updated!=current)access.setBlock(at,updated,net.minecraft.world.level.block.Block.UPDATE_CLIENTS|net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
    }

    private static void retain(ServerLevel level,Write write,long key){
        PENDING.computeIfAbsent(level,l->new ConcurrentHashMap<>()).compute(key,(k,w)->{
            if(w==null)w=new Waiting();
            synchronized(w){w.others.add(write);charge(w,false);}
            return w;
        });
    }
    /** Beta's waiting torches and fronts against the terrain they are placed into: only what had no direction of its own is turned. */
    static BlockState settleIntercepted(net.minecraft.world.level.LevelReader level,BlockPos pos,BlockState state,boolean fromWalls){
        state=dev.modding.legacyconnector.core.LegacyTorchSupport.settle(level,pos,state);
        return fromWalls?dev.modding.legacyconnector.core.LegacyFrontFacing.settle(level,pos,state,true):state;
    }
    private static void applyIntercepted(ServerLevel level,net.minecraft.world.level.LevelAccessor access,Write write,long key){
        // vb1_7_3 not supported in this port
    }
}
