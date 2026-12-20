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

    private ClickAim() {}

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

    public static void end(AutoCloseable handle) {
        try {
            handle.close();
        } catch (Exception ex) {
            // the handles above never throw
        }
    }
}
