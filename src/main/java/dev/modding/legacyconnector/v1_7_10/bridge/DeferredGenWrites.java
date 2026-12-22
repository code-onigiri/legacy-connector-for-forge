package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Blocks a legacy populator places beyond the chunks its generation region covers. 1.7.10 generated or loaded any chunk a
 * populator wrote to; a modern region only holds the chunk being decorated and its neighbours, and the writes were dropped.
 * Witchery's Torment dimension builds its six 63-block mazes while populating chunk (0, 0), so the far half of every level was
 * missing and the Lord of Torment, spawned at z 36, fell into the void. The writes are kept per chunk and placed once that chunk
 * is loaded as a full chunk (at once, if it already is).
 */
public final class DeferredGenWrites {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/WorldGen");
    /** Writes kept at most, over all levels (a runaway generator must not exhaust the heap). */
    private static final int MAX = 1_000_000;

    /** A block to place, or (state null) a metadata change of the block found there. */
    private record Write(BlockPos pos, BlockState state, int meta, Consumer<BlockEntity> attach, boolean intercepted, long durable, String source) {
        Write(BlockPos pos,BlockState state,int meta,Consumer<BlockEntity> attach,boolean intercepted,long durable){this(pos,state,meta,attach,intercepted,durable,dev.modding.legacyconnector.core.worldgen.InPlaceStructureGuard.currentSource());}
        Write(BlockPos pos,BlockState state,int meta,Consumer<BlockEntity> attach,boolean intercepted){this(pos,state,meta,attach,intercepted,0);}
        Write(BlockPos pos, BlockState state, int meta, Consumer<BlockEntity> attach) {
            this(pos,state,meta,attach,false);
        }
        Write(BlockPos pos, BlockState state, int meta) {
            this(pos, state, meta, null);
        }
    }

    /** The block a deferred write will place, per position (what a populator that reads the block back sees). */
    private static final Map<ServerLevel, Map<BlockPos, BlockState>> STATES = new ConcurrentHashMap<>();
    /** Stand-ins for the tile entities of deferred blocks, per position. */
    private static final Map<ServerLevel, Map<BlockPos, Object>> TILES = new ConcurrentHashMap<>();

    /** The attach write that still counts, per position: one queued for a block that was replaced since is skipped. */
    private static final Map<ServerLevel, Map<BlockPos, Consumer<BlockEntity>>> ATTACHES = new ConcurrentHashMap<>();

    private static final Map<ServerLevel, Map<Long, Queue<Write>>> PENDING = new ConcurrentHashMap<>();
    private static final AtomicInteger COUNT = new AtomicInteger();
    private static volatile boolean listening;
    private static volatile boolean warnedFull;
    /** Pending non-durable writes by the generator that made them, and the most one generator may hold (a quarter of {@link #MAX}). */
    private static final Map<String, AtomicInteger> BY_SOURCE = new ConcurrentHashMap<>();
    private static final int PER_SOURCE = MAX / 4;
    private static final java.util.Set<String> warnedSources = ConcurrentHashMap.newKeySet();
    /** Sources whose first deferred write was logged (once each). */
    private static final java.util.Set<String> loggedSources = ConcurrentHashMap.newKeySet();

