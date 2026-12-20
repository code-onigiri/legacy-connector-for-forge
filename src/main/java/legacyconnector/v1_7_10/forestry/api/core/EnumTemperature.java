// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.core;

import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;

public enum EnumTemperature {
    NONE("None", "habitats/ocean"), ICY("Icy", "habitats/snow"), COLD("Cold", "habitats/taiga"), NORMAL("Normal", "habitats/plains"),
    WARM("Warm", "habitats/jungle"), HOT("Hot", "habitats/desert"), HELLISH("Hellish", "habitats/nether");

    public static final EnumTemperature[] VALUES = values();
    public final String name;
    public final String iconIndex;

    EnumTemperature(String name, String iconIndex) {
        this.name = name;
        this.iconIndex = iconIndex;
    }

    public String getName() {
        return name;
    }

    public IIcon getIcon() {
        return ForestryAPI.textureManager == null ? null : ForestryAPI.textureManager.getDefault(iconIndex);
    }

    public static EnumTemperature getFromValue(float rawTemp) {
        if (rawTemp > 1.00f) return HOT;
        if (rawTemp > 0.85f) return WARM;
        if (rawTemp > 0.35f) return NORMAL;
        if (rawTemp > 0.0f) return COLD;
        return ICY;
    }

    public static EnumTemperature getFromBiome(BiomeGenBase biome) {
        if (BiomeHelper.isBiomeHellish(biome)) return HELLISH;
        return getFromValue(biome.temperature);
    }

    public static EnumTemperature getFromBiome(BiomeGenBase biome, int x, int y, int z) {
        if (BiomeHelper.isBiomeHellish(biome)) return HELLISH;
        return getFromValue(biome.getFloatTemperature(x, y, z));
    }
}
