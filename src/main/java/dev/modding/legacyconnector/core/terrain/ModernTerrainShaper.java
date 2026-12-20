package dev.modding.legacyconnector.core.terrain;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import net.minecraft.world.level.levelgen.synth.PerlinSimplexNoise;

/**
 * Modern terrain for a legacy dimension, independent of the legacy version: the 1.21 noises ({@link BlendedNoise}, the
 * {@code base_3d_noise} of the overworld, which is the old limit/main noise divided by 128) shaped by the legacy height model
 * (each biome's root height and height variation), with the biome heights blended over a wide smooth kernel and the density
 * read at 4x8x4 cell corners and interpolated, as vanilla's noise chunk does.
 *
 * <p>Thread-safe: the noises are immutable once built and the only shared state is a concurrent cache of biome heights per
 * 64x64 block tile, filled without holding any lock of this class (the version adapter takes the legacy generation lock to read
 * the mod's biome layers). Any number of workers can fill chunks at once.
 */
public final class ModernTerrainShaper {
    /** Material codes of {@link #fill}: index {@code (x * 16 + z) * 256 + y}, the layout of the legacy chunk arrays. */
    public static final byte AIR = 0, SOLID = 1, FLUID = 2;
    public static final int HEIGHT = 256;
    private static final int CELLS_Y = HEIGHT / 8;
    /** Blend radius in quarts (4 blocks): vanilla 1.7.10 blended 2 quarts with a steep peak; 4 with a smooth bump. */
    private static final int RADIUS = 4;
    private static final int SPAN = 2 * RADIUS + 1;
    private static final float[] KERNEL = new float[SPAN * SPAN];
    private static final int TILE = 16; // quarts per tile side
    private static final int MAX_TILES = 4096;
    /** Vertical smear of the 3D noise: calibrated against 1.7.10's surface roughness (ModernTerrainShaperTest). */
    static final double SMEAR = 8.0;

