package legacyconnector.v1_7_10.net.minecraft.world.gen.layer;

/** 1.7.10 shared int[] pool. Here every request is a fresh array, which is thread-safe for parallel world gen. */
public class IntCache {
    public static int[] getIntCache(int size) {
        // the original pool hands out a 256-long array for every request up to 256, so layers that read or write a little past their
        // request (an off-by-one border) never fail there; fresh arrays keep that length
        return new int[Math.max(size, 256)];
    }

    public static void resetIntCache() {
    }

    public static String getCacheSizes() {
        return "cache: 0, tcache: 0, allocated: 0, tallocated: 0";
    }
}
