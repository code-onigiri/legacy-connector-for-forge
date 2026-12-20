package dev.modding.legacyconnector.v1_12_2.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.ChunkPrimer;
import legacyconnector.v1_12_2.net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import dev.modding.legacyconnector.v1_12_2.bridge.StatesBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chunk generator of a 1.12.2 mod dimension: runs the {@code IChunkGenerator} of the mod's {@code WorldProvider}. Terrain comes from
 * {@code generateChunk} (the primer's states converted into the proto chunk through the block bridge, on a worker thread), trees,
 * structures and ores from {@code populate} plus the mods' {@code IWorldGenerator}s, run on the generation region (the mod's world
 * object writes into the region on that thread, see {@code World.mcc$enterRegion}).
 */
public class LegacyChunkGenerator1122 extends ChunkGenerator {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    public static final Codec<LegacyChunkGenerator1122> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("dimension").forGetter(g -> g.dimension),
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource),
            Codec.STRING.optionalFieldOf("world_type", "").forGetter(g -> g.worldType)).apply(i, LegacyChunkGenerator1122::new));

    private static final java.util.concurrent.atomic.AtomicInteger FAILURES = new java.util.concurrent.atomic.AtomicInteger();
    private final int dimension;
    /** Name of the legacy world type this generator is the overworld of ("" for a mod dimension; then {@code dimension} is its id, else 0). */
    private final String worldType;
    private volatile IChunkGenerator legacy;
    private volatile net.minecraft.server.level.ServerLevel attached;
    private boolean failed;

    public LegacyChunkGenerator1122(int dimension, BiomeSource biomeSource) {
        this(dimension, biomeSource, "");
    }

    public LegacyChunkGenerator1122(int dimension, BiomeSource biomeSource, String worldType) {
        super(biomeSource);
        this.dimension = dimension;
        this.worldType = worldType;
    }

    /** The legacy world type of a world preset whose overworld this generates ("" for a mod dimension). */
    public String mcc$worldType() {
        return worldType;
    }

    /**
     * Creates the mod's generator for the overworld of a world type with its own generator right when the level exists (before its
     * {@code WorldEvent.Load}: RTG reads {@code world.getChunkProvider().chunkGenerator} there). No-op for other levels.
     */
    public static void attach(net.minecraft.server.level.ServerLevel level) {
        if (level.getChunkSource().getGenerator() instanceof LegacyChunkGenerator1122 g && !g.worldType.isEmpty()) {
            g.attachTo(level);
        } else if (level.getChunkSource().getGenerator() instanceof SwitchGenerator1122 s) {
            s.attach(level);
        }
    }

    void attachTo(net.minecraft.server.level.ServerLevel level) {
        attached = level;
        legacy();
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    private volatile Object relief;

    /** The extra relief of this dimension ({@code worldgen.dimensionRelief}), or null; resolved once its level exists. */
    private dev.modding.legacyconnector.core.terrain.DimensionRelief relief() {
        Object r = relief;
        if (r == null) {
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            var level = attached != null ? attached : server == null ? null : Dimensions1122.level(server, dimension);
            if (level == null) return null;
            var made = dev.modding.legacyconnector.core.terrain.DimensionRelief.of(level.dimension().location().toString(), level.getSeed());
            relief = r = made == null ? Boolean.FALSE : made;
            if (made != null) LOG.info("1.12.2 dimension {} ({}): extra terrain relief on (worldgen.dimensionRelief)", dimension, level.dimension().location());
        }
        return r instanceof dev.modding.legacyconnector.core.terrain.DimensionRelief d ? d : null;
    }

    /**
     * Terrain lanes: more instances of the mod's chunk generator (made like the first one, by the dimension's world provider), so chunks
     * build their terrain in parallel on the generation threads (C2ME's or the game's). A 1.12 generator keeps most of its working state
     * (random, noise buffers, carvers, structure maps) in its own fields, but mods also keep per-chunk state on shared objects (biomes
     * are singletons: the Betweenlands' biome generators hold their noise and the chunk's biome grid), and then two instances at once
     * build wrong terrain. So a dimension earns lanes: {@link #lanesCheck} builds test chunks on one instance and again on several at
     * once, and lanes are used only when every chunk comes out the same. Lanes only ever run beside each other (the read side of
     * {@link #order}); the first instance's terrain, population and structure replay take the write side, so they never overlap a lane.
     * The first instance keeps population: it replays each lane chunk's structure starts through {@code recreateStructures}, the hook 1.12
     * itself runs for chunks loaded from disk, so its {@code populate} places the same structure pieces as when it built every chunk.
     */
    private final java.util.concurrent.locks.ReentrantReadWriteLock order = new java.util.concurrent.locks.ReentrantReadWriteLock(true);
    /** 0: not checked, 1: checking, 2: lanes on, 3: lanes off. */
    private volatile int lanesChecked;
    private static final int LANES;
    static {
        int lanes;
        try {
            lanes = Integer.parseInt(String.valueOf(dev.modding.legacyconnector.core.flags.Flags.WORLDGEN_LANES_1122.get()).trim());
        } catch (RuntimeException e) {
            lanes = 0;
        }
        LANES = lanes > 0 ? lanes : Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() / 2));
    }
    private final java.util.concurrent.ConcurrentLinkedQueue<IChunkGenerator> idleLanes = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private final java.util.concurrent.atomic.AtomicInteger lanesMade = new java.util.concurrent.atomic.AtomicInteger();
    private volatile boolean lanesOff;

    /** An idle terrain lane, a new one while fewer than {@link #LANES} - 1 exist, or null (then the first instance builds the chunk). */
    private IChunkGenerator borrowLane(IChunkGenerator first) {
        if (lanesOff || LANES <= 1) return null;
        if (lanesChecked != 2) {
            if (lanesChecked == 0) lanesCheck(first);
            if (lanesChecked != 2) return null;
        }
        IChunkGenerator lane = idleLanes.poll();
        if (lane != null) return lane;
        if (lanesMade.incrementAndGet() > LANES - 1) {
            lanesMade.decrementAndGet();
            return null;
        }
        IChunkGenerator made;
        try {
            made = create(false);
        } catch (RuntimeException | LinkageError e) {
            made = null;
        }
        // a provider that hands out its one generator (or another kind) cannot have lanes: everything stays on the first instance
        if (made == null || made == first || made.getClass() != first.getClass()) {
            if (!lanesOff) LOG.info("1.12.2 dimension {}: its world provider gives no second chunk generator; terrain is built by one instance", dimension);
            lanesOff = true;
            return null;
        }
        return made;
    }

    /**
     * Whether this dimension's generator builds the same terrain on several instances at once: 64 chunks far from anything (structure
     * starts there are the same ones the world would find) on one instance, then twice on {@code min(LANES, 8)} instances from as many
     * threads. Runs once, holding the write side of {@link #order}: no real chunk is built while it runs.
     */
    private void lanesCheck(IChunkGenerator first) {
        synchronized (this) {
            if (lanesChecked != 0) return;
            lanesChecked = 1;
        }
        boolean same = false;
        String why = "";
        long t0 = System.nanoTime();
        order.writeLock().lock();
        try {
            int threads = Math.max(2, Math.min(LANES, 8));
            int[][] chunks = new int[64][];
            for (int i = 0; i < 64; i++) chunks[i] = new int[] {187_500 + (i % 8) * 3, -187_500 + (i / 8) * 3};
            IChunkGenerator reference = create(false);
            if (reference == null || reference == first || reference.getClass() != first.getClass()) {
                why = "its world provider gives no second chunk generator";
            } else {
                int[] want = new int[64];
                for (int i = 0; i < 64; i++) want[i] = terrainHash(reference.generateChunk(chunks[i][0], chunks[i][1]));
                same = true;
                for (int round = 0; round < 2 && same; round++) {
                    IChunkGenerator[] gens = new IChunkGenerator[threads];
                    for (int k = 0; k < threads; k++) gens[k] = create(false);
                    int[] got = new int[64];
                    Throwable[] failed = new Throwable[1];
                    Thread[] workers = new Thread[threads];
                    for (int k = 0; k < threads; k++) {
                        final int lane = k;
                        workers[k] = new Thread(() -> {
                            try {
                                for (int i = 63 - lane; i >= 0; i -= threads) got[i] = terrainHash(gens[lane].generateChunk(chunks[i][0], chunks[i][1]));
                            } catch (Throwable e) {
                                failed[0] = e;
                            }
                        }, "Legacy Connector terrain lane check");
                        workers[k].start();
                    }
                    for (Thread w : workers) w.join();
                    if (failed[0] != null) {
                        same = false;
                        why = "a test chunk failed on a lane: " + failed[0];
                    } else {
                        int differ = 0;
                        for (int i = 0; i < 64; i++) if (got[i] != want[i]) differ++;
                        if (differ > 0) {
                            same = false;
                            why = differ + " of 64 test chunks came out different when built at once (the generator shares state between instances)";
                        }
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            why = "interrupted";
            same = false;
        } catch (RuntimeException | LinkageError e) {
            why = "the check failed: " + e;
            same = false;
        } finally {
            order.writeLock().unlock();
        }
        if (same) {
            LOG.info("1.12.2 dimension {}: terrain is built by up to {} generator instances at once (checked in {} ms)", dimension, LANES,
                    (System.nanoTime() - t0) / 1_000_000);
        } else {
            lanesOff = true;
            LOG.info("1.12.2 dimension {}: terrain is built by one generator instance: {}", dimension, why);
        }
        lanesChecked = same ? 2 : 3;
    }

    private static int terrainHash(Chunk chunk) {
        if (chunk == null) return 0;
        ChunkPrimer primer = chunk.mcc$primer();
        return primer == null ? 1 : primer.mcc$contentHash();
    }

    /** A new generator from the dimension's world provider, or null (no level yet). */
    private IChunkGenerator create(boolean first) {
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        var level = attached != null ? attached : server == null ? null : Dimensions1122.level(server, dimension);
        if (level == null) return null;
        World world = WorldBridge1122.wrap(level);
        IChunkGenerator made = World.mcc$get$provider(world).createChunkGenerator();
        if (first && made != null && !worldType.isEmpty()) {
            // 1.12: the overworld's ChunkProviderServer holds the generator of the world type (RTG, Lost Cities read it)
            legacyconnector.v1_12_2.net.minecraft.world.gen.ChunkProviderServer.mcc$set$chunkGenerator(world.mcc$serverChunkProvider(), made);
        }
        return made;
    }

    /** The mod's chunk generator, for legacy code that reads the dimension's chunk provider. */
    public IChunkGenerator legacyGenerator() {
        return legacy();
    }

    /** The mod's chunk generator (created once, from the provider of the dimension's level). */
    private synchronized IChunkGenerator legacy() {
        if (legacy == null && !failed) {
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            var level = attached != null ? attached : server == null ? null : Dimensions1122.level(server, dimension);
            if (level != null) {
                try {
                    World world = WorldBridge1122.wrap(level);
                    legacy = World.mcc$get$provider(world).createChunkGenerator();
                    if (legacy == null) {
                        LOG.warn("The world provider of 1.12.2 dimension {} has no chunk generator", dimension);
                        failed = true;
                    } else if (!worldType.isEmpty()) {
                        // 1.12: the overworld's ChunkProviderServer holds the generator of the world type (RTG, Lost Cities read it)
                        legacyconnector.v1_12_2.net.minecraft.world.gen.ChunkProviderServer.mcc$set$chunkGenerator(world.mcc$serverChunkProvider(), legacy);
                    }
                } catch (RuntimeException | LinkageError e) {
                    LOG.error("The chunk generator of 1.12.2 dimension {} could not be created", dimension, e);
                    failed = true;
                }
            }
        }
        return legacy;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(java.util.concurrent.Executor executor, Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> {
            IChunkGenerator generator = legacy();
            if (generator == null) return chunk;
            int cx = chunk.getPos().x, cz = chunk.getPos().z;
            Chunk generated;
            try {
                long t0 = System.nanoTime();
                IChunkGenerator lane = borrowLane(generator);
                if (lane == null) {
                    order.writeLock().lock();
                    try {
                        synchronized (generator) {
                            generated = generator.generateChunk(cx, cz);
                        }
                    } finally {
                        order.writeLock().unlock();
                    }
                } else {
                    order.readLock().lock();
                    try {
                        synchronized (lane) {
                            generated = lane.generateChunk(cx, cz);
                        }
                    } finally {
                        order.readLock().unlock();
                        idleLanes.add(lane);
                    }
                    // the first instance learns the chunk's structure starts, as for a chunk loaded from disk (its populate places them)
                    if (generated != null) {
                        order.writeLock().lock();
                        try {
                            synchronized (generator) {
                                generator.recreateStructures(generated, cx, cz);
                            }
                        } finally {
                            order.writeLock().unlock();
                        }
                    }
                }
                if (dev.modding.legacyconnector.v1_12_2.bridge.WorldGenBridge1122.timing()) {
                    dev.modding.legacyconnector.v1_12_2.bridge.WorldGenBridge1122.time("dimension " + dimension + " generateChunk", System.nanoTime() - t0);
                }
            } catch (RuntimeException | LinkageError e) {
                LOG.error("1.12.2 dimension {} failed to generate chunk {},{}", dimension, cx, cz, e);
                return chunk;
            }
            dev.modding.legacyconnector.v1_12_2.bridge.ChunkCapabilities1122.adopt(generated, chunk);
            ChunkPrimer primer = generated == null ? null : generated.mcc$primer();
            if (primer == null) return chunk;
            long copyStart = System.nanoTime();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            // a legacy state converts to the same modern state every time (getMetaFromState is mod code): once per distinct state, not per block
            java.util.Map<Object, BlockState> converted = new java.util.IdentityHashMap<>();
            var relief = relief();
            BlockState[][] columns = relief == null ? null : new BlockState[256][256];
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = 0; y < 256; y++) {
                        if (!primer.mcc$isSet(x, y, z)) continue;
                        BlockState state;
                        try {
                            var legacyState = primer.getBlockState(x, y, z);
                            state = converted.get(legacyState);
                            if (state == null) {
                                state = StatesBridge1122.toModern(legacyState);
                                if (legacyState != null && state != null) converted.put(legacyState, state);
                            }
                        } catch (RuntimeException | LinkageError e) {
                            continue;
                        }
                        if (state == null || state.isAir()) continue;
                        if (columns != null) columns[x * 16 + z][y] = state;
                        else chunk.setBlockState(pos.set((cx << 4) + x, y, (cz << 4) + z), state, false);
                    }
                }
            }
            if (columns != null) {
                relief.apply(columns, cx << 4, cz << 4);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        BlockState[] col = columns[x * 16 + z];
                        for (int y = 0; y < 256; y++) {
                            if (col[y] != null && !col[y].isAir()) chunk.setBlockState(pos.set((cx << 4) + x, y, (cz << 4) + z), col[y], false);
                        }
                    }
                }
            }
            // the overworld of a world type reaches down to -64 in 1.21.1, legacy terrain starts at y=0: deepslate and a bedrock floor under a solid column
            int min = chunk.getMinBuildHeight();
            if (!worldType.isEmpty() && min < 0) {
                BlockState deep = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        if (chunk.getBlockState(pos.set((cx << 4) + x, 0, (cz << 4) + z)).isAir()) continue;
                        for (int y = -1; y > min; y--) chunk.setBlockState(pos.set((cx << 4) + x, y, (cz << 4) + z), deep, false);
                        chunk.setBlockState(pos.set((cx << 4) + x, min, (cz << 4) + z), net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(), false);
                    }
                }
            }
            if (dev.modding.legacyconnector.v1_12_2.bridge.WorldGenBridge1122.timing()) {
                dev.modding.legacyconnector.v1_12_2.bridge.WorldGenBridge1122.time("dimension " + dimension + " copy of the primer", System.nanoTime() - copyStart);
            }
            return chunk;
        }, Util.backgroundExecutor());
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        IChunkGenerator generator = legacy();
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        WorldGenLevel previous = World.mcc$enterRegion(level);
        try {
            try {
                dev.modding.legacyconnector.v1_12_2.bridge.WorldEvents1122.earlyLoad(level, cx, cz);
            } catch (RuntimeException | LinkageError e) {
                LOG.error("1.12.2 dimension {}: chunk load events failed before chunk {}", dimension, chunk.getPos(), e);
            }
            if (generator != null) {
                try {
                    long t0 = System.nanoTime();
                    order.writeLock().lock();
                    try {
                        synchronized (generator) {
                            generator.populate(cx, cz);
                        }
                    } finally {
                        order.writeLock().unlock();
                    }
                    if (dev.modding.legacyconnector.v1_12_2.bridge.WorldGenBridge1122.timing()) {
                        dev.modding.legacyconnector.v1_12_2.bridge.WorldGenBridge1122.time("dimension " + dimension + " populate", System.nanoTime() - t0);
                    }
                } catch (RuntimeException | LinkageError e) {
                    int n = FAILURES.incrementAndGet();
                    if (n <= 3 || n % 200 == 0) LOG.error("1.12.2 dimension {} failed to populate chunk {} ({} failures so far)", dimension, chunk.getPos(), n, e);
                }
            }
            // GameRegistry.generateWorld ran the mods' IWorldGenerators right after the provider's populate, in every dimension
            try {
                dev.modding.legacyconnector.v1_12_2.bridge.WorldGenBridge1122.decorateModDimension(level, cx, cz);
            } catch (RuntimeException | LinkageError e) {
                LOG.error("1.12.2 dimension {}: world generators failed in chunk {}", dimension, chunk.getPos(), e);
            }
        } finally {
            World.mcc$leaveRegion(previous);
        }
    }

    /**
     * The structure sets of a mod dimension without the concentric-ring placements (the game's strongholds), as for 1.7.10. Their 128
     * ring positions per level are found by sampling the biome source far around each one, all through the legacy biome provider (one
     * lookup at a time); a pack's mod dimensions listing every legacy biome qualified for them, and their chunks waited behind the
     * search (over ten minutes of thread time in a pack with the Betweenlands and the Emptiness). 1.12 put no game strongholds into mod
     * dimensions; a mod generator that builds them still does from its own {@code populate}. The overworld of a legacy world type keeps them.
     */
    @Override
    public net.minecraft.world.level.chunk.ChunkGeneratorStructureState createState(net.minecraft.core.HolderLookup<net.minecraft.world.level.levelgen.structure.StructureSet> lookup,
            RandomState random, long seed) {
        if (!worldType.isEmpty() || dimension == 0) return super.createState(lookup, random, seed);
        return net.minecraft.world.level.chunk.ChunkGeneratorStructureState.createForFlat(random, seed, biomeSource, lookup.listElements()
                .filter(set -> !(set.value().placement() instanceof net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement))
                .map(set -> (net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.StructureSet>) set));
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures,
            ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return 256;
    }

    @Override
    public int getSeaLevel() {
        return 63;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return 64;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(level.getMinBuildHeight(), new BlockState[0]);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Legacy 1.12.2 dimension " + dimension);
    }
}
