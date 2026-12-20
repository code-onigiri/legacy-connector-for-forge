package dev.modding.legacyconnector.core.worldgen;

/**
 * Where a legacy ore vein of a shifted-mode generator lands (see {@code deepLayer.spread}). A generator runs several times per chunk with
 * the same random sequence: once at its own heights (pass 0, the normal pass) and once per extra shift (the deep passes: legacy y=0 at the
 * world bottom, and at evenly spaced heights between it and 0). Each ore VEIN is kept by exactly one pass, whole:
 * <ul>
 * <li>a vein whose first block is at or above legacy y=64 (above sea level) stays at its own height (pass 0);</li>
 * <li>a vein that starts below it goes to one of the passes by a hash of where it starts. With the passes {@link #step()} blocks apart (up to
 * 64) the shifted copies of an ore's height range overlap into one continuous band from (range bottom - 64) to the range top, so no height
 * is left without ore, also for ores whose own range starts above y=0.</li>
 * </ul>
 * A vein is the run of ore writes that stay within {@link #REACH} blocks of its first write (the generator writes a vein in one go).
 * Bedrock-floor ores are not spread: they always land on the real floor (the pass at the world bottom).
 */
public final class OreSpread {
    /** Legacy sea level: a vein starting at or above it is not moved. */
    public static final int PIVOT = 64;
    /** Writes within this many blocks (each axis) of a vein's first write belong to the same vein (WorldGenMinable's largest veins are 2 x 16/8 wide). */
    public static final int REACH = 10;
    /** The height a legacy world had below sea level: the largest shift. */
    public static final int FLOOR = 64;

    private OreSpread() {}

    private static final ThreadLocal<int[]> ANCHOR = new ThreadLocal<>();
    private static volatile int enabled = -1;
    private static volatile int copies = -1;

    /** {@code deepLayer.spread} (on): off keeps the pure shift of every ore (all ores at legacy y - 64). */
    public static boolean enabled() {
        int e = enabled;
        if (e < 0) enabled = e = dev.modding.legacyconnector.core.LegacyConfig.deepSpread() ? 1 : 0;
        return e == 1;
    }

    /** {@code deepLayer.spreadSteps}: the number of heights a vein can land at (the normal pass plus this many - 1 deep passes). */
    public static int copies() {
        int c = copies;
        if (c < 0) copies = c = Math.max(2, Math.min(9, dev.modding.legacyconnector.core.LegacyConfig.deepSpreadSteps()));
        return c;
    }

    /** The distance between two neighbouring shifts. */
    public static int step() {
        return stepFor(copies());
    }

    public static int stepFor(int copies) {
        return Math.max(1, Math.round(FLOOR / (float) (copies - 1)));
    }

    /** How many deep passes a generator gets in a dimension whose bottom is {@code min} (0: none, the Nether and the End). */
    public static int deepPasses(int min) {
        return deepPasses(min, enabled() ? copies() : 2);
    }

    public static int deepPasses(int min, int copies) {
        if (min >= 0) return 0;
        int step = stepFor(copies), n = 0;
        for (int k = 0; k < copies - 1 && min + k * step < 0; k++) n++;
        return n;
    }

    /** How many deep passes the data of a generator holds (one per shift; a pass whose bottom is at or above y=0 does nothing). */
    public static int featureCount() {
        return enabled() ? copies() - 1 : 1;
    }

    /** The modern y where legacy y=0 is during the deep pass number {@code k} (0 = at the bottom of the world). */
    public static int bottomOfPass(int min, int k) {
        return min + k * step();
    }

    /**
     * The index of a pass: 0 = the normal pass (the mod's own heights), {@code deepPasses} = the pass with legacy y=0 at the world bottom.
     *
     * @param shift modern y of legacy y=0 in the pass (0 for the normal pass)
     */
    public static int passIndex(int shift, int min, int deepPasses) {
        return passIndex(shift, min, deepPasses, step());
    }

    public static int passIndex(int shift, int min, int deepPasses, int step) {
        if (shift == 0 || deepPasses <= 0) return 0;
        int k = Math.round((shift - min) / (float) step);
        return Math.max(1, Math.min(deepPasses, deepPasses - k));
    }

    /**
     * The pass that keeps the vein this ore write (legacy coordinates) belongs to; 0 = stays at its legacy height. Never throws.
     */
    public static int veinPass(int x, int y, int z, int deepPasses) {
        if (deepPasses <= 0) return 0;
        if (!enabled()) return deepPasses;
        int[] a = ANCHOR.get();
        if (a == null) ANCHOR.set(a = new int[5]);
        else if (a[3] == 1 && Math.abs(x - a[0]) <= REACH && Math.abs(y - a[1]) <= REACH && Math.abs(z - a[2]) <= REACH) return a[4];
        a[0] = x;
        a[1] = y;
        a[2] = z;
        a[3] = 1;
        return a[4] = decide(x, y, z, deepPasses);
    }

    /** The choice for a vein starting at the given legacy position (deterministic: all passes agree). */
    public static int decide(int x, int y, int z, int deepPasses) {
        if (y >= PIVOT || deepPasses <= 0) return 0;
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        h ^= h >>> 16;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        h *= 0xc2b2ae35;
        h ^= h >>> 16;
        return Integer.remainderUnsigned(h, deepPasses + 1);
    }

    /**
     * Whether a write is refused by the ore partition. Pass 0 keeps everything but the ores of the other passes, a deep pass keeps only the
     * ore writes of the veins that belong to it; the bedrock floor is the bottom pass's alone.
     *
     * @param pass       the index of the running pass (see {@link #passIndex})
     * @param bottomPass whether the running pass is the one at the world bottom
     * @param vein       the pass the write's vein belongs to (see {@link #veinPass}); only read for ore writes
     */
    public static boolean refuse(boolean ore, boolean bedrockOre, int pass, boolean bottomPass, int vein) {
        if (bedrockOre) return !bottomPass;
        if (!ore) return pass != 0;
        return pass != vein;
    }

    /** Forgets the vein being tracked on this thread (start of a pass, tests). */
    public static void reset() {
        ANCHOR.remove();
    }
}
