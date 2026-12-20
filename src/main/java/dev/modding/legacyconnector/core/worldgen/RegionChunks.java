package dev.modding.legacyconnector.core.worldgen;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.chunk.ChunkStatus;

/**
 * Whether a generation region can serve a chunk without throwing.
 */
public final class RegionChunks {
    private RegionChunks() {}

    /** True when {@code level.getChunk(cx, cz)} returns a chunk instead of throwing; for a level that is not a generation region, its {@code hasChunk}. */
    public static boolean readable(net.minecraft.world.level.LevelReader level, int cx, int cz) {
        if (level == null) return false;
        if (!(level instanceof WorldGenRegion region)) return level.hasChunk(cx, cz);
        if (!region.hasChunk(cx, cz)) return false;
        try {
            return region.getChunk(cx, cz, ChunkStatus.EMPTY, false) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
