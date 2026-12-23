package dev.modding.legacyconnector.core;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The point a player clicked, while a legacy block handles that click. Legacy blocks with parts (pipes and ducts, multiparts) work out which part
 * was clicked by tracing the player's ray again on the server (CodeChickenLib's and CoFH's {@code RayTracer.retraceBlock} and their bundled copies),
 * from the eye along {@code getLook}. The modern click packet carries the exact hit point but no rotation, so the server's rotation can lag behind
 * the click: the retrace then misses a thin arm or hits another part. While the click runs, the clicking player's look vector points from the eye
 * at the hit point the client sent, so the retrace lands where the player clicked, as it did on 1.7.10's ray.
 */
public final class ClickAim {
    private record Aim(Entity player, Vec3 hit) {}

    private static final ThreadLocal<Aim> CURRENT = new ThreadLocal<>();

    /** Set while the server handles a packet whose block changes the player's client has predicted (a use, or an attack on a block). */
    private static final ThreadLocal<Boolean> PREDICTED = new ThreadLocal<>();

    private ClickAim() {}

    /** Runs the handler of a packet the client predicts block changes for; see {@link #wrote}. */
    public static void predicted(Runnable handler) {
        Boolean outer = PREDICTED.get();
        PREDICTED.set(Boolean.TRUE);
        try {
            handler.run();
        } finally {
            if (outer == null) PREDICTED.remove();
            else PREDICTED.set(outer);
        }
    }

    static boolean clicking() {
        return CURRENT.get() != null || PREDICTED.get() != null;
    }

    /** Starts aiming {@code player} at {@code hit}; the returned handle ends it (and restores an outer click's aim). */
    public static AutoCloseable begin(Entity player, Vec3 hit) {
        Aim outer = CURRENT.get();
        if (player == null || hit == null) return () -> {};
        CURRENT.set(new Aim(player, hit));
        return () -> {
            if (outer == null) CURRENT.remove();
            else CURRENT.set(outer);
        };
    }

    /** The look vector of {@code entity} during its click, or null when it is not clicking. */
    public static Vec3 look(Entity entity) {
        Aim aim = CURRENT.get();
        if (aim == null || aim.player != entity) return null;
        Vec3 d = aim.hit.subtract(entity.getEyePosition()).normalize();
        return d.lengthSqr() < 1.0E-6 ? null : d;
    }

    /**
     * Legacy code wrote a block with these {@code flags}. A placement without flag 2 told no client: the clicking player's own client had run the same code and
     * kept what it placed (MalisisCore's multi-blocks set every cell but the first so). Today's client takes back whatever the server does not confirm by the
     * time it acknowledges the click, so what a click writes is sent. The client has predicted since 1.19: mods of 1.14.4 to 1.18.2 come here too
     * (forward/1.18.2/mc-calls.tsv), those of 1.19.2 and 1.20.1 do not, whose own game took such blocks back as well.
     */
    public static void wrote(net.minecraft.world.level.LevelAccessor level, net.minecraft.core.BlockPos pos, int flags) {
        if (level instanceof net.minecraft.server.level.ServerLevel server && unconfirmed(clicking(), flags, server.captureBlockSnapshots)) {
            server.getChunkSource().blockChanged(pos);
        }
    }

    /**
     * {@code captured}: the write is recorded for the placement event of an item's use, and no client is told of it until that use says it did something.
     * An item that changes blocks and answers "nothing done" left the old blocks standing on every client (#721).
     */
    static boolean unconfirmed(boolean clicking, int flags, boolean captured) {
        return captured || clicking && (flags & net.minecraft.world.level.block.Block.UPDATE_CLIENTS) == 0;
    }

    public static void end(AutoCloseable handle) {
        try {
            handle.close();
        } catch (Exception ex) {
            // the handles above never throw
        }
    }
}
