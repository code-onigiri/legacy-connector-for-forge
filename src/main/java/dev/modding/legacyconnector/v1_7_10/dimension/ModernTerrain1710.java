package dev.modding.legacyconnector.v1_7_10.dimension;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.WorldProvider;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import legacyconnector.v1_7_10.net.minecraft.world.biome.WorldChunkManager;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider;
import legacyconnector.v1_7_10.net.minecraft.world.gen.ChunkProviderGenerate;
import legacyconnector.v1_7_10.net.minecraft.world.gen.MapGenBase;
import legacyconnector.v1_7_10.net.minecraft.world.gen.MapGenCaves;
import legacyconnector.v1_7_10.net.minecraft.world.gen.MapGenRavine;
import legacyconnector.v1_7_10.net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import dev.modding.legacyconnector.core.LegacyConfig;
import dev.modding.legacyconnector.core.terrain.ModernTerrainShaper;
import dev.modding.legacyconnector.core.terrain.TerrainBytecodeScan;
import dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Modern terrain of a 1.7.10 mod dimension ({@code worldgen.modernDimensionTerrain}): the terrain comes from
 * {@link ModernTerrainShaper} (1.21 noises, smooth biome height blending, cell interpolation) driven by the dimension's own legacy
 * biome layout and each biome's {@code rootHeight}/{@code heightVariation}; the surface from each biome's {@code topBlock}/
 * {@code fillerBlock} (or its own {@code genTerrainBlocks} when it overrides it); the filler, fluid and sea level from a probe of
 * the mod's own terrain. Caves and ravines of the vanilla generators run on per-thread copies; a provider's own carvers and its
 * structure generators (which record the structure starts its {@code populate} builds) run under the legacy generation lock, as
 * its {@code provideChunk} ran them. Population, IWorldGenerators and structures are unchanged ({@link LegacyChunkGenerator}).
 *
 * <p>Eligibility is generic: the provider is vanilla's {@code ChunkProviderGenerate} or a subclass that keeps its terrain, or its
 * bytecode carries the standard height-noise algorithm; then a probe compares the terrain the mod's provider generates at sample
 * chunks with the modern terrain at the same places: no ceiling, no void floor, and per-biome surface heights that agree.
 */
