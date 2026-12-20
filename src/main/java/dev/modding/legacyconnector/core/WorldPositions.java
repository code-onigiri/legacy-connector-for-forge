package dev.modding.legacyconnector.core;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Where a position really is in its level. Mods that move blocks elsewhere (Sable / Create Aeronautics keep a ship's blocks in plot
 * chunks about 20 million blocks out) hook the modern distance calls of entities, but the legacy distance APIs (nearest player to a
 * block, a tile entity's distance to a point) work on raw coordinates: a block on a ship was millions of blocks from the player next
 * to it, so range checks, reach checks and "is a player near" checks failed. Those APIs measure between projected positions; a
 * projector registered here (in {@code compat}) maps a stored position to where it shows in the world. Without one a position is
 * its own.
 */
public final class WorldPositions {
    private WorldPositions() {}

    /** Maps a position of a level to its position in the world, or returns it unchanged. */
    public interface Projector {
        Vec3 project(Level level, Vec3 pos);

        /** The inverse: a point of the world in the frame of the stored position {@code anchor} (unchanged when the anchor is its own). */
        default Vec3 toFrame(Level level, net.minecraft.core.BlockPos anchor, Vec3 worldPoint) {
            return worldPoint;
        }
    }

    private static volatile Projector projector;
    private static volatile boolean failed;

    public static void register(Projector p) {
        projector = p;
    }

    /** Whether positions can differ from their stored coordinates (a projector is registered). */
    public static boolean active() {
        return projector != null;
    }

    public static Vec3 project(Level level, Vec3 pos) {
        Projector p = projector;
        if (p == null || level == null || pos == null) return pos;
        try {
            Vec3 out = p.project(level, pos);
            return out == null ? pos : out;
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Positions").warn("Position projector {} failed: {}", p.getClass().getName(), e.toString());
            }
            return pos;
        }
    }

    /**
     * A point of the world (a player's eye) in the frame of a stored block position: a ray from the player traced against the block's own
     * geometry (a legacy collisionRayTrace) must run in the coordinates the block is stored at.
     */
    public static Vec3 toFrame(Level level, net.minecraft.core.BlockPos anchor, Vec3 worldPoint) {
        Projector p = projector;
        if (p == null || level == null || anchor == null || worldPoint == null) return worldPoint;
        try {
            Vec3 out = p.toFrame(level, anchor, worldPoint);
            return out == null ? worldPoint : out;
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Positions").warn("Position projector {} failed: {}", p.getClass().getName(), e.toString());
            }
            return worldPoint;
        }
    }

    /**
     * {@link #project(Level, double, double, double)} in the client's level. Shim code calls this instead of passing
     * {@code Minecraft.getInstance().level} itself: handing a {@code ClientLevel} to a {@code Level} parameter makes the verifier load the
     * client-only class, which a dedicated server refuses.
     */
    public static Vec3 projectClient(double x, double y, double z) {
        return project(ClientSide.level(), x, y, z);
    }

    private static final class ClientSide {
        static Level level() {
            return net.minecraft.client.Minecraft.getInstance().level;
        }
    }

    public static Vec3 project(Level level, double x, double y, double z) {
        return projector == null ? new Vec3(x, y, z) : project(level, new Vec3(x, y, z));
    }

    /** The squared distance between two positions of a level, each where it shows in the world. */
    public static double distanceSq(Level level, double x1, double y1, double z1, double x2, double y2, double z2) {
        if (projector != null && level != null) {
            Vec3 a = project(level, new Vec3(x1, y1, z1)), b = project(level, new Vec3(x2, y2, z2));
            return a.distanceToSqr(b);
        }
        double dx = x1 - x2, dy = y1 - y2, dz = z1 - z2;
        return dx * dx + dy * dy + dz * dz;
    }
}