    static {
        double r2 = (RADIUS + 0.5) * (RADIUS + 0.5);
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                double d = (dx * dx + dz * dz) / r2;
                KERNEL[(dx + RADIUS) + (dz + RADIUS) * SPAN] = d >= 1.0 ? 0.0F : (float) ((1.0 - d) * (1.0 - d));
            }
        }
    }

    /** Root height and variation of the legacy biomes of a quart area ({@code w * h}, index {@code x + z * w}). Must not throw. */
    @FunctionalInterface
    public interface BiomeHeights {
        void sample(int quartX, int quartZ, int w, int h, float[] root, float[] variation);
    }

    /** The three noises of vanilla's {@code BlendedNoise} (min limit, max limit, main), sampled the same way in {@link #base}. */
    private final PerlinNoise minLimit, maxLimit, main;
    private final double smearY;
    private final PerlinNoise depth;
    private final PerlinSimplexNoise surface;
    private final BiomeHeights heights;
    /** Shift of the surface in cell units (8 blocks), calibrated from the mod's own terrain (0 for the vanilla model). */
    private volatile double offsetCells;
    private final Map<Long, float[]> tiles = new ConcurrentHashMap<>();

    public ModernTerrainShaper(long seed, BiomeHeights heights) {
        this(seed, heights, SMEAR);
    }

    /** {@code smear}: the vertical smear of the 3D noise (vanilla's overworld uses 8; 1.7.10 had none, 0). */
    public ModernTerrainShaper(long seed, BiomeHeights heights, double smear) {
        this.heights = heights;
        var random = new XoroshiroRandomSource(seed ^ 0x6C6567616379L); // "legacy": noises of their own, not the overworld's
        RandomSource noises = random.fork();
        this.minLimit = PerlinNoise.createLegacyForBlendedNoise(noises, IntStream.rangeClosed(-15, 0));
        this.maxLimit = PerlinNoise.createLegacyForBlendedNoise(noises, IntStream.rangeClosed(-15, 0));
        this.main = PerlinNoise.createLegacyForBlendedNoise(noises, IntStream.rangeClosed(-7, 0));
        this.smearY = Y_MULTIPLIER * smear;
        this.depth = PerlinNoise.createLegacyForBlendedNoise(random.fork(), IntStream.rangeClosed(-15, 0));
        this.surface = new PerlinSimplexNoise(random.fork(), java.util.List.of(-3, -2, -1, 0));
    }

    private static final double XZ_MULTIPLIER = 684.412 * 0.25, Y_MULTIPLIER = 684.412 * 0.125, XZ_FACTOR = 80.0, Y_FACTOR = 160.0;

    /**
     * Vanilla's {@code BlendedNoise.compute} (the overworld's {@code base_3d_noise}: xz scale 0.25, y scale 0.125, factors 80 and
     * 160) at a block: 1.7.10's limit/main noise of its 4x8x4 cells, divided by 128.
     */
    private double base(int blockX, int blockY, int blockZ) {
        double x = blockX * XZ_MULTIPLIER, y = blockY * Y_MULTIPLIER, z = blockZ * XZ_MULTIPLIER;
        double mx = x / XZ_FACTOR, my = y / Y_FACTOR, mz = z / XZ_FACTOR;
        double smearMain = smearY / Y_FACTOR;
        double lo = 0, hi = 0, sel = 0, f = 1.0;
        for (int i = 0; i < 8; i++) {
            ImprovedNoise o = main.getOctaveNoise(i);
            if (o != null) sel += o.noise(PerlinNoise.wrap(mx * f), PerlinNoise.wrap(my * f), PerlinNoise.wrap(mz * f), smearMain * f, my * f) / f;
            f /= 2.0;
        }
        double t = (sel / 10.0 + 1.0) / 2.0;
        boolean onlyHi = t >= 1.0, onlyLo = t <= 0.0;
        f = 1.0;
        for (int i = 0; i < 16; i++) {
            double ox = PerlinNoise.wrap(x * f), oy = PerlinNoise.wrap(y * f), oz = PerlinNoise.wrap(z * f), smear = smearY * f;
            if (!onlyHi) {
                ImprovedNoise o = minLimit.getOctaveNoise(i);
                if (o != null) lo += o.noise(ox, oy, oz, smear, y * f) / f;
            }
            if (!onlyLo) {
                ImprovedNoise o = maxLimit.getOctaveNoise(i);
                if (o != null) hi += o.noise(ox, oy, oz, smear, y * f) / f;
            }
            f /= 2.0;
        }
        return Mth.clampedLerp(lo / 512.0, hi / 512.0, t) / 128.0;
    }

    /** Shifts the whole surface by {@code blocks} (calibration against the mod's terrain). */
    public void setOffsetBlocks(double blocks) {
        this.offsetCells = blocks / 8.0;
    }

    public double offsetBlocks() {
        return offsetCells * 8.0;
    }

    /** The surface noise of a column (about -4..4), what the legacy surface pass read as its stone noise. */
    public double surfaceNoise(int x, int z) {
        return surface.getValue(x * 0.0625, z * 0.0625, false) * 4.0;
    }

    // ------------------------------------------------------------------ biome heights

    private float[] tile(int tx, int tz) {
        long key = ((long) tx << 32) ^ (tz & 0xFFFFFFFFL);
        float[] t = tiles.get(key);
        if (t != null) return t;
        float[] root = new float[TILE * TILE];
        float[] variation = new float[TILE * TILE];
        java.util.Arrays.fill(root, 0.1F);
        java.util.Arrays.fill(variation, 0.2F);
        try {
            heights.sample(tx * TILE, tz * TILE, TILE, TILE, root, variation);
        } catch (RuntimeException | LinkageError e) {
            // plains heights stand in (the adapter logs its own failures)
        }
        t = new float[2 * TILE * TILE];
        System.arraycopy(root, 0, t, 0, TILE * TILE);
        System.arraycopy(variation, 0, t, TILE * TILE, TILE * TILE);
        if (tiles.size() > MAX_TILES) tiles.clear(); // a cache, not a store: refilled on demand
        float[] previous = tiles.putIfAbsent(key, t);
        return previous != null ? previous : t;
    }

    /** Biome heights of the quarts {@code [qx0, qx0 + w) x [qz0, qz0 + h)} into {@code root}/{@code variation} (index x + z * w). */
    private void quarts(int qx0, int qz0, int w, int h, float[] root, float[] variation) {
        for (int z = 0; z < h; z++) {
            for (int x = 0; x < w; x++) {
                int qx = qx0 + x, qz = qz0 + z;
                float[] t = tile(Math.floorDiv(qx, TILE), Math.floorDiv(qz, TILE));
                int i = Math.floorMod(qx, TILE) + Math.floorMod(qz, TILE) * TILE;
                root[x + z * w] = t[i];
                variation[x + z * w] = t[TILE * TILE + i];
            }
        }
    }

    /** The blended root height and variation at quart corner {@code (i, j)} of a grid (corners offset by RADIUS inside it). */
    private static void blend(float[] root, float[] variation, int w, int i, int j, double[] out) {
        double r = 0, v = 0, weights = 0;
        for (int dz = -RADIUS; dz <= RADIUS; dz++) {
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                float k = KERNEL[(dx + RADIUS) + (dz + RADIUS) * SPAN];
                if (k == 0.0F) continue;
                int idx = (i + RADIUS + dx) + (j + RADIUS + dz) * w;
                float br = root[idx];
                // legacy weighting: lower biomes pull harder (10/sqrt(...)/(root+2)), without its halving of higher neighbours,
                // which is what left cliffs at the borders of high biomes
                double weight = k / Math.max(0.1, br + 2.0);
                r += br * weight;
                v += variation[idx] * weight;
                weights += weight;
            }
        }
        out[0] = r / weights;
        out[1] = v / weights;
    }

    /** The legacy depth noise of a column ({@code noise6} of the old generator, in its units / 8000), deterministic per position. */
    private double depthNoise(int blockX, int blockZ) {
        double x = blockX * 50.0, z = blockZ * 50.0; // 200 per 4-block cell
        double sum = 0, f = 1.0;
        for (int i = 0; i < 16; i++) {
            ImprovedNoise octave = depth.getOctaveNoise(i);
            if (octave != null) sum += octave.noise(PerlinNoise.wrap(x * f), 0.0, PerlinNoise.wrap(z * f)) / f;
            f /= 2.0;
        }
        return sum / 8000.0;
    }

    /** One column of corner densities, in legacy units (positive is solid), at block {@code (x, z)} with the blended heights. */
    private void column(int blockX, int blockZ, double root, double variation, double[] out) {
        variation = variation * 0.9 + 0.1;
        root = (root * 4.0 - 1.0) / 8.0;
        double d = depthNoise(blockX, blockZ);
        if (d < 0.0) d = -d * 0.3;
        d = d * 3.0 - 2.0;
        if (d < 0.0) {
            d /= 2.0;
            if (d < -1.0) d = -1.0;
            d /= 1.4;
            d /= 2.0;
        } else {
            if (d > 1.0) d = 1.0;
            d /= 8.0;
        }
        double r = (root + d * 0.2) * 8.5 / 8.0;
        double centre = 8.5 + r * 4.0 + offsetCells;
        for (int j = 0; j <= CELLS_Y; j++) {
            double shape = (j - centre) * 12.0 * 128.0 / 256.0 / variation;
            if (shape < 0.0) shape *= 4.0;
            double value = base(blockX, j * 8, blockZ) * 128.0 - shape;
            if (j > CELLS_Y - 3) {
                double t = (j - (CELLS_Y - 3)) / 3.0;
                value = value * (1.0 - t) + -10.0 * t;
            }
            out[j] = value;
        }
    }

    /**
     * Fills one chunk's materials: solid where the density is positive, fluid below {@code seaLevel} (when {@code fluid}),
     * air elsewhere. Never throws for ordinary input.
     */
    public void fill(int chunkX, int chunkZ, int seaLevel, boolean fluid, byte[] out) {
        int w = 5 + 2 * RADIUS;
        float[] root = new float[w * w];
        float[] variation = new float[w * w];
        quarts(chunkX * 4 - RADIUS, chunkZ * 4 - RADIUS, w, w, root, variation);
        double[][] corners = new double[25][CELLS_Y + 1];
        double[] hv = new double[2];
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 5; j++) {
                blend(root, variation, w, i, j, hv);
                column((chunkX << 4) + i * 4, (chunkZ << 4) + j * 4, hv[0], hv[1], corners[i * 5 + j]);
            }
        }
        for (int cx = 0; cx < 4; cx++) {
            for (int cz = 0; cz < 4; cz++) {
                double[] c00 = corners[cx * 5 + cz], c01 = corners[cx * 5 + cz + 1];
                double[] c10 = corners[(cx + 1) * 5 + cz], c11 = corners[(cx + 1) * 5 + cz + 1];
                for (int cy = 0; cy < CELLS_Y; cy++) {
                    for (int dy = 0; dy < 8; dy++) {
                        double ty = dy / 8.0;
                        double a = c00[cy] + (c00[cy + 1] - c00[cy]) * ty;
                        double b = c01[cy] + (c01[cy + 1] - c01[cy]) * ty;
                        double c = c10[cy] + (c10[cy + 1] - c10[cy]) * ty;
                        double e = c11[cy] + (c11[cy + 1] - c11[cy]) * ty;
                        int y = cy * 8 + dy;
                        for (int dx = 0; dx < 4; dx++) {
                            double tx = dx / 4.0;
                            double ab = a + (c - a) * tx;
                            double be = b + (e - b) * tx;
                            int x = cx * 4 + dx;
                            for (int dz = 0; dz < 4; dz++) {
                                double density = ab + (be - ab) * (dz / 4.0);
                                int z = cz * 4 + dz;
                                out[(x * 16 + z) * HEIGHT + y] = density > 0.0 ? SOLID : fluid && y < seaLevel ? FLUID : AIR;
                            }
                        }
                    }
                }
            }
        }
    }

    /** The y of the highest solid block of a column (-1: none), computed from its four corner columns without filling the chunk. */
    public int surfaceY(int blockX, int blockZ) {
        int qx = Math.floorDiv(blockX, 4), qz = Math.floorDiv(blockZ, 4);
        int w = 2 + 2 * RADIUS;
        float[] root = new float[w * w];
        float[] variation = new float[w * w];
        quarts(qx - RADIUS, qz - RADIUS, w, w, root, variation);
        double[][] c = new double[4][CELLS_Y + 1];
        double[] hv = new double[2];
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                blend(root, variation, w, i, j, hv);
                column((qx + i) * 4, (qz + j) * 4, hv[0], hv[1], c[i * 2 + j]);
            }
        }
        double tx = Math.floorMod(blockX, 4) / 4.0, tz = Math.floorMod(blockZ, 4) / 4.0;
        for (int y = HEIGHT - 1; y >= 0; y--) {
            int cy = Math.min(CELLS_Y - 1, y >> 3);
            double ty = (y & 7) / 8.0;
            double[] v = new double[4];
            for (int k = 0; k < 4; k++) v[k] = c[k][cy] + (c[k][cy + 1] - c[k][cy]) * ty;
            double a = v[0] + (v[2] - v[0]) * tx; // x0 z0 -> x1 z0
            double b = v[1] + (v[3] - v[1]) * tx; // x0 z1 -> x1 z1
            if (a + (b - a) * tz > 0.0) return y;
        }
        return -1;
    }
}
