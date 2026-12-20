package dev.modding.legacyconnector.core.terrain;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * Extra relief for a legacy dimension that keeps its mod's own terrain ({@code worldgen.dimensionRelief}): each column of the terrain the
 * mod generated is raised or lowered by a smooth two-octave noise (hills about a hundred blocks across, plus small bumps), before the mod
 * decorates the chunk, so its trees, plants and structures stand on the new ground. Only the top of the ground moves: the column is
 * shifted over the 16 blocks under its surface, deeper layers and bedrock stay. Fluid fills back to the dimension's water line, so a
 * lowered shore becomes a pond, never a hole beside a wall of water, and a raised lake bed becomes an island.
 * <p>
 * Thread-safe: one instance per dimension; the water line it learns is a racy cache of an idempotent answer.
 */
public final class DimensionRelief {
    private static final int DEPTH = 16;
    private final int amplitude;
    private final SimplexNoise broad;
    private final SimplexNoise fine;
    /** The dimension's water: its most common fluid surface, learnt from the first chunk with one. */
    private volatile BlockState water;
    private volatile int waterY = Integer.MIN_VALUE;

    public DimensionRelief(int amplitude, long seed) {
        this.amplitude = amplitude;
        this.broad = new SimplexNoise(new LegacyRandomSource(seed ^ 0x5DEECE66DL));
        this.fine = new SimplexNoise(new LegacyRandomSource(seed * 31L + 0x2545F491L));
    }

    /** The relief of a dimension (by its modern id), or null when it has none. */
    public static DimensionRelief of(String dimension, long seed) {
        int amplitude = dev.modding.legacyconnector.core.LegacyConfig.dimensionRelief(dimension);
        return amplitude <= 0 ? null : new DimensionRelief(amplitude, seed ^ dimension.hashCode());
    }

    /** How far the column at a world position moves (blocks, up positive). */
    public int offset(int x, int z) {
        double n = broad.getValue(x / 96.0, z / 96.0) * 0.75 + fine.getValue(x / 28.0, z / 28.0) * 0.25;
        return (int) Math.round(n * amplitude);
    }

    /**
     * Applies the relief to a chunk's columns ({@code columns[x * 16 + z][y]}, y from 0, null or air for empty), chunk origin
     * {@code (baseX, baseZ)}. The water line comes from the chunk itself (its most common fluid surface) until one is known.
     */
    public void apply(BlockState[][] columns, int baseX, int baseZ) {
        if (water == null) learnWater(columns);
        BlockState fluid = water;
        int line = waterY;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int off = offset(baseX + x, baseZ + z);
                if (off != 0) shift(columns[x * 16 + z], off, fluid, line);
            }
        }
    }

    private static void shift(BlockState[] col, int off, BlockState fluid, int line) {
        int top = -1;
        for (int y = col.length - 1; y >= 0; y--) {
            BlockState s = col[y];
            if (s != null && !s.isAir() && s.getFluidState().isEmpty() && s.blocksMotion()) {
                top = y;
                break;
            }
        }
        int base = top - DEPTH;
        if (top < 0 || base < 1 || top + off >= col.length - 1) return;
        BlockState[] old = col.clone();
        int newTop = top + off;
        for (int y = base + 1; y <= Math.max(top, newTop); y++) {
            if (y <= newTop) {
                col[y] = old[y - off];
            } else {
                // a lowered surface: what was ground is now water below the water line, open air above it
                col[y] = fluid != null && y <= line ? fluid : null;
            }
        }
        // a raised surface pushed into water: the blocks above it keep the fluid (already there) or stay open
    }

    /** The most common fluid surface of the chunk: the fluid block right under air or the chunk top, per column. */
    private void learnWater(BlockState[][] columns) {
        java.util.Map<Integer, Integer> counts = new java.util.HashMap<>();
        java.util.Map<Integer, BlockState> states = new java.util.HashMap<>();
        for (BlockState[] col : columns) {
            for (int y = col.length - 1; y >= 0; y--) {
                BlockState s = col[y];
                if (s == null || s.isAir()) continue;
                if (!s.getFluidState().isEmpty() && s.getFluidState().isSource()) {
                    counts.merge(y, 1, Integer::sum);
                    states.putIfAbsent(y, s);
                }
                break;
            }
        }
        int best = Integer.MIN_VALUE, n = 0;
        for (var e : counts.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                best = e.getKey();
            }
        }
        // a few fluid columns are a spring or a pond, not the water line
        if (n >= 16) {
            waterY = best;
            water = states.get(best);
        }
    }
}
