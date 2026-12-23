package dev.modding.legacyconnector.v1_7_10.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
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
import dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge;
import dev.modding.legacyconnector.v1_7_10.bridge.WorldGenBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chunk generator of a mod dimension: runs the legacy {@code IChunkProvider} of the mod's world provider. Terrain
 * comes from {@code provideChunk} (block and metadata arrays copied into the chunk); structures, trees and ores
 * from {@code populate}, run against the generation region.
 */
public class LegacyChunkGenerator extends ChunkGenerator {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    public static final Codec<LegacyChunkGenerator> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("dimension").forGetter(g -> g.dimension),
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource),
            Codec.STRING.optionalFieldOf("world_type", "").forGetter(g -> g.worldType)).apply(i, LegacyChunkGenerator::new));

    private final int dimension;
    /** Name of the legacy world type this generator is the overworld of ("" for a mod dimension; then {@code dimension} is its id, else 0). */
    private final String worldType;
    private volatile IChunkProvider legacy;
    private boolean failed;
    /** Set while the mod's generator is being constructed (a constructor reading currentChunkProvider must not recurse). */
    private boolean creating;

    public LegacyChunkGenerator(int dimension, BiomeSource biomeSource) {
        this(dimension, biomeSource, "");
    }

    public LegacyChunkGenerator(int dimension, BiomeSource biomeSource, String worldType) {
        super(biomeSource);
        this.dimension = dimension;
        this.worldType = worldType;
    }

    /**
     * Whether a chunk of a legacy-generated level is in memory with its legacy terrain, full or not. 1.7.10 had no unfinished
     * chunks: once {@code provideChunk} ran, the chunk existed and was saved with the mods' data (LOTR keeps per-chunk biome
     * variants it drops for chunks that do not exist).
     */
    public static boolean generatedInMemory(net.minecraft.world.level.Level level, int chunkX, int chunkZ) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !isLegacy(server)) return false;
        var holder = dev.modding.legacyconnector.core.ReadyChunks.holder(server, chunkX, chunkZ);
        return holder != null && holder.getFullChunk() != null;
    }

    /** Whether a level's terrain comes from a legacy chunk provider. */
    public static boolean isLegacy(net.minecraft.server.level.ServerLevel level) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        return generator instanceof LegacyChunkGenerator || generator instanceof LegacyEndChunkGenerator;
    }

    /**
     * The legacy chunk provider of the world's level when a legacy mod's generator makes its terrain (created now if needed), else null.
     * {@code ChunkProviderServer.currentChunkProvider} answers with it.
     */
    public static IChunkProvider legacyProviderOf(legacyconnector.v1_7_10.net.minecraft.world.World world) {
        if (world == null || !(world.mcc$levelObject() instanceof net.minecraft.server.level.ServerLevel level)) return null;
        return level.getChunkSource().getGenerator() instanceof LegacyChunkGenerator generator ? generator.legacy() : null;
    }

    /** Whether the world's level is a server level whose terrain a legacy chunk provider makes. */
    public static boolean legacyGenerated(legacyconnector.v1_7_10.net.minecraft.world.World world) {
        return world != null && world.mcc$levelObject() instanceof net.minecraft.server.level.ServerLevel level && isLegacy(level);
    }

    /** The mod's chunk provider (created now when nothing generated a chunk yet: spawns in already generated chunks after a restart), null if it cannot be made. */
    public IChunkProvider mcc$provider() {
        return legacy();
    }

    /** The legacy world type of a world preset whose overworld this generates ("" for a mod dimension). */
    public String mcc$worldType() {
        return worldType;
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** The mod's chunk provider (created once, from the provider of the dimension's level). */
    private synchronized IChunkProvider legacy() {
        if (legacy == null && !failed && !creating) {
            var provider = LegacyDimensions.provider(dimension);
            if (provider != null) {
                creating = true;
                try {
                    legacy = provider.createChunkGenerator();
                    if (legacy == null) {
                        LOG.warn("The world provider of dimension {} has no chunk generator", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension));
                        failed = true;
                    } else if (provider.worldObj != null && provider.worldObj.getChunkProvider()
                            instanceof legacyconnector.v1_7_10.net.minecraft.world.gen.ChunkProviderServer server && server.mcc$generatorIfSet() == null) {
                        // 1.7.10's ChunkProviderServer holds the generator: mods read WorldServer.theChunkProviderServer.currentChunkProvider
                        // and cast it to theirs (The Betweenlands' DecorationHelper: null here, every chunk's decoration threw).
                        legacyconnector.v1_7_10.net.minecraft.world.gen.ChunkProviderServer.mcc$set$currentChunkProvider(server, legacy);
                    }
                } catch (RuntimeException | LinkageError e) {
                    LOG.error("The chunk generator of dimension {} could not be created", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), e);
                    failed = true;
                } finally {
                    creating = false;
                }
            }
        }
        return legacy;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(java.util.concurrent.Executor executor, Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> fill(chunk, false), Util.backgroundExecutor());
    }

    /**
     * The legacy {@code provideChunk} of one chunk, copied into the modern chunk. {@code additive}: only into air (the legacy
     * terrain is added to terrain something else generated, see {@link LegacyEndChunkGenerator}).
     */
    ChunkAccess fill(ChunkAccess chunk, boolean additive) {
        IChunkProvider provider = legacy();
        if (provider == null) {
            diagnose("has no legacy chunk provider (generator creation failed or the world provider is missing): empty chunks");
            return chunk;
        }
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        if (!additive) {
            ModernTerrain1710 modern = modernTerrain().terrain();
            if (modern != null) {
                try {
                    Object[] arrays = modern.generate(cx, cz);
                    copyInto(chunk, (Block[]) arrays[0], (byte[]) arrays[1], 256, false);
                    return chunk;
                } catch (RuntimeException | LinkageError e) {
                    // the mod's own terrain for this chunk rather than a hole
                    if (modern.failures.incrementAndGet() <= 3) LOG.error("Modern terrain of dimension {} failed at chunk {},{}; the mod's terrain stands in", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), cx, cz, e);
                }
            }
        }
        Chunk generated;
        try {
            try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn165 = LegacyGeneration.turn(LegacyGeneration.monitor(provider), dimension, cx, cz)) { // nearest a player first
                synchronized (LegacyGeneration.monitor(provider)) {
                    synchronized (provider) {
                        synchronized (LegacyGeneration.monitor(biomeLock(provider))) { // the manager's module monitor, in the one order every path takes
                            synchronized (biomeLock(provider)) {
                                Chunk.mcc$beginDetached();
                                try {
                                    generated = provider.provideChunk(cx, cz);
                                } finally {
                                    Chunk.mcc$endDetached();
                                }
                            }
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            dev.modding.legacyconnector.core.worldgen.GenerationFailures.report(LOG, "terrain of dimension " + LegacyDimensions.label(dimension), provider, "chunk " + cx + "," + cz, e);
            return chunk;
        }
        if (generated == null || !generated.mcc$hasArrays()) {
            diagnose(generated == null ? "provideChunk returned null: empty chunks"
                    : "provideChunk returned a chunk that has no block arrays (built from " + generated.getClass().getName() + "): empty chunks");
            return chunk;
        }
        copyInto(chunk, generated.mcc$blocks(), generated.mcc$meta(), generated.mcc$arrayHeight(), additive);
        return chunk;
    }

    /** Legacy block and metadata arrays (index {@code (x * 16 + z) * height + y}) into the modern chunk. */
    private void copyInto(ChunkAccess chunk, Block[] blocks, byte[] meta, int height, boolean additive) {
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int column = (x * 16 + z) * height;
                for (int y = 0; y < height && y < 256; y++) {
                    Block block = blocks[column | y];
                    if (block == null) continue;
                    BlockState state = BlockBridge.toModern(block, meta[column | y] & 15);
                    if (state.isAir()) continue;
                    pos.set((cx << 4) + x, y, (cz << 4) + z);
                    if (additive && !chunk.getBlockState(pos).isAir()) continue;
                    chunk.setBlockState(pos, state, false);
                }
                if (!additive && !worldType.isEmpty()) fillBelowLegacyFloor(chunk, (cx << 4) + x, (cz << 4) + z, pos);
            }
        }
    }

    private volatile ModernTerrain1710.Decision modern;
    private final Object decideLock = new Object();

    /**
     * Whether this mod dimension generates modern terrain ({@code worldgen.modernDimensionTerrain}, {@link ModernTerrain1710}):
     * decided once, on first use or at server start, and logged.
     */
    public ModernTerrain1710.Decision modernTerrain() {
        ModernTerrain1710.Decision d = modern;
        if (d != null) return d;
        synchronized (decideLock) {
            if (modern == null) {
                if (!worldType.isEmpty() || dimension == 0 || dimension == 1) {
                    modern = new ModernTerrain1710.Decision(null, "off (not a mod dimension)");
                } else {
                    IChunkProvider provider = legacy();
                    modern = ModernTerrain1710.decide(dimension, provider, LegacyDimensions.provider(dimension));
                }
            }
            return modern;
        }
    }

    /** The modern terrain once decided on (never triggers the decision: callers may hold the legacy generation lock). */
    private ModernTerrain1710 decidedModern() {
        ModernTerrain1710.Decision d = modern;
        return d == null ? null : d.terrain();
    }

    public int legacyDimension() {
        return dimension;
    }

    /**
     * The overworld of a legacy world type is 256 blocks high from legacy y=0, while the 1.21.1 overworld reaches down to -64: below a column whose legacy
     * floor (bedrock at y=0) is solid the deep part is filled with deepslate and a bedrock floor, as the modern overworld has, so nothing falls into a void.
     */
    private static void fillBelowLegacyFloor(ChunkAccess chunk, int worldX, int worldZ, BlockPos.MutableBlockPos pos) {
        int min = chunk.getMinBuildHeight();
        if (min >= 0 || chunk.getBlockState(pos.set(worldX, 0, worldZ)).isAir()) return;
        BlockState deep = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState();
        for (int y = -1; y > min; y--) chunk.setBlockState(pos.set(worldX, y, worldZ), deep, false);
        chunk.setBlockState(pos.set(worldX, min, worldZ), net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(), false);
    }

    private volatile boolean diagnosed;

    /** One line per dimension, never per chunk. */
    private void diagnose(String what) {
        if (diagnosed) return;
        diagnosed = true;
        LOG.warn("Dimension {} {}", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), what);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        populate(level, chunk, true);
    }

    private static final ClassValue<Boolean> OVERRIDES_LOCATE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                Class<?> declaring = type.getMethod("findClosestStructure", World.class, String.class, int.class, int.class, int.class).getDeclaringClass();
                return !declaring.getName().startsWith("legacyconnector.") && !declaring.getName().startsWith("dev.modding.legacyconnector.");
            } catch (ReflectiveOperationException | LinkageError e) {
                return false;
            }
        }
    };

    /** Whether a mod's chunk provider answers {@code findClosestStructure} itself (the shim's and the layer's providers defer to the modern locator). */
    public static boolean providerOverridesLocate(IChunkProvider provider) {
        return OVERRIDES_LOCATE.get(provider.getClass());
    }

    private static final ClassValue<Boolean> OVERRIDES_SEED = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                Class<?> declaring = type.getMethod("getSeed").getDeclaringClass();
                return !declaring.getName().startsWith("legacyconnector.") && !declaring.getName().startsWith("dev.modding.legacyconnector.");
            } catch (ReflectiveOperationException | LinkageError e) {
                return false;
            }
        }
    };

    /** Whether a mod's world provider answers {@code getSeed} itself (Forge's {@code World.getSeed()} asks the provider). */
    public static boolean providerOverridesSeed(legacyconnector.v1_7_10.net.minecraft.world.WorldProvider provider) {
        return OVERRIDES_SEED.get(provider.getClass());
    }

    // ------------------------------------------------------------------ recreateStructures

    /** Chunks loaded from disk whose structure starts the mod's provider is to rebuild ({@code IChunkProvider.recreateStructures}), per level. */
    private static final java.util.Map<net.minecraft.server.level.ServerLevel, java.util.Queue<Long>> RECREATE = new java.util.WeakHashMap<>();
    private static final int RECREATE_PER_TICK = 8;
    private static final int RECREATE_QUEUE_MAX = 8192;
    /** 0 = unknown, 1 = the provider overrides recreateStructures, 2 = it does not. */
    private volatile int overridesRecreate;
    private static int recreateFailures;
    private static long recreateNanos;
    private static int recreateChunks;
    private static long recreateWorstNanos;

    /**
     * 1.7.10's {@code ChunkProviderServer.loadChunk} called {@code recreateStructures} for a chunk read from disk, so the provider's structure
     * generators knew the starts around it (mob spawn lists asked for a fortress or a temple, structure lookups). A chunk the game generated
     * ran {@code provideChunk}, which records them. The listener only queues; the server thread drains the queue a few chunks per tick.
     */
    public static void register(net.minecraftforge.eventbus.api.IEventBus gameBus) {
        gameBus.addListener((net.minecraftforge.event.level.ChunkEvent.Load e) -> {
            if (e.isNewChunk() || !(e.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
            if (!(level.getChunkSource().getGenerator() instanceof LegacyChunkGenerator)) return;
            java.util.Queue<Long> queue;
            synchronized (RECREATE) {
                queue = RECREATE.computeIfAbsent(level, k -> new java.util.concurrent.ConcurrentLinkedQueue<>());
            }
            if (queue.size() < RECREATE_QUEUE_MAX) queue.add(e.getChunk().getPos().toLong());
        });
        gameBus.addListener((net.minecraftforge.event.TickEvent.LevelTickEvent e) -> {
            if (!(e.level instanceof net.minecraft.server.level.ServerLevel level)) return;
            java.util.Queue<Long> queue;
            synchronized (RECREATE) {
                queue = RECREATE.get(level);
            }
            if (queue == null || queue.isEmpty() || !(level.getChunkSource().getGenerator() instanceof LegacyChunkGenerator generator)) return;
            generator.drainRecreate(level, queue);
        });
    }

    private void drainRecreate(net.minecraft.server.level.ServerLevel level, java.util.Queue<Long> queue) {
        if (overridesRecreate == 2) {
            queue.clear();
            return;
        }
        IChunkProvider provider = legacy();
        if (provider == null) {
            queue.clear();
            return;
        }
        if (overridesRecreate == 0) {
            boolean own = false;
            try {
                Class<?> declaring = provider.getClass().getMethod("recreateStructures", int.class, int.class).getDeclaringClass();
                own = !declaring.getName().startsWith("legacyconnector.") && !declaring.getName().startsWith("dev.modding.legacyconnector.");
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // no such method: nothing to call
            }
            overridesRecreate = own ? 1 : 2;
            if (!own) {
                queue.clear();
                return;
            }
        }
        {
            for (int n = 0; n < RECREATE_PER_TICK; n++) {
                Long packed = queue.poll();
                if (packed == null) break;
                if (!level.hasChunk(net.minecraft.world.level.ChunkPos.getX(packed), net.minecraft.world.level.ChunkPos.getZ(packed))) continue;
                long started = System.nanoTime();
                try {
                    synchronized (LegacyGeneration.monitor(provider)) {
                        synchronized (provider) {
                            provider.recreateStructures(net.minecraft.world.level.ChunkPos.getX(packed), net.minecraft.world.level.ChunkPos.getZ(packed));
                        }
                    }
                    long took = System.nanoTime() - started;
                    recreateNanos += took;
                    recreateWorstNanos = Math.max(recreateWorstNanos, took);
                    if (++recreateChunks % 128 == 0 || recreateChunks == 1) {
                        LOG.info("recreateStructures: {} chunks so far, {} ms in total, worst chunk {} ms (the monitor wait counts)", recreateChunks,
                                recreateNanos / 1_000_000L, recreateWorstNanos / 1_000_000L);
                    }
                } catch (RuntimeException | LinkageError failure) {
                    if (recreateFailures++ < 3) LOG.warn("recreateStructures of {} failed for chunk {}", provider.getClass().getName(), new net.minecraft.world.level.ChunkPos(packed), failure);
                    dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("legacy recreateStructures", provider, failure);
                }
            }
        }
    }

    /** The legacy {@code populate} of one chunk, then (unless a vanilla feature runs them in this dimension) the mods' world generators. */
    void populate(WorldGenLevel level, ChunkAccess chunk, boolean worldGenerators) {
        IChunkProvider provider = legacy();
        LevelAccessor previous = World.mcc$enterRegion(level);
        try {
            try {
                dev.modding.legacyconnector.v1_7_10.bridge.EventBridge1710.earlyLoad(level, chunk.getPos().x, chunk.getPos().z);
            } catch (RuntimeException | LinkageError e) {
                dev.modding.legacyconnector.core.worldgen.GenerationFailures.report(LOG, "chunk load events of dimension " + dimension, null, "chunk " + chunk.getPos(), e);
            }
            boolean intercepted = false;
            // blocks that populators of neighbouring chunks wrote into this one earlier (a tree that grew across the border) go in first,
            // as 1.7.10 wrote them into the chunk the moment it was generated; waiting for the chunk's load placed them late or, after a restart, never
            dev.modding.legacyconnector.v1_7_10.bridge.DeferredGenWrites.applyDuringGeneration(level, chunk.getPos().x, chunk.getPos().z);
            if (provider != null) {
                try {
                    try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn267 = LegacyGeneration.turn(LegacyGeneration.monitor(provider), dimension, chunk.getPos().x, chunk.getPos().z)) { // nearest a player first
                        synchronized (LegacyGeneration.monitor(provider)) {
                            synchronized (provider) {
                                synchronized (LegacyGeneration.monitor(biomeLock(provider))) { // the manager's module monitor, in the one order every path takes
                                    synchronized (biomeLock(provider)) {
                                        provider.populate(provider, chunk.getPos().x, chunk.getPos().z);
                                        ModernTerrain1710 modern = decidedModern();
                                        if (modern != null) modern.populated.incrementAndGet();
                                        intercepted = intercept(chunk.getPos().x, chunk.getPos().z, provider);
                                    }
                                }
                            }
                        }
                    }
                } catch (RuntimeException | LinkageError e) {
                    dev.modding.legacyconnector.core.worldgen.GenerationFailures.report(LOG, "population of dimension " + LegacyDimensions.label(dimension), provider, "chunk " + chunk.getPos(), e);
                }
            }
            // Chunk.populateChunk ran the mods' IWorldGenerators right after the provider's populate, in every dimension
            // (Thaumcraft's Outer Lands maze, ores and structures other mods add to a mod's dimension).
            if (!intercepted && worldGenerators) WorldGenBridge.decorateModDimension(level, chunk.getPos().x, chunk.getPos().z, provider);
        } finally {
            World.mcc$leaveRegion(previous);
        }
    }

    /**
     * Code that coremods patched into {@code ChunkProviderServer.populate} around the IWorldGenerator pass (the call to
     * {@code GameRegistry.generateWorld}), run here at the same point: after the provider's populate, with the dimension's
     * world (its writes reach the generation region, see {@code World.mcc$enterRegion}). Returning true skips the pass, as a
     * cancelled hook did.
     */
    public interface PopulationInterceptor {
        boolean intercept(World world, int chunkX, int chunkZ, IChunkProvider generator);
    }

    private static final List<PopulationInterceptor> INTERCEPTORS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addPopulationInterceptor(PopulationInterceptor interceptor) {
        INTERCEPTORS.add(interceptor);
    }

    private boolean intercept(int chunkX, int chunkZ, IChunkProvider provider) {
        if (INTERCEPTORS.isEmpty()) return false;
        var wp = LegacyDimensions.provider(dimension);
        World world = wp == null ? null : wp.worldObj;
        if (world == null) return false;
        boolean skip = false;
        for (PopulationInterceptor i : INTERCEPTORS) {
            try {
                skip |= i.intercept(world, chunkX, chunkZ, provider);
            } catch (RuntimeException | LinkageError e) {
                dev.modding.legacyconnector.core.worldgen.GenerationFailures.report(LOG, "population hook of dimension " + dimension, i, "chunk " + chunkX + "," + chunkZ, e);
            }
        }
        return skip;
    }

    /** The chunk manager's own monitor, held inside {@link LegacyGeneration#monitor} (mods synchronize on it too). */
    private Object biomeLock(IChunkProvider provider) {
        var wp = LegacyDimensions.provider(dimension);
        return wp != null && wp.worldChunkMgr != null ? wp.worldChunkMgr : provider;
    }

    /**
     * The structure sets of a mod dimension without the concentric-ring placements (the game's strongholds). Their 128 ring positions per
     * level are found by sampling the biome source around each one (about a hundred thousand legacy biome lookups per level, all under
     * the legacy generation lock), which every mod dimension of a pack ran at once when the server started: the spawn area waited
     * behind them (26 s of a 22-dimension pack). 1.7.10 put no game strongholds into mod dimensions; a mod whose chunk provider builds
     * strongholds still does from its own {@code populate}. The overworld of a legacy world type keeps them.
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
        ModernTerrain1710 m = decidedModern();
        return m != null ? m.seaLevel() : 63;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        ModernTerrain1710 m = decidedModern();
        return m != null ? m.baseHeight(x, z, type) : 64;
    }

    /**
     * The terrain column the legacy provider makes at a position: a populator's read past its generation region ({@code
     * GenerationFarReads}) generated that chunk in 1.7.10, and populators walk such columns down to the ground (ChromatiCraft's glow
     * caves: an all-air column was a loop of four billion reads that held up the world). Taken from {@code provideChunk} of the chunk,
     * kept for the last {@value #PREDICTED_CHUNKS} chunks; an empty column when the provider fails or is generating itself.
     */
    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        ModernTerrain1710 modern = decidedModern();
        if (modern != null) return new NoiseColumn(0, modern.baseColumn(x, z));
        int min = level.getMinBuildHeight();
        Terrain predicted = predicted(x >> 4, z >> 4);
        if (predicted == null) return new NoiseColumn(min, new BlockState[0]);
        Block[] blocks = predicted.blocks();
        byte[] meta = predicted.meta();
        int height = predicted.height();
        int top = Math.min(Math.min(height, 256), level.getMaxBuildHeight());
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockState[] states = new BlockState[Math.max(0, top - min)];
        int column = ((x & 15) * 16 + (z & 15)) * height;
        for (int y = min; y < top; y++) {
            Block block = y < 0 ? null : blocks[column | y];
            states[y - min] = block == null ? air : BlockBridge.toModern(block, meta[column | y] & 15);
        }
        return new NoiseColumn(min, states);
    }

    private static final int PREDICTED_CHUNKS = 16;
    /** A copy of a provided chunk's arrays (providers may reuse their buffers between calls). */
    private record Terrain(Block[] blocks, byte[] meta, int height) {}

    private final java.util.Map<Long, Terrain> predictedChunks = new java.util.LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<Long, Terrain> eldest) {
            return size() > PREDICTED_CHUNKS;
        }
    };
    /** Set while this thread predicts a chunk: a provider that reads around itself while it generates gets empty columns. */
    private static final ThreadLocal<int[]> PREDICTING = ThreadLocal.withInitial(() -> new int[1]);

    private Terrain predicted(int cx, int cz) {
        long key = net.minecraft.world.level.ChunkPos.asLong(cx, cz);
        synchronized (predictedChunks) {
            Terrain known = predictedChunks.get(key);
            if (known != null) return known;
        }
        int[] depth = PREDICTING.get();
        if (depth[0] > 0) return null;
        IChunkProvider provider = legacy();
        if (provider == null) return null;
        Chunk generated;
        depth[0]++;
        try {
            try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn433 = LegacyGeneration.turn(LegacyGeneration.monitor(provider), dimension, cx, cz)) { // nearest a player first
                synchronized (LegacyGeneration.monitor(provider)) {
                    synchronized (provider) {
                        synchronized (LegacyGeneration.monitor(biomeLock(provider))) { // the manager's module monitor, in the one order every path takes
                            synchronized (biomeLock(provider)) {
                                Chunk.mcc$beginDetached();
                                try {
                                    generated = provider.provideChunk(cx, cz);
                                } finally {
                                    Chunk.mcc$endDetached();
                                }
                            }
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            return null;
        } finally {
            depth[0]--;
        }
        if (generated == null || !generated.mcc$hasArrays()) return null;
        Terrain terrain = new Terrain(generated.mcc$blocks().clone(), generated.mcc$meta().clone(), generated.mcc$arrayHeight());
        synchronized (predictedChunks) {
            predictedChunks.put(key, terrain);
        }
        return terrain;
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Legacy dimension " + dimension + (decidedModern() != null ? " (modern terrain)" : ""));
    }
}
