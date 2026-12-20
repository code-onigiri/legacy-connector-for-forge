package legacyconnector.v1_7_10.net.minecraft.util;

/** Minecraft 1.7.2's {@code AABBPool} ({@code AxisAlignedBB.getAABBPool()}); dropped in 1.7.6. Stateless here: boxes are plain allocations (see {@link Vec3Pool}). */
public class AABBPool {
    public static final AABBPool INSTANCE = new AABBPool(1024, 1024);

    public AABBPool(int truncateAfter, int maxPerTick) {}

    public AxisAlignedBB getAABB(double x1, double y1, double z1, double x2, double y2, double z2) {
        return AxisAlignedBB.getBoundingBox(x1, y1, z1, x2, y2, z2);
    }

    public void clear() {}

    public void cleanPool() {}

    public int getlistAABBsize() {
        return 0;
    }

    public int getnextPoolIndex() {
        return 0;
    }
}
