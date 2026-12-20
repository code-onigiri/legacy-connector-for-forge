// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.apiculture;

import java.util.ArrayList;
import java.util.HashMap;
import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class BeeManager {
    /** Village bees: [0] common, [1] rare (templates as IBeeGenome). */
    public static ArrayList<IBeeGenome>[] villageBees;
    public static HashMap<legacyconnector.v1_7_10.net.minecraft.item.ItemStack, IAlleleBeeSpecies> inducers = new HashMap<>();
    public static IBeeRoot beeRoot;
    public static IBeeFactory beeFactory;
    public static IBeeMutationFactory beeMutationFactory;
    public static IJubilanceFactory jubilanceFactory;
    public static IArmorApiaristHelper armorApiaristHelper;

    static {
        ForestryBridge.install();
    }
}