    /** Takes the non-durable writes of a queue out of the pending counts (the global one and the one of each source). */
    private static void release(Queue<Write> writes) {
        for (Write w : writes) {
            if (w.durable != 0) continue;
            COUNT.decrementAndGet();
            if (w.source != null) {
                AtomicInteger own = BY_SOURCE.get(w.source);
                if (own != null) own.decrementAndGet();
            }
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
                + " waiting=" + COUNT.get() + " inChunks=" + waitingChunks;
    }

    /** Chunks of a level that still have writes waiting (diagnostics): packed chunk positions. */
    public static long[] pendingChunks(ServerLevel level) {
        Map<Long, Queue<Write>> m = PENDING.get(level);
        if (m == null) return new long[0];
        return m.keySet().stream().mapToLong(Long::longValue).toArray();
    }

    public static void block(ServerLevel level, BlockPos pos, BlockState state) {
        BlockPos key = pos.immutable();
        // writing the block that is already waiting there changes nothing and must not use up the queue's room: cave carvers line their
        // walls again at every step (Advanced Lightsabers' crystal caves filled the whole queue, and other structures lost their blocks)
        BlockState old = STATES.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).put(key, state);
        if (old == state) return;
        // another block ends the tile entity: a generator that builds over its own work (Advanced Lightsabers' Sith tomb clears and places
        // its chests twice) gets a new stand-in, copied after the new block; reusing the old one left the second chest empty, and
        // The Betweenlands' dungeon, which puts urns, rune doors and alcoves on one spot in turn, got the earlier block's tile entity
        if (old != null && !sameBlock(old, state)) {
            Map<BlockPos, Object> tiles = TILES.get(level);
            if (tiles != null && tiles.remove(key) != null) {
                Map<BlockPos, Consumer<BlockEntity>> attaches = ATTACHES.get(level);
                if (attaches != null) attaches.remove(key);
            }
        }
        add(level, new Write(key, state, -1));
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

    /** The block still waiting to be placed at the position, or null. */
    public static BlockState pendingState(ServerLevel level, BlockPos pos) {
        Map<BlockPos, BlockState> m = STATES.get(level);
        return m == null ? null : m.get(pos);
    }

    /**
     * The stand-in tile entity of the deferred block at the position: made by {@code factory} (given the pending state) on first
     * request, and handed to {@code attach} when the block is placed, so what the populator stored in it (chest loot) is not lost.
     * Null when no block is waiting there or the factory made none.
     */
    public static Object tile(ServerLevel level, BlockPos pos, Function<BlockState, Object> factory, Consumer<BlockEntity> attach) {
        return tile(level,pos,factory,attach,false);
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
    private static final int REDSTONE_UPDATE = -2;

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
        // a generator that reads the block back sees the new metadata
        Map<BlockPos, BlockState> states = STATES.get(level);
        if (states != null) states.computeIfPresent(pos.immutable(), (p, state) -> BlockBridge.withMeta(state, meta));
        add(level, new Write(pos.immutable(), null, meta));
    }

    private static void forget(ServerLevel level, BlockPos pos) {
        Map<BlockPos, BlockState> states = STATES.get(level);
        if (states != null) states.remove(pos);
    }

    /**
     * The writes of one generator run on this thread, not yet queued. A generator fills what it placed after placing it (Roguelike Dungeons
     * puts the loot into all its chests when the whole dungeon stands); queued at once, the server thread or the worker decorating that
     * chunk placed the block and copied the still empty stand-in tile entity while the generator was running (#124).
     */
    private static final class Run {
        int depth;
        final java.util.List<Held> writes = new java.util.ArrayList<>();
        /** Entities the run added to a generation region: the region's proto chunk saved them at once, before the generator was done with them. */
        final java.util.List<Object[]> entities = new java.util.ArrayList<>();
    }

    private record Held(ServerLevel level, Write write) {}

    private static final ThreadLocal<Run> RUN = new ThreadLocal<>();

    /** Starts (or nests into) a generator run; the result is the mark {@link #discardSince} takes. */
    public static int beginRun() {
        Run run = RUN.get();
        if (run == null) RUN.set(run = new Run());
        run.depth++;
        return run.writes.size();
    }

    /** Ends a run started by {@link #beginRun}; when it is the outermost one its writes are queued. */
    public static void endRun() {
        Run run = RUN.get();
        if (run == null || --run.depth > 0) return;
        RUN.remove();
        flush(run);
        resaveEntities(run);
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
        if (run == null || mark >= run.writes.size()) return;
        var tail = run.writes.subList(Math.max(mark, 0), run.writes.size());
        for (Held held : tail) {
            if (held.write.state != null) {
                Map<BlockPos, BlockState> states = STATES.get(held.level);
                if (states != null) states.remove(held.write.pos, held.write.state);
            } else if (held.write.attach != null) {
                Map<BlockPos, Object> tiles = TILES.get(held.level);
                if (tiles != null) tiles.remove(held.write.pos);
            }
        }
        tail.clear();
    }

    private static void flush(Run run) {
        for (Held held : run.writes) queue(held.level, held.write, key(held.write.pos));
        run.writes.clear();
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
            run.writes.add(new Held(level, write));
            // a runaway generator is held no longer than the queue would let it grow (the limits apply when queued)
            if (run.writes.size() >= PER_SOURCE) flush(run);
            return;
        }
        queue(level, write, key(write.pos));
    }

