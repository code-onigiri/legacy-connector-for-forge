package legacyconnector.v1_7_10.net.minecraft.world.biome;

/** The 16x16 biome block of 1.4 to 1.6's {@code BiomeCache} (a nested class {@code BiomeCache.Block} in 1.7.10), which mods' chunk managers read directly. */
public class BiomeCacheBlock {
    public float[] temperatureValues = new float[256];
    public float[] rainfallValues = new float[256];
    public BiomeGenBase[] biomes;
    public int xPosition;
    public int zPosition;
    public long lastAccessTime;
    private volatile boolean mcc$climate;

    public BiomeCacheBlock(BiomeCache cache, int x, int z, BiomeGenBase[] biomes) {
        this.xPosition = x;
        this.zPosition = z;
        this.biomes = biomes;
    }

    /**
     * Vanilla's {@code BiomeCache.Block(cache, x, z)}: x and z are 16-block coordinates, the biomes are read from the cache's chunk manager.
     * Mods build one themselves from the reflected {@code biomeCache} field of the world's chunk manager (Tropicraft's world generator).
     * Like vanilla it also asks the chunk manager for the rainfall (and the temperatures 1.4 to 1.6 kept) of the area.
     */
    public BiomeCacheBlock(BiomeCache cache, int x, int z) {
        this(cache, x, z, cache.getCachedBiomes(x << 4, z << 4));
        mcc$fillClimate(cache.mcc$chunkManager());
    }

    public BiomeGenBase getBiomeGenAt(int x, int z) {
        return biomes[x & 15 | (z & 15) << 4];
    }

    /**
     * The rainfall and temperature arrays, as vanilla's block constructor filled them through {@code getRainfall} and {@code getTemperatures}
     * of the chunk manager (which mods override). Once per block, when a mod gets the block: the layer's own biome reads never need them.
     */
    void mcc$fillClimate(WorldChunkManager manager) {
        if (mcc$climate || manager == null) return;
        synchronized (this) {
            if (mcc$climate) return;
            try {
                copy(manager.getRainfall(rainfallValues, xPosition << 4, zPosition << 4, 16, 16), rainfallValues);
                copy(manager.getTemperatures(temperatureValues, xPosition << 4, zPosition << 4, 16, 16), temperatureValues);
            } catch (RuntimeException | LinkageError e) {
                dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("biome cache climate", manager, e);
            }
            mcc$climate = true;
        }
    }

    /** A manager may return a new array instead of filling the one it was given. */
    private static void copy(float[] from, float[] to) {
        if (from != null && from != to) System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
    }
}
