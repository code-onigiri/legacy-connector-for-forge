package dev.modding.legacyconnector.core.worldgen;

import java.lang.ref.WeakReference;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelAccessor;

/**
 * What a legacy {@code World} view stands on. A generation region is held weakly: it lives for one generation step but holds every chunk around the one
 * being generated, and legacy objects keep the world they were made in (the view of a chest a generator filled, a mod's own object). One such object
 * kept all those chunks in memory for as long as it lived. The thread that generates keeps its region itself ({@link Current}); once the region is gone the
 * view answers for the full level. Any other accessor is held as before.
 */
public final class RegionRef {
    private final LevelAccessor strong;
    private final WeakReference<WorldGenRegion> region;
    private final LevelAccessor level;

    public RegionRef(LevelAccessor access) {
        if (access instanceof WorldGenRegion r) {
            strong = null;
            region = new WeakReference<>(r);
            level = r.getLevel();
        } else {
            strong = access;
            region = null;
            level = null;
        }
    }

    /** The accessor, or the full level when it was a region that no longer exists. */
    public LevelAccessor get() {
        if (region == null) return strong;
        LevelAccessor r = region.get();
        return r != null ? r : level;
    }

    /** A thread's region with its view, so that the region stays while the thread works with the view. */
    public record Current<W>(LevelAccessor region, W view) {}
}
