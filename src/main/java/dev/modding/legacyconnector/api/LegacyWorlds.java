package dev.modding.legacyconnector.api;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import dev.modding.legacyconnector.api.internal.Convert;
import dev.modding.legacyconnector.api.internal.Hosting;

/** The legacy {@code World} view of a modern level. */
public final class LegacyWorlds {
    private LegacyWorlds() {}

    /**
     * The legacy {@code World} (1.7.10) / {@code World} (1.12.2) wrapping {@code level}: the same object for the same level, so legacy
     * code that keys by world identity keeps working. An opaque object; call it through {@link LegacyAccess}.
     */
    public static Object toLegacy(Level level, LegacyVersion version) {
        return Convert.worldToLegacy(level, version);
    }

    /**
     * The modern level behind a legacy world, the inverse of {@link #toLegacy}: server and client levels, and the full level of the dimension
     * while the legacy world is a world-generation region's view (use it as the level object only: blocks of chunks still generating are
     * read through the legacy world). A modern {@code Level} answers itself; {@code null} for anything else (a mod's own block view, a
     * detached world). API 0.5.
     */
    public static Level fromLegacy(Object legacyWorld) {
        return Hosting.levelFromLegacy(legacyWorld);
    }

    /**
     * The lowest block y of a legacy world, chunk cache or generation region ({@code IBlockAccess}): 0 in a 0-256 world, the modern
     * world's bottom where the layer extends legacy worlds below 0. A modern {@code Level} answers its own; anything else 0. API 0.5.
     */
    public static int bottomY(Object legacyWorld) {
        return Hosting.bottomY(legacyWorld);
    }

    /** One above the highest block y of a legacy world (256 in 1.7.10's range); see {@link #bottomY}. API 0.5. */
    public static int topY(Object legacyWorld) {
        return Hosting.topY(legacyWorld);
    }

    /**
     * The modern particle for a legacy particle name ({@code World.spawnParticle}'s: {@code "flame"}, {@code "reddust"},
     * {@code "iconcrack_<id>_<meta>"}, ...) with the legacy velocity arguments (which colour some of them), or {@code null} for an unknown
     * name. 1.7.10 family; other versions answer {@code null}. API 0.5.
     */
    public static ParticleOptions particle(String legacyName, LegacyVersion version, double vx, double vy, double vz) {
        return Hosting.particle(legacyName, version, vx, vy, vz);
    }

    /**
     * Where a point of {@code level} shows: blocks a moving-structure mod stores far away in a plot (ships) show elsewhere. The point
     * itself when no such mod is loaded or the point is in no structure. API 0.5.
     */
    public static Vec3 shownPosition(Level level, Vec3 point) {
        return Hosting.shownPosition(level, point);
    }
}
