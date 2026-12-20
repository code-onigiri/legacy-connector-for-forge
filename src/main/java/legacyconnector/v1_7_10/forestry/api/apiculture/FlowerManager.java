// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.apiculture;

import java.util.ArrayList;
import legacyconnector.v1_7_10.forestry.api.genetics.IFlowerRegistry;
import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class FlowerManager {
    public static IFlowerRegistry flowerRegistry;
    public static final String FlowerTypeVanilla = "flowersVanilla";
    public static final String FlowerTypeNether = "flowersNether";
    public static final String FlowerTypeCacti = "flowersCacti";
    public static final String FlowerTypeMushrooms = "flowersMushrooms";
    public static final String FlowerTypeEnd = "flowersEnd";
    public static final String FlowerTypeJungle = "flowersJungle";
    public static final String FlowerTypeSnow = "flowersSnow";
    public static final String FlowerTypeWheat = "flowersWheat";
    public static final String FlowerTypeGourd = "flowersGourd";
    /** Deprecated in 4.x; kept for mods that still add to it. */
    public static ArrayList<legacyconnector.v1_7_10.net.minecraft.item.ItemStack> plainFlowers = new ArrayList<>();

    static {
        ForestryBridge.install();
    }
}