    /** Queues a write under the chunk whose load (or generation) releases it. */
    private static void queue(ServerLevel level, Write write, long key) {
        if (write.durable==0) {
            AtomicInteger own = write.source == null ? null : BY_SOURCE.computeIfAbsent(write.source, k -> new AtomicInteger());
            boolean full = COUNT.get() >= MAX;
            if (full || (own != null && own.get() >= PER_SOURCE)) {
                // one runaway generator (a mod that builds a huge island from a populator) must not use up the room of every other one
                if (warnedSources.add(write.source == null ? "?" : write.source) || full && !warnedFull) {
                    warnedFull |= full;
                    LOG.warn("Too many blocks placed by {} outside their chunks ({} of its own, {} of {} in all pending); further ones from it are dropped",
                            write.source, own == null ? 0 : own.get(), COUNT.get(), MAX);
                }
                // block() recorded the state before queueing: a dropped write must not leave it behind (nothing would ever remove it,
                // and EndOverhaulManager's hundreds of thousands of dropped island blocks kept growing the map for the server's life)
                if (write.state != null) {
                    Map<BlockPos, BlockState> states = STATES.get(level);
                    if (states != null) states.remove(write.pos, write.state);
                }
                if (write.attach != null && !replaced(level, write)) {
                    Map<BlockPos, Object> tiles = TILES.get(level);
                    if (tiles != null) tiles.remove(write.pos);
                }
                return;
            }
        }
        if (write.durable == 0 && loggedSources.add(write.source == null ? "?" : write.source)) {
            LOG.info("Legacy generator {} writes past its generation region (first at {} in {}); those blocks are placed when their chunk loads",
                    write.source == null ? "(unknown)" : write.source, write.pos, level.dimension().location());
        }
        listen();
        QUEUED_TOTAL.incrementAndGet();
        VERSION.incrementAndGet();
        boolean[] created = {false};
        PENDING.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).compute(key, (k,queue) -> {
            if(queue==null){created[0]=true;queue=new ConcurrentLinkedQueue<>();}
            queue.add(write);return queue;
        });
        if(write.durable==0){COUNT.incrementAndGet();if(write.source!=null)BY_SOURCE.computeIfAbsent(write.source,k->new AtomicInteger()).incrementAndGet();}
        // the chunk may be loaded already (generated earlier): place the blocks on the server thread, once the populator is done
        if (created[0]) {
            later(level, () -> {
                if (level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key)) != null) apply(level, key);
            });
        }
    }

    /** A durable permit stays reserved while a write is queued, processing, or waiting for another chunk. */
    private static boolean reserveIntercepted(){
        for(;;){int count=COUNT.get();if(count>=MAX){
            if(!warnedFull){warnedFull=true;LOG.warn("Too many deferred legacy generation writes; further Beta writes were not admitted");}
            return false;
        }if(COUNT.compareAndSet(count,count+1))return true;}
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
            Map<Long, Queue<Write>> byChunk = PENDING.get(level);
            Integer last = SAVED.get(level);
            int version = VERSION.get();
            if (last != null && last == version) return;
            var f = file(level);
            var palette = new java.util.LinkedHashMap<BlockState, Integer>();
            var data = new java.util.ArrayList<int[]>();
            var tiles = new net.minecraft.nbt.ListTag();
            if (byChunk != null) {
                for (Queue<Write> q : byChunk.values()) {
                    for (Write w : q) {
                        if (w.attach != null || w.durable != 0 || w.intercepted || w.meta == REDSTONE_UPDATE || (w.state == null && w.meta < 0)) continue;
                        int v = w.state != null ? palette.computeIfAbsent(w.state, k -> palette.size()) : -1 - w.meta;
                        data.add(new int[] {w.pos.getX(), w.pos.getY(), w.pos.getZ(), v});
                        if (w.state != null && w.state.getBlock() instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyEntityHost
                                && pendingState(level, w.pos) == w.state
                                && standIn(level, w.pos) instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity tile) {
                            var saved = new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound();
                            try {
                                tile.writeToNBT(saved);
                                saved.setInteger("x", w.pos.getX());
                                saved.setInteger("y", w.pos.getY());
                                saved.setInteger("z", w.pos.getZ());
                                tiles.add(saved.mcc$modern());
                            } catch (RuntimeException | LinkageError e) {
                                LOG.warn("Could not save deferred tile at {}", w.pos, e);
                            }
                        }
                    }
                }
            }
            if (data.isEmpty()) {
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
            int n = 0;
            for (int i = 0; i + 3 < flat.length; i += 4) {
                var pos = new BlockPos(flat[i], flat[i + 1], flat[i + 2]);
                int v = flat[i + 3];
                Write w = v >= 0 ? (v < palette.length ? new Write(pos, palette[v], -1, null, false, 0L, "restored") : null)
                        : new Write(pos, null, -1 - v, null, false, 0L, "restored");
                if (w == null) continue;
                if (w.state != null) STATES.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).put(pos, w.state);
                else forget(level, pos);
                queue(level, w, key(pos));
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

    private static synchronized void listen() {
        if (listening) return;
        listening = true;
        // writes for chunks that are still to be generated are placed during their own generation
        dev.modding.legacyconnector.core.worldgen.LegacyWorldGenFeature.addDecorator(
                (region, chunkX, chunkZ, seed) -> applyDuringGeneration(region, chunkX, chunkZ));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.ChunkEvent.Load e) -> {
            if (!(e.getLevel() instanceof ServerLevel level) || !(e.getChunk() instanceof LevelChunk chunk)) return;
            Map<Long, Queue<Write>> byChunk = PENDING.get(level);
            if (byChunk == null) return;
            long key = chunk.getPos().toLong();
            if (byChunk.containsKey(key)) later(level, () -> apply(level, key));
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel level) {
                STATES.remove(level);
                TILES.remove(level);
                ATTACHES.remove(level);
                Map<Long, Queue<Write>> dropped = PENDING.remove(level);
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
        Map<Long, Queue<Write>> byChunk = PENDING.get(level);
        if (byChunk == null || byChunk.isEmpty()) return;
        Queue<Write> writes = byChunk.remove(net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
        if (writes == null) return;
        release(writes);
        APPLIED_GEN.addAndGet(writes.size());
        VERSION.incrementAndGet();
        for (Write w : writes) {
            if (w.meta == REDSTONE_UPDATE) {
                // the chunk is not full yet: waits for its load
                queue(level, w, net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
                continue;
            }
            if(w.durable!=0){applyIntercepted(level,region,w,net.minecraft.world.level.ChunkPos.asLong(chunkX,chunkZ));continue;}
            try {
                if (w.attach != null) {
                    if (replaced(level, w)) continue;
                    BlockEntity be = region.getBlockEntity(w.pos);
                    if (be != null) w.attach.accept(be);
                    Map<BlockPos, Object> tiles = TILES.get(level);
                    if (tiles != null) tiles.remove(w.pos);
                } else if (w.state != null) {
                    Map<BlockPos, BlockState> states = STATES.get(level);
                    if (states != null) states.remove(w.pos, w.state);
                    BlockState placed = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$deepslateOre(region, w.state, w.pos, true);
                    if (region.setBlock(w.pos, placed, 2)) refreshShapes(region, w.pos);
                } else {
                    BlockState current = region.getBlockState(w.pos);
                    BlockState next = BlockBridge.withMeta(current, w.meta);
                    if (next != current && region.setBlock(w.pos, next, 2)) refreshShapes(region, w.pos);
                    forget(level, w.pos);
                }
            } catch (RuntimeException e) {
                LOG.debug("Deferred legacy generation write at {} failed", w.pos, e);
            }
        }
    }

    /** Whether the block this attach write was made for has been replaced by another one since; else it is used up now. */
    private static boolean replaced(ServerLevel level, Write w) {
        Map<BlockPos, Consumer<BlockEntity>> attaches = ATTACHES.get(level);
        return attaches == null || !attaches.remove(w.pos, w.attach);
    }

    private static void apply(ServerLevel level, long key) {
        Map<Long, Queue<Write>> byChunk = PENDING.get(level);
        if (byChunk == null) return;
        Queue<Write> writes = byChunk.remove(key);
        if (writes == null) return;
        release(writes);
        APPLIED_LOADED.addAndGet(writes.size());
        VERSION.incrementAndGet();
        for (Write w : writes) {
            try {
                // a block on a chunk border whose neighbouring chunk is not loaded (onPlace of hoppers, rails, redstone reads the
                // neighbours, and waits on the main thread for that chunk): wait for the neighbour's load instead
                long missing = missingNeighbour(level, w.pos);
                if (missing != Long.MIN_VALUE) {
                    queue(level, w, missing);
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
                } else if (w.state != null) {
                    Map<BlockPos, BlockState> states = STATES.get(level);
                    if (states != null) states.remove(w.pos, w.state);
                    BlockState placed = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$deepslateOre(level, w.state, w.pos, true);
                    level.setBlock(w.pos, placed, WRITE_FLAGS);
                    refreshShapes(level, w.pos);
                } else {
                    BlockState current = level.getBlockState(w.pos);
                    BlockState next = BlockBridge.withMeta(current, w.meta);
                    if (next != current && level.setBlock(w.pos, next, WRITE_FLAGS)) refreshShapes(level, w.pos);
                    forget(level, w.pos);
                }
            } catch (RuntimeException e) {
                if(w.durable!=0)retain(level,w,key);
                LOG.debug("Deferred legacy generation write at {} failed", w.pos, e);
            }
        }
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
        PENDING.computeIfAbsent(level,l->new ConcurrentHashMap<>()).compute(key,(k,queue)->{
            if(queue==null)queue=new ConcurrentLinkedQueue<>();queue.add(write);return queue;
        });
    }
    private static void applyIntercepted(ServerLevel level,net.minecraft.world.level.LevelAccessor access,Write write,long key){
        // vb1_7_3 not supported in this port
    }
}
