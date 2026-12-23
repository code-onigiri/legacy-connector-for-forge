package legacyconnector.v1_7_10.net.minecraft.world.biome;

import java.util.concurrent.ConcurrentHashMap;

/** Caches the biomes of 16x16 areas of a chunk manager, as vanilla's did (mods' managers read it per block). */
public class BiomeCache {
    private final WorldChunkManager chunkManager;
    private final ConcurrentHashMap<Long, BiomeCacheBlock> blocks = new ConcurrentHashMap<>();

    public BiomeCache(WorldChunkManager chunkManager) {
        this.chunkManager = chunkManager;
    }

    private BiomeCacheBlock block(int x, int z) {
        int bx = x >> 4, bz = z >> 4;
        long key = (long) bx & 0xFFFFFFFFL | ((long) bz & 0xFFFFFFFFL) << 32;
        BiomeCacheBlock block = blocks.get(key);
        if (block == null) {
            block = new BiomeCacheBlock(this, bx, bz, chunkManager.getBiomeGenAt(null, bx << 4, bz << 4, 16, 16, false));
            if (blocks.size() > 4096) blocks.clear();
            blocks.put(key, block);
        }
        return block;
    }

    public BiomeGenBase[] getCachedBiomes(int x, int z) {
        return block(x, z).biomes;
    }

    /**
     * The block of the 16x16 area containing block position (x, z) (1.4 to 1.7 API; coordinates are block positions), the cached one as
     * vanilla returned it. Its rainfall (and the temperatures 1.4 to 1.6 kept) come from the chunk manager when a mod first asks for it.
     */
    public BiomeCacheBlock getBiomeCacheBlock(int x, int z) {
        BiomeCacheBlock block = block(x, z);
        block.mcc$fillClimate(chunkManager);
        block.lastAccessTime = System.currentTimeMillis();
        return block;
    }

    public BiomeGenBase getBiomeGenAt(int x, int z) {
        return getCachedBiomes(x, z)[x & 15 | (z & 15) << 4];
    }

    public void cleanupCache() {
        if (blocks.size() > 1024) blocks.clear();
    }

    WorldChunkManager mcc$chunkManager() {
        return chunkManager;
    }
}