public final class ModernTerrain1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    private static final Set<String> BIOME_METHODS = Set.of("getBiomesForGeneration", "func_76937_a");
    private static final Set<String> HEIGHT_FIELDS = Set.of("rootHeight", "field_76748_D", "heightVariation", "field_76749_E");
    private static final Set<String> TERRAIN_METHODS = Set.of("provideChunk", "func_73154_d", "func_147424_a", "func_147423_a",
            "replaceBlocksForBiome", "func_147422_a");
    /** Sample chunks of the probe: a spiral out to about 600 blocks. */
    private static final int SAMPLES = 16;
    /** Agreement the probe needs: mean per-biome surface height difference (after the offset), blocks. */
    private static final double MAX_BIOME_DIFF = 10.0;
    /** Largest calibrated shift of the surface: mods that raised the whole algorithm (a sea at y=191) still qualify. */
    private static final double MAX_OFFSET = 160.0;
    /** A shift larger than this must show in at least {@link #OFFSET_BIOMES} biomes: otherwise the heights come from elsewhere (a map). */
    private static final double SMALL_OFFSET = 12.0;
    private static final int OFFSET_BIOMES = 4;

    private static final ClassValue<Boolean> OWN_SURFACE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("genTerrainBlocks", World.class, Random.class, Block[].class, byte[].class, int.class, int.class, double.class)
                        .getDeclaringClass() != BiomeGenBase.class;
            } catch (NoSuchMethodException | LinkageError e) {
                return false;
            }
        }
    };

    private static final ThreadLocal<MapGenCaves> CAVES = ThreadLocal.withInitial(MapGenCaves::new);
    private static final ThreadLocal<Ravine> RAVINES = ThreadLocal.withInitial(Ravine::new);

    /** A vanilla ravine generator reading the biomes of the chunk being generated, never the world (worker threads). */
    private static final class Ravine extends MapGenRavine {
        BiomeGenBase[] biomes;

        @Override
        protected BiomeGenBase biomeAt(int x, int z, int chunkX, int chunkZ) {
            BiomeGenBase b = biomes == null ? null : biomes[(x & 15) + (z & 15) * 16];
            return b == null ? BiomeGenBase.plains : b;
        }
    }

    /** The decision for one dimension: {@code terrain} is null when the mod's own terrain stays. */
    public record Decision(ModernTerrain1710 terrain, String verdict) {}

    private final int dimension;
    private final IChunkProvider provider;
    private final WorldProvider worldProvider;
    final ModernTerrainShaper shaper;
    private Block filler = Blocks.stone;
    private int fillerMeta;
    private Block fluid = Blocks.water;
    private int fluidMeta;
    private int seaLevel = 63;
    private boolean bedrock = true;
    /** Air in the arrays: null as vanilla's provider leaves it, or {@code Blocks.air} when the mod's arrays hold it anywhere (its carvers may expect a block). */
    private volatile Block air;
    /** The provider's own map generators that failed on the modern terrain: skipped from then on (logged once each). */
    private final Set<Object> brokenGenerators = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** The provider's carvers in the order its provideChunk runs them (vanilla caves and ravines run on per-thread copies). */
    private final List<MapGenBase> carvers = new ArrayList<>();
    private final List<MapGenStructure> structures = new ArrayList<>();
    final AtomicLong chunks = new AtomicLong();
    /** Chunks of this dimension whose legacy population ran on modern terrain. */
    final AtomicLong populated = new AtomicLong();
    final AtomicLong failures = new AtomicLong();
    private volatile boolean biomeFailureLogged;

    private ModernTerrain1710(int dimension, IChunkProvider provider, WorldProvider worldProvider, long seed) {
        this.dimension = dimension;
        this.provider = provider;
        this.worldProvider = worldProvider;
        this.shaper = new ModernTerrainShaper(seed, this::sampleHeights);
        collectMapGens();
    }

    // ------------------------------------------------------------------ decision

    /** Decides and logs whether a dimension gets modern terrain (config, static check, probe). Never throws. */
    public static Decision decide(int dimension, IChunkProvider provider, WorldProvider worldProvider) {
        String name = provider == null ? "no chunk provider" : provider.getClass().getName();
        Decision d;
        try {
            d = decide0(dimension, provider, worldProvider);
        } catch (RuntimeException | LinkageError e) {
            LOG.error("Modern terrain decision for dimension {} failed; the mod's own terrain stays", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), e);
            d = new Decision(null, "off (decision failed: " + e + ")");
        }
        LOG.info("Modern terrain: dimension {} ({}): {}", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), name, d.verdict());
        return d;
    }

    private static Decision decide0(int dimension, IChunkProvider provider, WorldProvider worldProvider) {
        String global = LegacyConfig.modernDimensionTerrain();
        String own = LegacyConfig.modernDimensionTerrain(dimension);
        String want = own != null ? own : global.equals("eligible") ? "on" : global.equals("all") ? "force" : "off";
        if (provider == null) return new Decision(null, "off (no legacy chunk provider)");
        String check = staticCheck(provider.getClass());
        boolean candidate = check.startsWith("candidate");
        if (want.equals("off")) {
            return new Decision(null, "off (" + (own != null ? "dimension listed off" : "worldgen.modernDimensionTerrain = " + global) + "; static check: " + check + ")");
        }
        if (want.equals("on") && !candidate) return new Decision(null, "ineligible because " + check);
        if (worldProvider == null || worldProvider.worldObj == null) return new Decision(null, "off (the dimension has no legacy world yet)");
        long seed = worldProvider.worldObj.getSeed() ^ ((long) dimension * 0x9E3779B97F4A7C15L);
        ModernTerrain1710 terrain = new ModernTerrain1710(dimension, provider, worldProvider, seed);
        String probe = terrain.probe();
        boolean passed = probe.startsWith("agrees");
        if (want.equals("on") && !passed) return new Decision(null, "ineligible because " + probe + " (static check: " + check + ")");
        return new Decision(terrain, "on (" + (want.equals("force") && !(candidate && passed) ? "forced; " : "") + check + "; probe " + probe + ")");
    }

    /** The bytecode verdict: "candidate: ..." or the reason it is not one. */
    static String staticCheck(Class<?> cls) {
        if (cls == ChunkProviderGenerate.class) return "candidate: vanilla ChunkProviderGenerate";
        if (ChunkProviderGenerate.class.isAssignableFrom(cls)) {
            List<String> overridden = new ArrayList<>();
            for (Class<?> c = cls; c != ChunkProviderGenerate.class; c = c.getSuperclass()) {
                for (var m : c.getDeclaredMethods()) if (TERRAIN_METHODS.contains(m.getName())) overridden.add(c.getSimpleName() + "." + m.getName());
            }
            if (overridden.isEmpty()) return "candidate: ChunkProviderGenerate subclass that keeps its terrain";
            var markers = TerrainBytecodeScan.scan(cls, ChunkProviderGenerate.class, BIOME_METHODS, HEIGHT_FIELDS);
            return markers.standard() ? "candidate: overrides " + overridden + " with the standard height-noise algorithm"
                    : "overrides " + overridden + " (" + markers.missing() + ")";
        }
        var markers = TerrainBytecodeScan.scan(cls, Object.class, BIOME_METHODS, HEIGHT_FIELDS);
        return markers.standard() ? "candidate: own provider with the standard height-noise algorithm" : "own terrain algorithm (" + markers.missing() + ")";
    }

    /** The provider's map generators, as its provideChunk ran them: vanilla carvers per thread, others under the lock. */
    private void collectMapGens() {
        Map<String, MapGenBase> byName = new java.util.LinkedHashMap<>();
        List<Class<?>> chain = new ArrayList<>();
        for (Class<?> c = provider.getClass(); c != null && c != Object.class; c = c.getSuperclass()) chain.add(0, c);
        for (Class<?> c : chain) { // declaration order, superclass first: the fallback order
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !MapGenBase.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    if (f.get(provider) instanceof MapGenBase g) byName.put(f.getName(), g);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    // not readable: not run
                }
            }
        }
        List<String> order = new ArrayList<>();
        try {
            order.addAll(TerrainBytecodeScan.fieldReadOrder(provider.getClass(), TERRAIN_METHODS, "MapGen"));
        } catch (RuntimeException | LinkageError e) {
            // declaration order
        }
        List<MapGenBase> ordered = new ArrayList<>();
        for (String name : order) if (byName.containsKey(name)) ordered.add(byName.remove(name));
        ordered.addAll(byName.values());
        for (MapGenBase g : ordered) {
            if (g instanceof MapGenStructure s) structures.add(s);
            else carvers.add(g);
        }
    }

    // ------------------------------------------------------------------ probe

    /** Legacy terrain of one chunk from the mod's provider (null when it fails): {blocks, meta}. */
    Object[] legacyChunk(int cx, int cz) {
        Chunk generated;
        try {
            try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn214 = LegacyGeneration.turn(LegacyGeneration.monitor(provider), dimension, cx, cz)) { // nearest a player first
                synchronized (LegacyGeneration.monitor(provider)) {
                    synchronized (provider) {
                        synchronized (LegacyGeneration.monitor(biomeLock())) { // the manager's module monitor, in the one order every path takes
                            synchronized (biomeLock()) {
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
        }
        if (generated == null || !generated.mcc$hasArrays() || generated.mcc$arrayHeight() != 256) return null;
        return new Object[] {generated.mcc$blocks(), generated.mcc$meta()};
    }

    private static boolean empty(Block b) {
        return b == null || b == Blocks.air;
    }

    private static boolean liquid(Block b) {
        try {
            return b.getMaterial().isLiquid();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Height of the highest solid (not air, not liquid) block of column {@code (x, z)}, -1 for none. */
    static int surface(Block[] blocks, int x, int z) {
        int base = (x * 16 + z) * 256;
        for (int y = 255; y >= 0; y--) {
            Block b = blocks[base + y];
            if (!empty(b) && !liquid(b)) return y;
        }
        return -1;
    }

    /**
     * Generates sample chunks with the mod's provider and the modern terrain, takes the filler, fluid, sea level and bedrock floor
     * from the mod's, calibrates the height offset, and says whether the two agree ("agrees: ...") or why not.
     */
    private String probe() {
        Map<String, Integer> fillers = new HashMap<>();
        Map<String, Integer> fluids = new HashMap<>();
        Map<String, Block> blockOf = new HashMap<>();
        Map<Integer, Integer> seaTops = new HashMap<>();
        Map<BiomeGenBase, double[]> perBiome = new IdentityHashMap<>(); // sum legacy, sum modern, n
        long nulls = 0, airBlocks = 0;
        int columns = 0, voidCols = 0, ceilingCols = 0, bedrockCols = 0, emptyCols = 0, lowDry = 0, liquidCols = 0, failed = 0;
        double sumL = 0, sumL2 = 0, sumM = 0, sumM2 = 0;
        byte[] mats = new byte[65536];
        for (int i = 0; i < SAMPLES; i++) {
            double angle = i * 2.39996, r = 4 + i * 2.4;
            int cx = (int) Math.round(Math.cos(angle) * r), cz = (int) Math.round(Math.sin(angle) * r);
            Object[] legacy = legacyChunk(cx, cz);
            if (legacy == null) {
                failed++;
                continue;
            }
            Block[] blocks = (Block[]) legacy[0];
            byte[] meta = (byte[]) legacy[1];
            for (Block b : blocks) {
                if (b == null) nulls++;
                else if (b == Blocks.air) airBlocks++;
            }
            BiomeGenBase[] biomes = blockBiomes(cx, cz);
            shaper.fill(cx, cz, 63, true, mats);
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    columns++;
                    int base = (x * 16 + z) * 256;
                    int top = -1;
                    for (int y = 255; y >= 0; y--) if (!empty(blocks[base + y])) { top = y; break; }
                    if (top < 0) {
                        emptyCols++;
                        voidCols++;
                        continue;
                    }
                    int solid = surface(blocks, x, z);
                    if (liquid(blocks[base + top])) {
                        liquidCols++;
                        String key = System.identityHashCode(blocks[base + top]) + ":" + (meta[base + top] & 15);
                        fluids.merge(key, 1, Integer::sum);
                        blockOf.put(key, blocks[base + top]);
                        seaTops.merge(top + 1, 1, Integer::sum);
                    } else if (solid < 60) {
                        lowDry++;
                    }
                    boolean v = true;
                    for (int y = 1; y <= 4; y++) if (!empty(blocks[base + y])) v = false;
                    if (v) voidCols++;
                    for (int y = 252; y <= 255; y++) if (!empty(blocks[base + y]) && !liquid(blocks[base + y])) { ceilingCols++; break; }
                    if (blocks[base] == Blocks.bedrock) bedrockCols++;
                    for (int y = 8; y < solid - 8; y++) {
                        Block b = blocks[base + y];
                        if (empty(b) || liquid(b)) continue;
                        String key = System.identityHashCode(b) + ":" + (meta[base + y] & 15);
                        fillers.merge(key, 1, Integer::sum);
                        blockOf.put(key, b);
                    }
                    int modern = -1;
                    for (int y = 255; y >= 0; y--) if (mats[base + y] == ModernTerrainShaper.SOLID) { modern = y; break; }
                    if (solid < 0 || modern < 0) continue;
                    sumL += solid;
                    sumL2 += (double) solid * solid;
                    sumM += modern;
                    sumM2 += (double) modern * modern;
                    BiomeGenBase b = biomes[x + z * 16];
                    if (b != null) {
                        double[] acc = perBiome.computeIfAbsent(b, k -> new double[3]);
                        acc[0] += solid;
                        acc[1] += modern;
                        acc[2]++;
                    }
                }
            }
        }
        if (failed > SAMPLES / 2) return "fails: the mod's provider failed on " + failed + " of " + SAMPLES + " sample chunks";
        if (columns == 0) return "fails: no sample chunk";
        String best = top(fillers);
        if (best != null) {
            filler = blockOf.get(best);
            fillerMeta = Integer.parseInt(best.substring(best.indexOf(':') + 1));
        }
        bedrock = bedrockCols * 2 > columns;
        // a carver written for arrays that hold Blocks.air may dereference every entry it reads; one written for null also takes Blocks.air
        air = airBlocks > 0 ? Blocks.air : null;
        if (liquidCols * 100 >= columns) {
            String f = top(fluids);
            fluid = blockOf.get(f);
            fluidMeta = Integer.parseInt(f.substring(f.indexOf(':') + 1));
            seaLevel = seaTops.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(63);
        } else if (lowDry * 20 >= columns) {
            fluid = null; // low ground without a fluid: the dimension has no sea
        }
        String setup = "filler " + name(filler, fillerMeta) + ", " + (fluid == null ? "no fluid" : "fluid " + name(fluid, fluidMeta) + " below y=" + seaLevel)
                + (bedrock ? ", bedrock floor" : "");
        if (emptyCols * 2 > columns) return "fails: the mod's terrain is mostly empty (" + emptyCols + " of " + columns + " sampled columns); " + setup;
        if (voidCols * 4 > columns) return "fails: void below the terrain in " + voidCols + " of " + columns + " sampled columns (islands); " + setup;
        if (sumL / Math.max(1, columns - emptyCols) > 230) return "fails: the mod's surface is at the top of the world; " + setup;
        if (ceilingCols * 2 > columns) return "fails: a ceiling in " + ceilingCols + " of " + columns + " sampled columns; " + setup;
        // calibrate the surface offset from the biomes both sampled well, then compare what is left per biome
        double weight = 0, offset = 0;
        for (double[] acc : perBiome.values()) {
            if (acc[2] < 64) continue;
            offset += (acc[0] - acc[1]);
            weight += acc[2];
        }
        if (weight == 0) return "fails: no biome covered enough sampled columns; " + setup;
        offset /= weight;
        offset = Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, offset));
        int covered = 0;
        for (double[] acc : perBiome.values()) if (acc[2] >= 64) covered++;
        double diff = 0;
        int biomesCompared = 0;
        for (double[] acc : perBiome.values()) {
            if (acc[2] < 64) continue;
            diff += Math.abs(acc[0] / acc[2] - (acc[1] / acc[2] + offset)) * acc[2];
            biomesCompared++;
        }
        diff /= weight;
        int n = columns - emptyCols;
        double meanL = sumL / n, meanM = sumM / n;
        double sdL = Math.sqrt(Math.max(0, sumL2 / n - meanL * meanL)), sdM = Math.sqrt(Math.max(0, sumM2 / n - meanM * meanM));
        String numbers = String.format(java.util.Locale.ROOT, "mean surface %.1f (mod) vs %.1f (modern), offset %+.1f, per-biome difference %.1f over %d biomes, relief %.1f vs %.1f; %s",
                meanL, meanM, offset, diff, biomesCompared, sdL, sdM, setup);
        shaper.setOffsetBlocks(offset);
        if (diff > MAX_BIOME_DIFF) return "fails: per-biome surface heights differ by " + String.format(java.util.Locale.ROOT, "%.1f", diff)
                + " blocks (heights come from more than the biomes' root height and variation): " + numbers;
        if (Math.abs(offset) > SMALL_OFFSET && covered < OFFSET_BIOMES) return "fails: a surface shift of " + String.format(java.util.Locale.ROOT, "%+.1f", offset)
                + " blocks backed by only " + covered + " sampled biome(s) (a raised algorithm shows in at least " + OFFSET_BIOMES + "): " + numbers;
        if (sdM > 0.5 && (sdL / sdM > 2.5 || sdL / sdM < 0.4)) return "fails: the relief differs: " + numbers;
        return "agrees: " + numbers;
    }

    private static String top(Map<String, Integer> counts) {
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    private static String name(Block b, int meta) {
        try {
            var state = BlockBridge.toModern(b, meta);
            return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        } catch (RuntimeException | LinkageError e) {
            return String.valueOf(b);
        }
    }

    // ------------------------------------------------------------------ biomes

    private Object biomeLock() {
        return worldProvider.worldChunkMgr != null ? worldProvider.worldChunkMgr : provider;
    }

    /** The shaper's biome heights: one locked call into the mod's biome layers per 64x64 block tile. */
    private void sampleHeights(int qx, int qz, int w, int h, float[] root, float[] variation) {
        WorldChunkManager manager = worldProvider.worldChunkMgr;
        if (manager == null) return;
        try {
            try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn419 = LegacyGeneration.turn(LegacyGeneration.monitor(manager), dimension, qx >> 2, qz >> 2)) { // nearest a player first
                synchronized (LegacyGeneration.monitor(manager)) {
                    synchronized (manager) {
                        BiomeGenBase[] biomes = manager.getBiomesForGeneration(null, qx, qz, w, h);
                        for (int i = 0; i < w * h && biomes != null && i < biomes.length; i++) {
                            BiomeGenBase b = biomes[i];
                            if (b == null) continue;
                            root[i] = b.rootHeight;
                            variation[i] = b.heightVariation;
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            if (!biomeFailureLogged) {
                biomeFailureLogged = true;
                LOG.warn("The biome layers of dimension {} threw; plains heights stand in where they do (logged once)", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), e);
            }
        }
    }

    /** The block biomes of a chunk (index {@code x + z * 16}), copied out of the mod's chunk manager. */
    BiomeGenBase[] blockBiomes(int cx, int cz) {
        BiomeGenBase[] out = new BiomeGenBase[256];
        WorldChunkManager manager = worldProvider.worldChunkMgr;
        if (manager == null) return out;
        try {
            try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn444 = LegacyGeneration.turn(LegacyGeneration.monitor(manager), dimension, cx, cz)) { // nearest a player first
                synchronized (LegacyGeneration.monitor(manager)) {
                    synchronized (manager) {
                        BiomeGenBase[] biomes = manager.loadBlockGeneratorData(null, cx * 16, cz * 16, 16, 16);
                        if (biomes != null) System.arraycopy(biomes, 0, out, 0, Math.min(256, biomes.length));
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            if (!biomeFailureLogged) {
                biomeFailureLogged = true;
                LOG.warn("The biome layers of dimension {} threw; plains stand in where they do (logged once)", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), e);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ generation

    /** The modern terrain of one chunk as legacy arrays ({blocks, meta}): terrain, surface, carvers, structure starts. */
    Object[] generate(int cx, int cz) {
        try {
            return generate0(cx, cz);
        } catch (AirConvention retry) {
            return generate0(cx, cz); // once more, with Blocks.air in the empty entries
        }
    }

    /** A mod carver failed reading an empty entry as null: the dimension switches to Blocks.air for air (once). */
    private static final class AirConvention extends RuntimeException {
        AirConvention() {
            super(null, null, false, false);
        }
    }

    /** Vanilla carvers and surface passes write null for air: with the Blocks.air convention, those entries hold Blocks.air like the rest. */
    private void normalizeAir(Block[] blocks) {
        Block a = air;
        if (a == null) return;
        for (int i = 0; i < blocks.length; i++) if (blocks[i] == null) blocks[i] = a;
    }

    /** One of the provider's own map generators on the modern arrays; a failure disables it (or switches the air convention first). */
    private void runOwn(MapGenBase g, World world, int cx, int cz, Block[] blocks) {
        if (brokenGenerators.contains(g)) return;
        try {
            g.generate(provider, world, cx, cz, blocks);
        } catch (RuntimeException | LinkageError e) {
            if (air == null && e instanceof NullPointerException) {
                air = Blocks.air;
                LOG.info("Modern terrain of dimension {}: {} reads air as a block; empty entries hold Blocks.air from now on", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), g.getClass().getName());
                throw new AirConvention();
            }
            if (brokenGenerators.add(g)) LOG.warn("Modern terrain of dimension {}: {} fails on the modern terrain and is skipped there", dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.label(dimension), g.getClass().getName(), e);
        }
    }

    private Object[] generate0(int cx, int cz) {
        byte[] mats = new byte[65536];
        shaper.fill(cx, cz, seaLevel, fluid != null, mats);
        Block[] blocks = new Block[65536];
        byte[] meta = new byte[65536];
        byte fm = (byte) fillerMeta, wm = (byte) fluidMeta;
        Block air = this.air;
        if (air != null) java.util.Arrays.fill(blocks, air);
        for (int i = 0; i < mats.length; i++) {
            if (mats[i] == ModernTerrainShaper.SOLID) {
                blocks[i] = filler;
                meta[i] = fm;
            } else if (mats[i] == ModernTerrainShaper.FLUID) {
                blocks[i] = fluid;
                meta[i] = wm;
            }
        }
        BiomeGenBase[] biomes = blockBiomes(cx, cz);
        World world = worldProvider.worldObj;
        Random rand = new Random(cx * 341873128712L + cz * 132897987541L);
        boolean own = false;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                BiomeGenBase b = biomes[x + z * 16];
                if (b == null) b = BiomeGenBase.plains;
                if (filler == Blocks.stone && OWN_SURFACE.get(b.getClass())) {
                    own = true;
                    continue;
                }
                surfaceColumn(blocks, meta, x, z, (cx << 4) + x, (cz << 4) + z, b, shaper.surfaceNoise((cx << 4) + x, (cz << 4) + z), rand);
            }
        }
        if (own && world != null) {
            // biomes with their own surface pass (layered mesas, mod biomes): their genTerrainBlocks, under the lock as in provideChunk
            try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn533 = LegacyGeneration.turn(LegacyGeneration.monitor(provider), dimension, cx, cz)) { // nearest a player first
                synchronized (LegacyGeneration.monitor(provider)) {
                    synchronized (provider) {
                        for (int x = 0; x < 16; x++) {
                            for (int z = 0; z < 16; z++) {
                                BiomeGenBase b = biomes[x + z * 16];
                                if (b == null || !OWN_SURFACE.get(b.getClass())) continue;
                                try {
                                    // the legacy surface pass indexes its column as (z, x) of the coordinates it gets (the vanilla transposition)
                                    b.genTerrainBlocks(world, rand, blocks, meta, (cz << 4) + z, (cx << 4) + x, shaper.surfaceNoise((cx << 4) + x, (cz << 4) + z));
                                } catch (RuntimeException | LinkageError e) {
                                    surfaceColumn(blocks, meta, x, z, (cx << 4) + x, (cz << 4) + z, b, 0.0, rand);
                                }
                            }
                        }
                    }
                }
            }
        }
        if (own) normalizeAir(blocks);
        if (world != null) {
            for (MapGenBase g : carvers) {
                if (g.getClass() == MapGenCaves.class) {
                    CAVES.get().generate(provider, world, cx, cz, blocks);
                    normalizeAir(blocks);
                } else if (g.getClass() == MapGenRavine.class) {
                    Ravine ravine = RAVINES.get();
                    ravine.biomes = biomes;
                    try {
                        ravine.generate(provider, world, cx, cz, blocks);
                    } finally {
                        ravine.biomes = null;
                    }
                    normalizeAir(blocks);
                } else {
                    try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn566 = LegacyGeneration.turn(LegacyGeneration.monitor(provider), dimension, cx, cz)) { // nearest a player first
                        synchronized (LegacyGeneration.monitor(provider)) {
                            synchronized (provider) {
                                synchronized (LegacyGeneration.monitor(biomeLock())) { // the manager's module monitor, in the one order every path takes
                                    synchronized (biomeLock()) {
                                        runOwn(g, world, cx, cz, blocks);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!structures.isEmpty()) {
                try (dev.modding.legacyconnector.core.worldgen.GenerationTurns.Turn turn578 = LegacyGeneration.turn(LegacyGeneration.monitor(provider), dimension, cx, cz)) { // nearest a player first
                    synchronized (LegacyGeneration.monitor(provider)) {
                        synchronized (provider) {
                            synchronized (LegacyGeneration.monitor(biomeLock())) { // the manager's module monitor, in the one order every path takes
                                synchronized (biomeLock()) {
                                    for (MapGenStructure s : structures) runOwn(s, world, cx, cz, blocks);
                                }
                            }
                        }
                    }
                }
            }
        }
        chunks.incrementAndGet();
        return new Object[] {blocks, meta};
    }

    /** Vanilla 1.7.10's surface pass for one column on the dimension's filler (the transposition fixed: column (x, z) is (x, z)). */
    private void surfaceColumn(Block[] blocks, byte[] meta, int x, int z, int wx, int wz, BiomeGenBase biome, double noise, Random rand) {
        Block topBlock = biome.topBlock == null ? filler : biome.topBlock;
        byte topMeta = (byte) (biome.field_150604_aj & 15);
        Block fillerBlock = biome.fillerBlock == null ? filler : biome.fillerBlock;
        Block top = topBlock, fill = fillerBlock;
        byte tm = topMeta, fillMeta = 0;
        int depth = -1;
        int layer = (int) (noise / 3.0 + 3.0 + rand.nextDouble() * 0.25);
        int sea = seaLevel;
        int base = (x * 16 + z) * 256;
        for (int y = 255; y >= 0; y--) {
            int i = base + y;
            if (bedrock && y <= rand.nextInt(5)) {
                blocks[i] = Blocks.bedrock;
                meta[i] = 0;
                continue;
            }
            Block b = blocks[i];
            if (b == null || b == Blocks.air || b == fluid) {
                depth = -1;
            } else if (b == filler) {
                if (depth == -1) {
                    if (layer <= 0) {
                        top = null;
                        tm = 0;
                        fill = filler;
                        fillMeta = (byte) fillerMeta;
                    } else if (y >= sea - 4 && y <= sea + 1) {
                        top = topBlock;
                        tm = topMeta;
                        fill = fillerBlock;
                        fillMeta = 0;
                    }
                    if (y < sea && (top == null || top == Blocks.air)) {
                        top = cold(biome, wx, y, wz) ? Blocks.ice : fluid;
                        tm = top == fluid ? (byte) fluidMeta : 0;
                    }
                    depth = layer;
                    if (y >= sea - 1) {
                        blocks[i] = top == null ? air : top;
                        meta[i] = tm;
                    } else if (y < sea - 7 - layer) {
                        top = null;
                        fill = filler;
                        fillMeta = (byte) fillerMeta;
                        blocks[i] = Blocks.gravel;
                        meta[i] = 0;
                    } else {
                        blocks[i] = fill;
                        meta[i] = fillMeta;
                    }
                } else if (depth > 0) {
                    depth--;
                    blocks[i] = fill;
                    meta[i] = fillMeta;
                    if (depth == 0 && fill == Blocks.sand) {
                        depth = rand.nextInt(4) + Math.max(0, y - sea);
                        fill = Blocks.sandstone;
                        fillMeta = 0;
                    }
                }
            }
        }
    }

    private static boolean cold(BiomeGenBase biome, int x, int y, int z) {
        try {
            return biome.getFloatTemperature(x, y, z) < 0.15F;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ heights for the game

    /** The base height of a column for structures and spawning ({@code ChunkGenerator.getBaseHeight}). */
    int baseHeight(int x, int z, Heightmap.Types type) {
        int top = shaper.surfaceY(x, z) + 1;
        boolean fluidCounts = type != Heightmap.Types.OCEAN_FLOOR && type != Heightmap.Types.OCEAN_FLOOR_WG;
        return fluid != null && fluidCounts ? Math.max(top, seaLevel) : top;
    }

    /** The base column (filler, fluid below sea level, air), without surface and carvers. */
    BlockState[] baseColumn(int x, int z) {
        int top = shaper.surfaceY(x, z);
        BlockState[] states = new BlockState[256];
        BlockState solid = BlockBridge.toModern(filler, fillerMeta);
        BlockState sea = fluid == null ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : BlockBridge.toModern(fluid, fluidMeta);
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int y = 0; y < 256; y++) states[y] = y <= top ? solid : y < seaLevel ? sea : air;
        return states;
    }

    int seaLevel() {
        return seaLevel;
    }

    // ------------------------------------------------------------------ startup verdicts and the self test

    /** Logs every mod dimension's verdict when the server has started; with the server self test, also measures the border blend. */
    public static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerStartedEvent e) -> {
            var server = e.getServer();
            int on = 0, total = 0;
            List<LegacyChunkGenerator> modern = new ArrayList<>();
            for (int id : legacyconnector.v1_7_10.net.minecraftforge.common.DimensionManager.mcc$modDimensions().keySet()) {
                var level = server.getLevel(LegacyDimensions.levelKey(id));
                if (level == null || !(level.getChunkSource().getGenerator() instanceof LegacyChunkGenerator g)) continue;
                total++;
                if (g.modernTerrain().terrain() != null) {
                    on++;
                    modern.add(g);
                }
            }
            if (total > 0) LOG.info("Modern terrain: {} of {} mod dimensions use it (worldgen.modernDimensionTerrain = {})", on, total, LegacyConfig.modernDimensionTerrain());
            if (dev.modding.legacyconnector.core.flags.SelfTests.on("terrain")) {
                for (LegacyChunkGenerator g : modern) selfTest(g.legacyDimension(), g.modernTerrain().terrain());
            }
        });
    }

    /**
     * MODERN TERRAIN SELF TEST: the surface heights of the same 8x8 chunks from the mod's own provider and from the modern terrain,
     * on the same biome layout: height jumps between neighbouring columns of different biomes (borders) and of the same biome.
     */
    private static void selfTest(int dimension, ModernTerrain1710 t) {
        Logger log = LoggerFactory.getLogger("LegacyConnector/WorldGenTest");
        try {
            int size = 8, x0 = 24, z0 = -12, n = size * 16;
            int[][] hl = new int[n][n], hm = new int[n][n];
            BiomeGenBase[][] bio = new BiomeGenBase[n][n];
            int legacyFailed = 0;
            long modernNanos = 0;
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) {
                    int cx = x0 + i, cz = z0 + j;
                    BiomeGenBase[] biomes = t.blockBiomes(cx, cz);
                    Object[] legacy = t.legacyChunk(cx, cz);
                    long start = System.nanoTime();
                    Object[] modern = t.generate(cx, cz);
                    modernNanos += System.nanoTime() - start;
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            bio[i * 16 + x][j * 16 + z] = biomes[x + z * 16];
                            hl[i * 16 + x][j * 16 + z] = legacy == null ? -1 : surface((Block[]) legacy[0], x, z);
                            hm[i * 16 + x][j * 16 + z] = surface((Block[]) modern[0], x, z);
                        }
                    }
                    if (legacy == null) legacyFailed++;
                }
            }
            List<Integer> borderL = new ArrayList<>(), borderM = new ArrayList<>(), innerL = new ArrayList<>(), innerM = new ArrayList<>();
            for (int x = 0; x < n; x++) {
                for (int z = 0; z < n; z++) {
                    for (int[] d : new int[][] {{1, 0}, {0, 1}}) {
                        int x2 = x + d[0], z2 = z + d[1];
                        if (x2 >= n || z2 >= n) continue;
                        boolean border = bio[x][z] != bio[x2][z2];
                        if (hl[x][z] >= 0 && hl[x2][z2] >= 0) (border ? borderL : innerL).add(Math.abs(hl[x][z] - hl[x2][z2]));
                        if (hm[x][z] >= 0 && hm[x2][z2] >= 0) (border ? borderM : innerM).add(Math.abs(hm[x][z] - hm[x2][z2]));
                    }
                }
            }
            log.info("MODERN TERRAIN SELF TEST: dimension {}: {} chunks{}; biome-border column pairs {}: height jump mod's terrain {} | modern {}; "
                    + "same-biome pairs {}: mod's {} | modern {}; modern terrain {} ms/chunk; {} modern chunks generated in the level, legacy population ran in {}, {} failed",
                    dimension, size * size, legacyFailed > 0 ? " (mod's provider failed on " + legacyFailed + ")" : "", borderM.size(), stats(borderL), stats(borderM),
                    innerM.size(), stats(innerL), stats(innerM), String.format(java.util.Locale.ROOT, "%.1f", modernNanos / 1e6 / (size * size)),
                    t.chunks.get() - size * size, t.populated.get(), t.failures.get());
        } catch (RuntimeException | LinkageError e) {
            log.error("MODERN TERRAIN SELF TEST: dimension {} threw", dimension, e);
        }
    }

    private static String stats(List<Integer> v) {
        if (v.isEmpty()) return "none";
        int[] a = v.stream().mapToInt(Integer::intValue).sorted().toArray();
        double mean = java.util.Arrays.stream(a).average().orElse(0);
        long steep = java.util.Arrays.stream(a).filter(x -> x >= 4).count();
        return String.format(java.util.Locale.ROOT, "mean %.2f p95 %d max %d, >=4 blocks %.1f%%", mean, a[(int) (a.length * 0.95)], a[a.length - 1], steep * 100.0 / a.length);
    }
}
