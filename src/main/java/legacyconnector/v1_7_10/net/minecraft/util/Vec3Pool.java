package legacyconnector.v1_7_10.net.minecraft.util;

/**
 * Minecraft 1.7.2's {@code Vec3Pool} (per-world pool of short-lived vectors, reached through {@code World.getWorldVec3Pool()}, {@code Vec3.fakePool}); 1.7.6
 * dropped it. Mods built for 1.7.2 still call it, so it stays as a stateless factory: every vector is a plain allocation (as {@code Vec3.createVectorHelper} does).
 */
public class Vec3Pool {
    public static final Vec3Pool INSTANCE = new Vec3Pool(1024, 1024);

    public Vec3Pool(int truncateAfter, int maxPerTick) {}

    public Vec3 getVecFromPool(double x, double y, double z) {
        return Vec3.createVectorHelper(x, y, z);
    }

    public void clear() {}

    public void clearAndFreeCache() {}

    public int getPoolSize() {
        return 0;
    }
}
