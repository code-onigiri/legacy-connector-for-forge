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

    /**
     * Whether the chunk is loaded in the sense legacy code gives the word: its terrain exists. For a level that is not a generation region
     * this is {@code hasChunk}. A generation region also hands out chunks up to eight away that only know which structures start in them;
     * 1.12 had no such chunk, there a generator saw a chunk with its terrain or none at all. A generator that asks whether everything around a
     * place is loaded before it puts something there (a group of mobs with its distance to the next group) would otherwise never be told no.
     *
     * <p>Only in a dimension a mod's own chunk provider makes ({@link LegacyPopulation}). In the others every chunk in reach counts as loaded: there
     * a generator can run a second time for its deep ores only, and work it had postponed until its neighbours are loaded could fall into that run
     * and be lost (slime islands).
     */
    public static boolean hasTerrain(net.minecraft.world.level.LevelReader level, int cx, int cz) {
        if (level instanceof WorldGenRegion region && !legacyPopulation(region)) return region.hasChunk(cx, cz);
        if (!readable(level, cx, cz)) return false;
        if (!(level instanceof WorldGenRegion region)) return true;
        var center = region.getCenter();
        if (center.x == cx && center.z == cz) return true;
        try {
            var chunk = region.getChunk(cx, cz, ChunkStatus.EMPTY, false);
            return chunk != null && terrainDone(chunk.getStatus());
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Whether 1.12's chunk provider would have had the chunk while a generator populated the region's center. 1.12 made chunks one after another,
     * nearest to the player first, and populated a chunk as soon as the three beside it in +x and +z stood. So those four were loaded, a chunk made
     * before the last of them was, and one made later was not. Here the terrain of a wide area stands before the first chunk of it is populated, and
     * a generator that asks for the chunks around a place (to keep its groups of mobs apart) was told yes where 1.12 said no. A chunk that is
     * populated already counts whatever the order says (the player came from there). Without a player near, only that and the four count.
     */
    public static boolean generatedBefore(net.minecraft.world.level.LevelReader level, int cx, int cz) {
        if (!hasTerrain(level, cx, cz)) return false;
        if (!(level instanceof WorldGenRegion region) || !legacyPopulation(region)) return true;
        var center = region.getCenter();
        if (populatedTogether(cx - center.x, cz - center.z)) return true;
        try {
            var chunk = region.getChunk(cx, cz, ChunkStatus.EMPTY, false);
            if (chunk == null) return false;
            if (chunk.getStatus().isOrAfter(ChunkStatus.FEATURES)) return true;
        } catch (RuntimeException e) {
            return false;
        }
        var server = region.getLevel();
        double[] player = nearestPlayer(server, center.getMiddleBlockX(), center.getMiddleBlockZ());
        return player != null && madeBefore(player[0], player[1], server.getServer().getPlayerList().getViewDistance(), center.x, center.z, cx, cz);
    }

    /** The x and z of the player nearest to a place, or null without one. Read from generation threads: a list that changes meanwhile gives none. */
    private static double[] nearestPlayer(net.minecraft.server.level.ServerLevel level, double x, double z) {
        double[] best = null;
        double distance = Double.MAX_VALUE;
        try {
            var players = level.players();
            for (int i = 0; i < players.size(); i++) {
                var p = players.get(i);
                if (p == null) continue;
                double px = p.getX(), pz = p.getZ(), d = (px - x) * (px - x) + (pz - z) * (pz - z);
                if (d < distance) {
                    distance = d;
                    best = new double[] {px, pz};
                }
            }
        } catch (RuntimeException e) {
            return null;
        }
        return best;
    }

    /**
     * Whether 1.12 made chunk (qx, qz) no later than the last of the 2x2 chunks that let (x, z) be populated, for a player at (px, pz) who sees
     * {@code view} chunks far: its player chunk map sorted the missing chunks by the distance of their middle, then by x and z.
     */
    static boolean madeBefore(double px, double pz, int view, int x, int z, int qx, int qz) {
        int playerX = (int) Math.floor(px) >> 4, playerZ = (int) Math.floor(pz) >> 4;
        if (Math.abs(qx - playerX) > view || Math.abs(qz - playerZ) > view) return false;
        int lastX = x, lastZ = z;
        for (int i = 1; i < 4; i++) {
            int nx = x + (i & 1), nz = z + (i >> 1);
            if (inOrder(px, pz, lastX, lastZ, nx, nz)) {
                lastX = nx;
                lastZ = nz;
            }
        }
        return inOrder(px, pz, qx, qz, lastX, lastZ);
    }

    private static boolean inOrder(double px, double pz, int ax, int az, int bx, int bz) {
        double a = distance(px, pz, ax, az), b = distance(px, pz, bx, bz);
        return a != b ? a < b : ax != bx ? ax < bx : az <= bz;
    }

    private static double distance(double px, double pz, int cx, int cz) {
        double dx = cx * 16 + 8 - px, dz = cz * 16 + 8 - pz;
        return dx * dx + dz * dz;
    }

    /** The 2x2 chunks 1.12 needed before it populated the first of them. */
    static boolean populatedTogether(int dx, int dz) {
        return (dx == 0 || dx == 1) && (dz == 0 || dz == 1);
    }

    private static boolean legacyPopulation(WorldGenRegion region) {
        return region.getLevel().getChunkSource().getGenerator() instanceof LegacyPopulation;
    }

    /** The first status at which a chunk is what 1.12's {@code generateChunk} returned: terrain, surface and caves, not populated yet. */
    static boolean terrainDone(ChunkStatus status) {
        return status != null && status.isOrAfter(ChunkStatus.CARVERS);
    }
}
