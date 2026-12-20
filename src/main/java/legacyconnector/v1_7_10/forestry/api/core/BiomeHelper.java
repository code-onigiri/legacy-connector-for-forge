// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.core;

import java.util.HashMap;
import java.util.Map;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import legacyconnector.v1_7_10.net.minecraftforge.common.BiomeDictionary;

public class BiomeHelper {
    private static final Map<Integer, Boolean> isBiomeHellishCache = new HashMap<>();

    public static boolean canRainOrSnow(BiomeGenBase biome) {
        return biome.canSpawnLightningBolt() || biome.getEnableSnow();
    }

    public static boolean isBiomeHellish(BiomeGenBase biome) {
        synchronized (isBiomeHellishCache) {
            Boolean cached = isBiomeHellishCache.get(biome.biomeID);
            if (cached != null) return cached;
            boolean hellish = BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.NETHER);
            isBiomeHellishCache.put(biome.biomeID, hellish);
            return hellish;
        }
    }
}
