// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.genetics;

import java.util.HashMap;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class AlleleManager {
    public static IAlleleRegistry alleleRegistry;
    /** Blocks (as item stacks) that become a given individual when a scoop or the like is used on them (leaves, butterflies). */
    public static HashMap<ItemStack, IIndividual> ersatzSpecimen = new HashMap<>();
    /** Leaves that drop a given tree's sapling. */
    public static HashMap<ItemStack, IIndividual> ersatzSaplings = new HashMap<>();
    public static IClimateHelper climateHelper;
    public static IAlleleFactory alleleFactory;

    static {
        ForestryBridge.install();
    }
}
